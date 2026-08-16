/*
 * Copyright (C) 2014 Andrew Comminos
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package se.lublin.humla.audio;

import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.util.Log;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

import se.lublin.humla.exception.AudioInitializationException;
import se.lublin.humla.exception.NativeAudioException;
import se.lublin.humla.model.TalkState;
import se.lublin.humla.model.User;
import se.lublin.humla.net.HumlaUDPMessageType;
import se.lublin.humla.net.PacketBuffer;
import se.lublin.humla.protobuf.MumbleUDP;
import se.lublin.humla.protocol.AudioHandler;

/**
 * Created by andrew on 16/07/13.
 */
public class AudioOutput implements Runnable, AudioOutputSpeech.TalkStateListener {
    private static final String TAG = AudioOutput.class.getName();

    private Map<Integer, AudioOutputSpeech> mAudioOutputs = new HashMap<>();
    private AudioTrack mAudioTrack;
    private int mBufferSize;
    private Thread mThread;
    private final Object mInactiveLock = new Object(); // Lock that the audio thread waits on when there's no audio to play. Wake when we get a frame.
    private final Lock mPacketLock;
    private boolean mRunning = false;
    private Handler mMainHandler;
    private AudioOutputListener mListener;
    private final IAudioMixer<float[], short[]> mMixer;
    private ExecutorService mDecodeExecutorService;

    public AudioOutput(AudioOutputListener listener) {
        mListener = listener;
        mMainHandler = new Handler(Looper.getMainLooper());
        mDecodeExecutorService = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());
        mPacketLock = new ReentrantLock();
        mMixer = new BasicClippingShortMixer();
    }

    public Thread startPlaying(int audioStream) throws AudioInitializationException {
        if (mThread != null || mRunning)
            return null;

        int minBufferSize = AudioTrack.getMinBufferSize(AudioHandler.SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (minBufferSize <= 0) {
            throw new AudioInitializationException("Invalid minBufferSize returned from AudioTrack: " + minBufferSize);
        }

        mBufferSize = AudioHandler.FRAME_SIZE; // 480 samples (10ms at 48kHz)
        int trackBufferSizeInBytes = Math.max(minBufferSize, AudioHandler.FRAME_SIZE * 12 * 2);
        Log.v(TAG, "Using mix sample size " + mBufferSize + ", track buffer size in bytes: " + trackBufferSizeInBytes + ", system's min buffer size: " + minBufferSize);

        try {
            mAudioTrack = new AudioTrack(audioStream,
                    AudioHandler.SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    trackBufferSizeInBytes,
                    AudioTrack.MODE_STREAM);
            if (mAudioTrack.getState() != AudioTrack.STATE_INITIALIZED) {
                throw new AudioInitializationException("AudioTrack failed to initialize (state: " + mAudioTrack.getState() + ")");
            }
        } catch (IllegalArgumentException e) {
            throw new AudioInitializationException(e);
        }

        mThread = new Thread(this);
        mThread.start();
        return mThread;
    }

    public void stopPlaying() {
        if(!mRunning)
            return;

        mRunning = false;
        synchronized (mInactiveLock) {
            mInactiveLock.notify(); // Wake inactive lock if active
        }
        try {
            mThread.join();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        mThread = null;

        mPacketLock.lock();
        for(AudioOutputSpeech speech : mAudioOutputs.values()) {
            speech.destroy();
        }
        mPacketLock.unlock();

        mAudioOutputs.clear();
        mAudioTrack.release();
        mAudioTrack = null;
    }

    public boolean isPlaying() {
        return mRunning;
    }

    @Override
    public void run() {
        Log.v(TAG, "Started thread.");
        android.os.Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO);
        mRunning = true;
        try {
            mAudioTrack.play();
        } catch (IllegalStateException e) {
            Log.e(TAG, "Failed to start AudioTrack playback", e);
            mRunning = false;
            return;
        }

        final short[] mix = new short[mBufferSize];
        int consecutiveSilentFrames = 0;
        boolean trackPlaying = true;

        while(mRunning) {
            boolean hasAudio = fetchAudio(mix, 0, mBufferSize);
            if (hasAudio) {
                if (!trackPlaying) {
                    try {
                        mAudioTrack.play();
                        trackPlaying = true;
                    } catch (IllegalStateException e) {
                        Log.e(TAG, "Failed to start AudioTrack", e);
                    }
                }
                consecutiveSilentFrames = 0;
                int written = mAudioTrack.write(mix, 0, mBufferSize);
                if (written < 0) {
                    Log.w(TAG, "AudioTrack.write returned error: " + written);
                }
            } else {
                consecutiveSilentFrames++;
                if (consecutiveSilentFrames < 50) {
                    Arrays.fill(mix, (short) 0);
                    mAudioTrack.write(mix, 0, mBufferSize);
                } else {
                    if (trackPlaying) {
                        try {
                            mAudioTrack.pause();
                            trackPlaying = false;
                        } catch (IllegalStateException e) {
                            Log.e(TAG, "Error pausing AudioTrack", e);
                        }
                    }
                    synchronized (mInactiveLock) {
                        try {
                            mInactiveLock.wait(100);
                        } catch (InterruptedException e) {
                            e.printStackTrace();
                        }
                    }
                }
            }
        }

        try {
            mAudioTrack.flush();
            mAudioTrack.stop();
        } catch (IllegalStateException e) {
            Log.e(TAG, "Error stopping AudioTrack", e);
        }
    }

    /**
     * Fetches audio data from registered audio output users and mixes them into the given buffer.
     * TODO: add priority speaker support.
     * @param buffer The buffer to mix output data into.
     * @param bufferOffset The offset of the
     * @param bufferSize The size of the buffer.
     * @return true if the buffer contains audio data.
     */
    private boolean fetchAudio(short[] buffer, int bufferOffset, int bufferSize) {
        Arrays.fill(buffer, bufferOffset, bufferOffset + bufferSize, (short) 0);
        final List<IAudioMixerSource<float[]>> sources = new ArrayList<>();
        try {
            mPacketLock.lock();
            // Parallelize decoding using a fixed thread pool equal to the number of cores
            List<Future<AudioOutputSpeech.Result>> futureResults =
                    mDecodeExecutorService.invokeAll(mAudioOutputs.values());
            for(Future<AudioOutputSpeech.Result> future : futureResults) {
                AudioOutputSpeech.Result result = future.get();
                if (result.isAlive()) {
                    sources.add(result);
                } else {
                    AudioOutputSpeech speech = result.getSpeechOutput();
                    speech.destroy();
                    mAudioOutputs.remove(speech.getSession());
                }
            }
        } catch (InterruptedException e) {
            e.printStackTrace();
            return false;
        } catch (ExecutionException e) {
            e.printStackTrace();
            return false;
        } finally {
            mPacketLock.unlock();
        }

        if (sources.size() == 0)
            return false;

        mMixer.mix(sources, buffer, bufferOffset, bufferSize);
        return true;
    }

    public void queueVoiceData(byte[] data, HumlaUDPMessageType messageType) {
        if(!mRunning || data == null || data.length < 2) {
            return;
        }

        if (data[0] == 0) {
            // Mumble 1.4+ Protobuf UDP Audio Packet
            try {
                MumbleUDP.Audio audio = MumbleUDP.Audio.parseFrom(
                        com.google.protobuf.ByteString.copyFrom(data, 1, data.length - 1));
                int session = audio.getSenderSession();
                int seq = (int) audio.getFrameNumber();
                byte[] payload = audio.getOpusData().toByteArray();
                boolean isTerminator = audio.getIsTerminator();

                User user = mListener.getUser(session);
                if (user == null) {
                    user = new User(session, "User " + session);
                }

                if (!user.isLocalMuted() && payload.length > 0) {
                    mPacketLock.lock();
                    AudioOutputSpeech aop = mAudioOutputs.get(session);
                    if (aop == null) {
                        try {
                            aop = new AudioOutputSpeech(user, HumlaUDPMessageType.UDPVoiceOpus, mBufferSize, this);
                            mAudioOutputs.put(session, aop);
                        } catch (NativeAudioException e) {
                            Log.e("MUM_AUDIO", "Failed to create audio user", e);
                            mPacketLock.unlock();
                            return;
                        }
                        Log.i("MUM_AUDIO", "Created audio user " + user.getName() + " with Protobuf Opus");
                    }
                    mPacketLock.unlock();

                    aop.addOpusFrame(payload, (byte) audio.getContext(), seq, isTerminator);
                    synchronized (mInactiveLock) {
                        mInactiveLock.notify();
                    }
                }
                return;
            } catch (Exception e) {
                Log.w("MUM_AUDIO", "Failed to parse protobuf audio", e);
            }
        }

        byte msgFlags = (byte) (data[0] & 0x1f);
        PacketBuffer pds = new PacketBuffer(data, data.length);
        pds.skip(1);
        int session = (int) pds.readLong();
        int seq = (int) pds.readLong();

        User user = mListener.getUser(session);
        if (user == null) {
            user = new User(session, "User " + session);
        }

        HumlaUDPMessageType codec = messageType;

        Log.i("MUM_AUDIO", "queueVoiceData session=" + session + ", seq=" + seq + ", codec=" + codec + ", user=" + user.getName() + ", left=" + pds.left());

        if(!user.isLocalMuted()) {
            // Synchronize so we don't destroy an output while we add a buffer to it.
            mPacketLock.lock();
            AudioOutputSpeech aop = mAudioOutputs.get(session);
            if(aop != null && aop.getCodec() != codec) {
                aop.destroy();
                aop = null;
            }
            if(aop == null) {
                try {
                    aop = new AudioOutputSpeech(user, codec, mBufferSize, this);
                } catch (NativeAudioException e) {
                    Log.e("MUM_AUDIO", "Failed to create audio user " + user.getName(), e);
                    mPacketLock.unlock();
                    return;
                }
                Log.i("MUM_AUDIO", "Created audio user " + user.getName() + " with codec " + codec);
                mAudioOutputs.put(session, aop);
            }
            mPacketLock.unlock();

            PacketBuffer dataBuffer = new PacketBuffer(pds.bufferBlock(pds.left()));
            aop.addFrameToBuffer(dataBuffer, msgFlags, seq);

            synchronized (mInactiveLock) {
                mInactiveLock.notify();
            }
        }
    }

    @Override
    public void onTalkStateUpdated(final int session, final TalkState state) {
        mMainHandler.post(new Runnable() {
            @Override
            public void run() {
                final User user = mListener.getUser(session);
                if(user != null && user.getTalkState() != state) {
                    user.setTalkState(state);
                    mListener.onUserTalkStateUpdated(user);
                }
            }
        });
    }

    public static interface AudioOutputListener {
        /**
         * Called when a user's talking state is changed.
         * @param user The user whose talking state has been modified.
         */
        public void onUserTalkStateUpdated(User user);

        /**
         * Used to set audio-related user data.
         * @return The user for the associated session.
         */
        public User getUser(int session);
    }
}
