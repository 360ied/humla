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
import se.lublin.humla.model.User;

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

    public void testChannelEnterRestrictions() {
        Channel channel = new Channel(5, false);
        assertFalse(channel.isEnterRestricted());
        assertTrue(channel.canEnter());

        channel.setEnterRestricted(true);
        channel.setCanEnter(false);
        assertTrue(channel.isEnterRestricted());
        assertFalse(channel.canEnter());
    }
}
