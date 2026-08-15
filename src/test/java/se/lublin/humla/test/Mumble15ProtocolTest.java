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

import se.lublin.humla.Constants;
import se.lublin.humla.model.Channel;
import se.lublin.humla.model.ServerSettings;
import se.lublin.humla.model.User;
import se.lublin.humla.protobuf.Mumble;

import java.util.Arrays;

/**
 * Tests Mumble 1.5 protocol encoding, listening channels, and channel enter restrictions.
 */
public class Mumble15ProtocolTest extends TestCase {

    public void testVersionV2Encoding() {
        long versionV2 = Constants.encodeVersionV2(1, 5, 0);
        assertEquals(0x0001000500000000L, versionV2);
        assertEquals(1, (int)(versionV2 >> 48));
        assertEquals(5, (int)((versionV2 >> 32) & 0xFFFF));
        assertEquals(0, (int)((versionV2 >> 16) & 0xFFFF));
    }

    public void testVersionV2ToLegacyConversion() {
        long versionV2 = Constants.encodeVersionV2(1, 5, 0);
        int major = (int) ((versionV2 >> 48) & 0xFFFF);
        int minor = (int) ((versionV2 >> 32) & 0xFFFF);
        int patch = (int) ((versionV2 >> 16) & 0xFFFF);
        int legacyVersion = (major << 16) | (minor << 8) | patch;
        assertEquals(Constants.PROTOCOL_VERSION, legacyVersion);
    }

    public void testLegacyV1ToV2Conversion() {
        int v1 = (1 << 16) | (4 << 8) | 2; // 1.4.2
        int major = (v1 >> 16) & 0xFFFF;
        int minor = (v1 >> 8) & 0xFF;
        int patch = v1 & 0xFF;
        long v2 = Constants.encodeVersionV2(major, minor, patch);

        assertEquals(1, (int) ((v2 >> 48) & 0xFFFF));
        assertEquals(4, (int) ((v2 >> 32) & 0xFFFF));
        assertEquals(2, (int) ((v2 >> 16) & 0xFFFF));
    }

    public void testListeningChannels() {
        User user = new User(1, "TestUser");
        user.addListeningChannel(10);
        user.addListeningChannel(20);
        assertEquals(2, user.getListeningChannels().size());
        assertTrue(user.getListeningChannels().contains(10));
        assertTrue(user.getListeningChannels().contains(20));

        user.removeListeningChannel(10);
        assertEquals(1, user.getListeningChannels().size());
        assertFalse(user.getListeningChannels().contains(10));
        assertTrue(user.getListeningChannels().contains(20));
    }

    public void testListeningChannelsAddIfAbsent() {
        User user = new User(1, "TestUser");
        user.addListeningChannel(10);
        user.addListeningChannel(10);
        user.addListeningChannel(10);
        assertEquals(1, user.getListeningChannels().size());
        assertTrue(user.getListeningChannels().contains(10));
    }

    public void testChannelEnterRestrictions() {
        Channel channel = new Channel(5, false);
        assertFalse(channel.isEnterRestricted());
        assertTrue(channel.canEnter());

        channel.setEnterRestricted(true);
        channel.setCanEnter(false);
        assertTrue(channel.isEnterRestricted());
        assertFalse(channel.canEnter());
    }

    public void testPluginDataTransmissionProto() throws Exception {
        Mumble.PluginDataTransmission.Builder builder = Mumble.PluginDataTransmission.newBuilder();
        builder.setSenderSession(42);
        builder.addAllReceiverSessions(Arrays.asList(1, 2, 3));
        byte[] payload = new byte[]{0x01, 0x02, 0x03, 0x04};
        builder.setData(com.google.protobuf.ByteString.copyFrom(payload));
        builder.setDataID("test_plugin");

        Mumble.PluginDataTransmission msg = builder.build();
        byte[] serialized = msg.toByteArray();

        Mumble.PluginDataTransmission parsed = Mumble.PluginDataTransmission.parseFrom(serialized);
        assertEquals(42, parsed.getSenderSession());
        assertEquals(3, parsed.getReceiverSessionsCount());
        assertEquals(1, parsed.getReceiverSessions(0));
        assertEquals(2, parsed.getReceiverSessions(1));
        assertEquals(3, parsed.getReceiverSessions(2));
        assertEquals("test_plugin", parsed.getDataID());
        assertTrue(Arrays.equals(payload, parsed.getData().toByteArray()));
    }

    public void testServerSettingsRecordingAllowed() {
        Mumble.ServerConfig.Builder configBuilder = Mumble.ServerConfig.newBuilder();
        configBuilder.setRecordingAllowed(false);
        ServerSettings settings = new ServerSettings(configBuilder.build());
        assertFalse(settings.isRecordingAllowed());

        Mumble.ServerConfig.Builder configBuilderAllowed = Mumble.ServerConfig.newBuilder();
        configBuilderAllowed.setRecordingAllowed(true);
        ServerSettings settingsAllowed = new ServerSettings(configBuilderAllowed.build());
        assertTrue(settingsAllowed.isRecordingAllowed());

        Mumble.ServerConfig.Builder defaultBuilder = Mumble.ServerConfig.newBuilder();
        ServerSettings defaultSettings = new ServerSettings(defaultBuilder.build());
        assertTrue(defaultSettings.isRecordingAllowed());
    }

    public void testChannelCompareToWithNullNames() {
        Channel c1 = new Channel(1, false);
        Channel c2 = new Channel(2, false);
        Channel c1Copy = new Channel(1, false);
        assertEquals(0, c1.compareTo(c1Copy));
        assertTrue(c1.compareTo(c2) < 0);
        assertTrue(c2.compareTo(c1) > 0);

        c1.setName("Alpha");
        assertTrue(c1.compareTo(c2) > 0);
        assertTrue(c2.compareTo(c1) < 0);

        c2.setName("Beta");
        assertTrue(c1.compareTo(c2) < 0);
    }

    public void testUserCompareToWithNullNames() {
        User u1 = new User(1, null);
        User u2 = new User(2, null);
        User u1Copy = new User(1, null);
        assertEquals(0, u1.compareTo(u1Copy));
        assertTrue(u1.compareTo(u2) < 0);
        assertTrue(u2.compareTo(u1) > 0);

        User u3 = new User(3, "Alice");
        assertTrue(u3.compareTo(u1) > 0);
        assertTrue(u1.compareTo(u3) < 0);

        User u4 = new User(4, "Bob");
        assertTrue(u3.compareTo(u4) < 0);
    }

    public void testAddSubchannelCycleAndDuplicatePrevention() {
        Channel root = new Channel(0, false);
        root.setName("Root");

        // Self-subchannel should be rejected
        root.addSubchannel(root);
        assertEquals(0, root.getSubchannels().size());

        // Null subchannel should be rejected
        root.addSubchannel(null);
        assertEquals(0, root.getSubchannels().size());

        Channel sub1 = new Channel(1, false);
        sub1.setName("Sub1");
        root.addSubchannel(sub1);
        assertEquals(1, root.getSubchannels().size());

        // Duplicate subchannel addition should be ignored
        root.addSubchannel(sub1);
        assertEquals(1, root.getSubchannels().size());
    }

    public void testGetSubchannelUserCountWithCycle() {
        Channel root = new Channel(0, false);
        root.setName("Root");
        User user = new User(1, "TestUser");
        user.setChannel(root);

        assertEquals(1, root.getSubchannelUserCount());
        // Verify no infinite recursion
        assertEquals(1, root.getSubchannelUserCount());
    }

    public void testSubchannelUserCountMultiHopCycle() {
        Channel chA = new Channel(1, false);
        chA.setName("A");
        Channel chB = new Channel(2, false);
        chB.setName("B");
        Channel chC = new Channel(3, false);
        chC.setName("C");

        chA.addSubchannel(chB);
        chB.addSubchannel(chC);
        chC.addSubchannel(chA); // 3-hop cycle

        User user = new User(10, "UserInB");
        user.setChannel(chB);

        assertEquals(1, chA.getSubchannelUserCount());
        assertEquals(1, chB.getSubchannelUserCount());
        assertEquals(1, chC.getSubchannelUserCount());
    }

    public void testUserEqualsAndHashCodeContract() {
        User u1 = new User(100, "Alice");
        u1.setUserId(1);

        User u2 = new User(100, "Alice");
        u2.setUserId(-1); // Unregistered

        assertEquals(u1, u2);
        assertEquals(u1.hashCode(), u2.hashCode());

        java.util.HashSet<User> set = new java.util.HashSet<User>();
        set.add(u1);
        assertTrue(set.contains(u2));
    }

    public void testChannelAddLinkValidation() {
        Channel chA = new Channel(1, false);
        chA.setName("ChannelA");
        Channel chB = new Channel(2, false);
        chB.setName("ChannelB");

        // Null link should be ignored safely
        chA.addLink(null);
        assertEquals(0, chA.getLinks().size());

        // Self link should be ignored safely
        chA.addLink(chA);
        assertEquals(0, chA.getLinks().size());

        // Valid link
        chA.addLink(chB);
        assertEquals(1, chA.getLinks().size());

        // Duplicate link should be ignored
        chA.addLink(chB);
        assertEquals(1, chA.getLinks().size());
    }

    public void testEncodeVersionV2LargeValues() {
        long versionV2 = Constants.encodeVersionV2(0x8000, 0x9000, 0xA000);
        assertEquals(0x8000, (int) ((versionV2 >> 48) & 0xFFFF));
        assertEquals(0x9000, (int) ((versionV2 >> 32) & 0xFFFF));
        assertEquals(0xA000, (int) ((versionV2 >> 16) & 0xFFFF));
    }

    public void testServerSrvFallbackAndIpResolution() {
        se.lublin.humla.model.Server ipServer = new se.lublin.humla.model.Server(1, "Test", "127.0.0.1", 0, "User", "Pass");
        assertEquals("127.0.0.1", ipServer.getSrvHost());
        assertEquals(Constants.DEFAULT_PORT, ipServer.getSrvPort());

        se.lublin.humla.model.Server explicitPortServer = new se.lublin.humla.model.Server(2, "Test2", "mumble.example.com", 64738, "User", "Pass");
        assertEquals("mumble.example.com", explicitPortServer.getSrvHost());
        assertEquals(64738, explicitPortServer.getSrvPort());
    }

    public void testCertificateGenerationAndKeyStoreLoading() throws Exception {
        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
        java.security.cert.X509Certificate cert = se.lublin.humla.net.HumlaCertificateGenerator.generateCertificate(baos);
        assertNotNull(cert);
        assertTrue(baos.size() > 0);

        java.security.KeyStore ks = java.security.KeyStore.getInstance("PKCS12", new org.spongycastle.jce.provider.BouncyCastleProvider());
        ks.load(new java.io.ByteArrayInputStream(baos.toByteArray()), "".toCharArray());
        assertTrue(ks.containsAlias("Humla Key"));
        assertTrue(ks.isKeyEntry("Humla Key"));
        assertNotNull(ks.getKey("Humla Key", "".toCharArray()));
    }

    public void testUserCompareToConsistencyWithEquals() {
        User u1 = new User(1, "Alice");
        User u2 = new User(2, "Alice");
        User u1Copy = new User(1, "Alice");

        assertEquals(0, u1.compareTo(u1Copy));
        assertEquals(u1, u1Copy);

        assertTrue(u1.compareTo(u2) < 0);
        assertTrue(u2.compareTo(u1) > 0);
        assertFalse(u1.equals(u2));
    }

    public void testChannelCompareToConsistencyWithEquals() {
        Channel c1 = new Channel(1, false);
        c1.setName("General");
        Channel c2 = new Channel(2, false);
        c2.setName("General");
        Channel c1Copy = new Channel(1, false);
        c1Copy.setName("General");

        assertEquals(0, c1.compareTo(c1Copy));
        assertEquals(c1, c1Copy);

        assertTrue(c1.compareTo(c2) < 0);
        assertTrue(c2.compareTo(c1) > 0);
        assertFalse(c1.equals(c2));
    }

    public void testServerNullHostHandling() {
        se.lublin.humla.model.Server nullHostServer = new se.lublin.humla.model.Server(1, "NullHost", null, 0, "User", "Pass");
        assertEquals("", nullHostServer.getSrvHost());
        assertEquals(Constants.DEFAULT_PORT, nullHostServer.getSrvPort());
    }

    public void testModelHandlerParentCyclePrevention() {
        se.lublin.humla.util.IHumlaObserver observer = new se.lublin.humla.util.HumlaObserver();
        se.lublin.humla.protocol.ModelHandler handler = new se.lublin.humla.protocol.ModelHandler(null, observer, null, null, null);

        // Create Channel 1 with Parent 0 (Root)
        Mumble.ChannelState.Builder cs1 = Mumble.ChannelState.newBuilder();
        cs1.setChannelId(1);
        cs1.setParent(0);
        cs1.setName("Channel1");
        handler.messageChannelState(cs1.build());

        // Create Channel 2 with Parent 1
        Mumble.ChannelState.Builder cs2 = Mumble.ChannelState.newBuilder();
        cs2.setChannelId(2);
        cs2.setParent(1);
        cs2.setName("Channel2");
        handler.messageChannelState(cs2.build());

        Channel ch1 = handler.getChannels().get(1);
        Channel ch2 = handler.getChannels().get(2);
        assertNotNull(ch1);
        assertNotNull(ch2);
        assertEquals(ch1, ch2.getParent());

        // Malicious or buggy message: try to set Channel 1's parent to Channel 2 (forming a 1 <-> 2 cycle)
        Mumble.ChannelState.Builder cycleMsg = Mumble.ChannelState.newBuilder();
        cycleMsg.setChannelId(1);
        cycleMsg.setParent(2);
        handler.messageChannelState(cycleMsg.build());

        // Parent of ch1 should NOT be ch2 (cycle prevented)
        assertFalse(ch1.getParent() == ch2);
    }

    public void testChannelListenerTracking() {
        Channel channel = new Channel(10, false);
        assertEquals(0, channel.getListeners().size());

        User u1 = new User(1, "Alice");
        User u2 = new User(2, "Bob");

        channel.addListener(u1);
        assertEquals(1, channel.getListeners().size());
        assertTrue(channel.getListeners().contains(u1));

        // Duplicate addition should be ignored
        channel.addListener(u1);
        assertEquals(1, channel.getListeners().size());

        // Null user should be ignored
        channel.addListener(null);
        assertEquals(1, channel.getListeners().size());

        channel.addListener(u2);
        assertEquals(2, channel.getListeners().size());
        assertTrue(channel.getListeners().contains(u2));

        channel.removeListener(u1);
        assertEquals(1, channel.getListeners().size());
        assertFalse(channel.getListeners().contains(u1));
        assertTrue(channel.getListeners().contains(u2));

        channel.clearListeners();
        assertEquals(0, channel.getListeners().size());
    }

    public void testModelHandlerChannelListenersLifecycle() {
        se.lublin.humla.util.IHumlaObserver observer = new se.lublin.humla.util.HumlaObserver();
        se.lublin.humla.protocol.ModelHandler handler = new se.lublin.humla.protocol.ModelHandler(null, observer, null, null, null);

        // Create Channel 10
        Mumble.ChannelState.Builder cs = Mumble.ChannelState.newBuilder();
        cs.setChannelId(10);
        cs.setName("Channel10");
        handler.messageChannelState(cs.build());

        Channel channel = handler.getChannel(10);
        assertNotNull(channel);
        assertEquals(0, channel.getListeners().size());

        // User 1 connects and listens to Channel 10
        Mumble.UserState.Builder us1 = Mumble.UserState.newBuilder();
        us1.setSession(1);
        us1.setName("Alice");
        us1.addListeningChannelAdd(10);
        handler.messageUserState(us1.build());

        assertEquals(1, channel.getListeners().size());
        assertEquals("Alice", channel.getListeners().get(0).getName());

        // User 2 connects and listens to Channel 10
        Mumble.UserState.Builder us2 = Mumble.UserState.newBuilder();
        us2.setSession(2);
        us2.setName("Bob");
        us2.addListeningChannelAdd(10);
        handler.messageUserState(us2.build());

        assertEquals(2, channel.getListeners().size());

        // User 1 removes listening to Channel 10
        Mumble.UserState.Builder us1Remove = Mumble.UserState.newBuilder();
        us1Remove.setSession(1);
        us1Remove.addListeningChannelRemove(10);
        handler.messageUserState(us1Remove.build());

        assertEquals(1, channel.getListeners().size());
        assertEquals("Bob", channel.getListeners().get(0).getName());

        // User 2 disconnects
        Mumble.UserRemove.Builder ur = Mumble.UserRemove.newBuilder();
        ur.setSession(2);
        ur.setActor(2);
        handler.messageUserRemove(ur.build());

        assertEquals(0, channel.getListeners().size());
        assertNull(handler.getUser(2));
    }

    public void testModelHandlerNewChannelSyncsExistingListeners() {
        se.lublin.humla.util.IHumlaObserver observer = new se.lublin.humla.util.HumlaObserver();
        se.lublin.humla.protocol.ModelHandler handler = new se.lublin.humla.protocol.ModelHandler(null, observer, null, null, null);

        // User 1 connects and starts listening to channel 20 before Channel 20 state is received
        Mumble.UserState.Builder us = Mumble.UserState.newBuilder();
        us.setSession(1);
        us.setName("Alice");
        us.addListeningChannelAdd(20);
        handler.messageUserState(us.build());

        // Channel 20 state arrives later
        Mumble.ChannelState.Builder cs = Mumble.ChannelState.newBuilder();
        cs.setChannelId(20);
        cs.setName("Channel20");
        handler.messageChannelState(cs.build());

        Channel channel20 = handler.getChannel(20);
        assertNotNull(channel20);
        assertEquals(1, channel20.getListeners().size());
        assertEquals("Alice", channel20.getListeners().get(0).getName());
    }

    public void testModelHandlerStubChannelSyncsExistingListeners() {
        se.lublin.humla.util.IHumlaObserver observer = new se.lublin.humla.util.HumlaObserver();
        se.lublin.humla.protocol.ModelHandler handler = new se.lublin.humla.protocol.ModelHandler(null, observer, null, null, null);

        // User 1 connects and listens to channel 50
        Mumble.UserState.Builder us = Mumble.UserState.newBuilder();
        us.setSession(1);
        us.setName("Alice");
        us.addListeningChannelAdd(50);
        handler.messageUserState(us.build());

        // Channel 60 arrives with parent 50 (creating stub channel 50)
        Mumble.ChannelState.Builder csChild = Mumble.ChannelState.newBuilder();
        csChild.setChannelId(60);
        csChild.setName("Child60");
        csChild.setParent(50);
        handler.messageChannelState(csChild.build());

        Channel stub50 = handler.getChannel(50);
        assertNotNull(stub50);
        assertEquals(1, stub50.getListeners().size());
        assertEquals("Alice", stub50.getListeners().get(0).getName());

        // Channel 50 state arrives later
        Mumble.ChannelState.Builder csParent = Mumble.ChannelState.newBuilder();
        csParent.setChannelId(50);
        csParent.setName("Parent50");
        handler.messageChannelState(csParent.build());

        assertEquals(1, stub50.getListeners().size());
        assertEquals("Alice", stub50.getListeners().get(0).getName());
    }

    public void testModelHandlerChannelRemoveCleansUpUserListeningChannels() {
        se.lublin.humla.util.IHumlaObserver observer = new se.lublin.humla.util.HumlaObserver();
        se.lublin.humla.protocol.ModelHandler handler = new se.lublin.humla.protocol.ModelHandler(null, observer, null, null, null);

        // Channel 10 created
        Mumble.ChannelState.Builder cs = Mumble.ChannelState.newBuilder();
        cs.setChannelId(10);
        cs.setName("Channel10");
        handler.messageChannelState(cs.build());

        // User 1 listens to Channel 10
        Mumble.UserState.Builder us = Mumble.UserState.newBuilder();
        us.setSession(1);
        us.setName("Alice");
        us.addListeningChannelAdd(10);
        handler.messageUserState(us.build());

        User user = handler.getUser(1);
        Channel channel = handler.getChannel(10);
        assertNotNull(user);
        assertNotNull(channel);
        assertTrue(user.getListeningChannels().contains(10));
        assertEquals(1, channel.getListeners().size());

        // Channel 10 removed
        Mumble.ChannelRemove.Builder cr = Mumble.ChannelRemove.newBuilder();
        cr.setChannelId(10);
        handler.messageChannelRemove(cr.build());

        assertNull(handler.getChannel(10));
        assertFalse(user.getListeningChannels().contains(10));
        assertEquals(0, channel.getListeners().size());
    }
}
