/*
 * Copyright (C) 2026 Andrew Comminos <andrew@comminos.com>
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

package se.lublin.humla.test;

import junit.framework.TestCase;

import se.lublin.humla.net.HumlaUDPMessageType;
import se.lublin.humla.protocol.AudioHandler;

/**
 * Tests for audio buffer sizing, frame calculations, and codec message types.
 */
public class AudioBufferMathTest extends TestCase {

    public void testFrameSizeCalculations() {
        // At 48000Hz, 10ms frame is 480 samples
        assertEquals(480, AudioHandler.FRAME_SIZE);
        assertEquals(48000, AudioHandler.SAMPLE_RATE);

        // At 44100Hz, 10ms frame
        int sampleRate441 = 44100;
        int frameSize441 = (sampleRate441 * AudioHandler.FRAME_SIZE) / AudioHandler.SAMPLE_RATE;
        assertEquals(441, frameSize441);

        // At 16000Hz, 10ms frame
        int sampleRate160 = 16000;
        int frameSize160 = (sampleRate160 * AudioHandler.FRAME_SIZE) / AudioHandler.SAMPLE_RATE;
        assertEquals(160, frameSize160);

        // At 8000Hz, 10ms frame
        int sampleRate80 = 8000;
        int frameSize80 = (sampleRate80 * AudioHandler.FRAME_SIZE) / AudioHandler.SAMPLE_RATE;
        assertEquals(80, frameSize80);
    }

    public void testCodecOrdinalsForVoicePackets() {
        // Mumble wire protocol assigns:
        // 0 -> CELT Alpha
        // 1 -> Ping
        // 2 -> Speex
        // 3 -> CELT Beta
        // 4 -> Opus
        assertEquals(0, HumlaUDPMessageType.UDPVoiceCELTAlpha.ordinal());
        assertEquals(1, HumlaUDPMessageType.UDPPing.ordinal());
        assertEquals(2, HumlaUDPMessageType.UDPVoiceSpeex.ordinal());
        assertEquals(3, HumlaUDPMessageType.UDPVoiceCELTBeta.ordinal());
        assertEquals(4, HumlaUDPMessageType.UDPVoiceOpus.ordinal());

        // Header byte formatting: (codec.ordinal() << 5) | (target & 0x1F)
        int opusHeaderByte = (HumlaUDPMessageType.UDPVoiceOpus.ordinal() << 5) | 0;
        assertEquals(128, opusHeaderByte);
        assertEquals(0x80, opusHeaderByte & 0xFF);

        // Decoding codec from header byte:
        int decodedType = (opusHeaderByte >> 5) & 0x7;
        assertEquals(4, decodedType);
        assertEquals(HumlaUDPMessageType.UDPVoiceOpus, HumlaUDPMessageType.values()[decodedType]);
    }

    public void testAudioTrackBufferSizingLogic() {
        // Verify buffer size in bytes is at least minBufferSize and 12-frame headroom
        int minBufferSizeMock = 8192; // Typical Android device
        int samplesPerMixChunk = AudioHandler.FRAME_SIZE * 2; // 960 samples = 20ms
        int trackBufferSizeInBytes = Math.max(minBufferSizeMock, AudioHandler.FRAME_SIZE * 12 * 2);

        assertTrue(trackBufferSizeInBytes >= minBufferSizeMock);
        assertTrue(trackBufferSizeInBytes >= AudioHandler.FRAME_SIZE * 12 * 2);
        assertEquals(11520, trackBufferSizeInBytes);
    }
}
