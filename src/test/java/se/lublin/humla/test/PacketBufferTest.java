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

import se.lublin.humla.net.PacketBuffer;

public class PacketBufferTest extends TestCase {

    public void testVarintWriteReadSmall() {
        assertVarintRoundtrip(0);
        assertVarintRoundtrip(1);
        assertVarintRoundtrip(0x7F);
    }

    public void testVarintWriteReadTwoBytes() {
        assertVarintRoundtrip(0x80);
        assertVarintRoundtrip(0x3FFF);
    }

    public void testVarintWriteReadThreeBytes() {
        assertVarintRoundtrip(0x4000);
        assertVarintRoundtrip(0x1FFFFF);
    }

    public void testVarintWriteReadFourBytes() {
        assertVarintRoundtrip(0x200000);
        assertVarintRoundtrip(0x0FFFFFFF);
    }

    public void testVarintWriteRead32Bit() {
        assertVarintRoundtrip(0x10000000L);
        assertVarintRoundtrip(0x7FFFFFFFL);
        assertVarintRoundtrip(0x80000000L);
        assertVarintRoundtrip(0xFFFFFFFFL);
    }

    public void testVarintWriteRead64Bit() {
        assertVarintRoundtrip(0x100000000L);
        assertVarintRoundtrip(0x123456789ABCDEFL);
        assertVarintRoundtrip(0x7FFFFFFFFFFFFFFFL);
    }

    public void testVarintWriteReadNegative() {
        assertVarintRoundtrip(-1);
        assertVarintRoundtrip(-2);
        assertVarintRoundtrip(-3);
        assertVarintRoundtrip(-4);
        assertVarintRoundtrip(-5);
        assertVarintRoundtrip(-1000);
        assertVarintRoundtrip(-100000);
    }

    public void testFloatRoundtrip() {
        PacketBuffer pb = PacketBuffer.allocate(64);
        pb.writeFloat(1.234f);
        pb.writeFloat(-56.78f);
        pb.writeFloat(0.0f);

        pb.rewind();
        assertEquals(1.234f, pb.readFloat(), 0.0001f);
        assertEquals(-56.78f, pb.readFloat(), 0.0001f);
        assertEquals(0.0f, pb.readFloat(), 0.0001f);
    }

    public void testDoubleRoundtrip() {
        PacketBuffer pb = PacketBuffer.allocate(64);
        pb.writeDouble(1.23456789012345);
        pb.writeDouble(-9876.5432109876);
        pb.writeDouble(0.0);

        pb.rewind();
        assertEquals(1.23456789012345, pb.readDouble(), 0.0000000001);
        assertEquals(-9876.5432109876, pb.readDouble(), 0.0000000001);
        assertEquals(0.0, pb.readDouble(), 0.0000000001);
    }

    public void testOpusHeaderRoundtrip() {
        // Typical Opus headers in Mumble
        int encodedLength = 80;
        int sizeWithoutTerminator = encodedLength;
        int sizeWithTerminator = encodedLength | (1 << 13);

        PacketBuffer pb = PacketBuffer.allocate(64);
        pb.writeLong(sizeWithoutTerminator);
        pb.writeLong(sizeWithTerminator);

        pb.rewind();
        long h1 = pb.readLong();
        assertEquals(80, (int)(h1 & ((1 << 13) - 1)));
        assertFalse((h1 & (1 << 13)) > 0);

        long h2 = pb.readLong();
        assertEquals(80, (int)(h2 & ((1 << 13) - 1)));
        assertTrue((h2 & (1 << 13)) > 0);
    }

    private void assertVarintRoundtrip(long value) {
        PacketBuffer pb = PacketBuffer.allocate(64);
        pb.writeLong(value);
        pb.rewind();
        long read = pb.readLong();
        assertEquals("Failed varint roundtrip for value: " + value, value, read);
    }
}
