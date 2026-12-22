/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.network;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static com.b3dgs.lionengine.network.WireData.SMILE;
import static com.b3dgs.lionengine.network.WireData.bytes;
import static com.b3dgs.lionengine.network.WireData.hex;
import static com.b3dgs.lionengine.network.WireData.text;
import static com.b3dgs.lionengine.network.WireData.written;

import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link NetWriter}: the exact bytes of every value, big-endian, the varint and zigzag forms, UTF-8 strings and
 * the refused writes (REQ-NET-015, ADR-0039 section 9, ADR-0100).
 */
final class NetWriterTest
{
    /**
     * A capacity below 1 is refused.
     *
     * @param capacity The capacity.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, -1, Integer.MIN_VALUE
    })
    void testCapacityRefused(int capacity)
    {
        assertThrows(IllegalArgumentException.class, () -> new NetWriter(capacity));
    }

    /**
     * Capacity, size and remaining bytes follow the writes, and clear starts again.
     */
    @Test
    void testSizes()
    {
        final NetWriter writer = new NetWriter(16);

        assertEquals(16, writer.getCapacity());
        assertEquals(0, writer.getSize());
        assertEquals(16, writer.getRemaining());

        writer.writeInt(1);
        writer.writeByte((byte) 2);

        assertEquals(5, writer.getSize());
        assertEquals(11, writer.getRemaining());

        writer.clear();

        assertEquals(0, writer.getSize());
        assertEquals(16, writer.getRemaining());
        assertEquals(16, writer.getCapacity());
    }

    /**
     * Fixed-size values are written big-endian with their exact bits.
     */
    @Test
    void testFixedValues()
    {
        final NetWriter writer = new NetWriter(64);

        writer.writeByte((byte) -2);
        writer.writeBoolean(true);
        writer.writeBoolean(false);
        writer.writeInt(0x01020304);
        writer.writeInt(-1);
        writer.writeLong(0x0102030405060708L);
        writer.writeFloat(1.0F);
        writer.writeFloat(Float.intBitsToFloat(0x7FC12345));
        writer.writeDouble(-2.0);
        writer.writeDouble(Double.longBitsToDouble(0x7FF8000012345678L));

        assertArrayEquals(hex("FE0100" + "01020304" + "FFFFFFFF" + "0102030405060708" + "3F800000" + "7FC12345"
                              + "C000000000000000" + "7FF8000012345678"),
                          written(writer));
    }

    /**
     * Unsigned varints: 7 bits per byte, least significant group first.
     *
     * @param value The value.
     * @param expected The expected bytes, in hexadecimal.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 00", "1, 01", "127, 7F", "128, 8001", "300, AC02", "16383, FF7F", "16384, 808001",
        "2147483647, FFFFFFFF07", "-1, FFFFFFFF0F", "-2147483648, 8080808008"
    })
    void testVarInt(int value, String expected)
    {
        final NetWriter writer = new NetWriter(8);

        writer.writeVarInt(value);

        assertArrayEquals(hex(expected), written(writer));
        assertEquals(writer.getSize(), NetWriter.varIntBytes(value));
    }

    /**
     * Unsigned varints of a {@code long}: up to 10 bytes.
     *
     * @param value The value.
     * @param expected The expected bytes, in hexadecimal.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 00", "127, 7F", "128, 8001", "4294967295, FFFFFFFF0F", "9223372036854775807, FFFFFFFFFFFFFFFF7F",
        "-1, FFFFFFFFFFFFFFFFFF01", "-9223372036854775808, 80808080808080808001"
    })
    void testVarLong(long value, String expected)
    {
        final NetWriter writer = new NetWriter(16);

        writer.writeVarLong(value);

        assertArrayEquals(hex(expected), written(writer));
        assertEquals(writer.getSize(), NetWriter.varLongBytes(value));
    }

    /**
     * Zigzag maps small negative values to small unsigned ones.
     *
     * @param value The signed value.
     * @param expected The expected bytes, in hexadecimal.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 00", "-1, 01", "1, 02", "-2, 03", "-64, 7F", "63, 7E", "64, 8001", "-65, 8101",
        "2147483647, FEFFFFFF0F", "-2147483648, FFFFFFFF0F"
    })
    void testSignedVarInt(int value, String expected)
    {
        final NetWriter writer = new NetWriter(8);

        writer.writeSignedVarInt(value);

        assertArrayEquals(hex(expected), written(writer));
    }

    /**
     * Zigzag of a {@code long}.
     *
     * @param value The signed value.
     * @param expected The expected bytes, in hexadecimal.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 00", "-1, 01", "1, 02", "-64, 7F", "64, 8001", "9223372036854775807, FEFFFFFFFFFFFFFFFF01",
        "-9223372036854775808, FFFFFFFFFFFFFFFFFF01"
    })
    void testSignedVarLong(long value, String expected)
    {
        final NetWriter writer = new NetWriter(16);

        writer.writeSignedVarLong(value);

        assertArrayEquals(hex(expected), written(writer));
    }

    /**
     * Strings: the UTF-8 byte count, then the UTF-8 bytes, supplementary characters on 4 bytes.
     */
    @Test
    void testString()
    {
        final NetWriter writer = new NetWriter(64);

        writer.writeString("", 0);
        writer.writeString("Lion", 4);
        writer.writeString(text(0xE9, 0x20AC, 0xD83D, 0xDE00), 4);
        writer.writeString(text(0x7F, 0x80, 0x7FF, 0x800, 0xFFFF), 5);

        assertArrayEquals(hex("00" + "044C696F6E" + "09C3A9E282ACF09F9880" + "0B7FC280DFBFE0A080EFBFBF"),
                          written(writer));
    }

    /**
     * The byte count of a long string is a varint of several bytes.
     */
    @Test
    void testLongString()
    {
        final NetWriter writer = new NetWriter(256);

        writer.writeString("a".repeat(200), 200);

        assertEquals(202, writer.getSize());
        assertArrayEquals(bytes(0xC8, 0x01, 'a'), Arrays.copyOf(written(writer), 3));
    }

    /**
     * A string with an unpaired surrogate is refused and nothing is written.
     *
     * @param units The UTF-16 code units of the string, in hexadecimal.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "D83D", "0061 D83D", "DE00", "DE00 D83D", "D83D 0061", "D83D D83D"
    })
    void testUnpairedSurrogateRefused(String units)
    {
        final String value = text(units);
        final NetWriter writer = new NetWriter(64);

        assertThrows(IllegalArgumentException.class, () -> writer.writeString(value, 8));
        assertEquals(0, writer.getSize());
    }

    /**
     * A {@code null} string, a string over its maximum and a negative maximum are refused.
     */
    @Test
    void testStringRefused()
    {
        final NetWriter writer = new NetWriter(64);

        assertThrows(IllegalArgumentException.class, () -> writer.writeString(null, 8));
        assertThrows(IllegalArgumentException.class, () -> writer.writeString("abc", 2));
        assertThrows(IllegalArgumentException.class, () -> writer.writeString("", -1));
        assertThrows(IllegalArgumentException.class, () -> writer.writeString(SMILE, 1));
        assertEquals(0, writer.getSize());
    }

    /**
     * A write that does not fit is refused, writes nothing, and the writer stays usable.
     */
    @Test
    void testOverflow()
    {
        final NetWriter writer = new NetWriter(3);
        writer.writeByte((byte) 1);
        writer.writeByte((byte) 2);
        writer.writeByte((byte) 3);

        assertThrows(IllegalArgumentException.class, () -> writer.writeByte((byte) 4));
        assertThrows(IllegalArgumentException.class, () -> writer.writeBoolean(true));
        assertEquals(3, writer.getSize());

        writer.clear();
        writer.writeByte((byte) 9);

        assertThrows(IllegalArgumentException.class, () -> writer.writeInt(1));
        assertThrows(IllegalArgumentException.class, () -> writer.writeLong(1L));
        assertThrows(IllegalArgumentException.class, () -> writer.writeFloat(1.0F));
        assertThrows(IllegalArgumentException.class, () -> writer.writeDouble(1.0));
        assertThrows(IllegalArgumentException.class, () -> writer.writeVarInt(-1));
        assertThrows(IllegalArgumentException.class, () -> writer.writeSignedVarInt(Integer.MIN_VALUE));
        assertThrows(IllegalArgumentException.class, () -> writer.writeVarLong(1L << 14));
        assertThrows(IllegalArgumentException.class, () -> writer.writeSignedVarLong(Long.MIN_VALUE));
        assertThrows(IllegalArgumentException.class, () -> writer.writeString("ab", 2));
        assertEquals(1, writer.getSize());

        writer.writeVarInt(300);

        assertArrayEquals(bytes(9, 0xAC, 0x02), written(writer));
    }

    /**
     * A string whose prefix fits but not its bytes is refused whole.
     */
    @Test
    void testStringOverflow()
    {
        final NetWriter writer = new NetWriter(3);
        final String euro = text(0x20AC);

        assertThrows(IllegalArgumentException.class, () -> writer.writeString(euro, 1));
        assertEquals(0, writer.getSize());

        writer.writeString(text(0xE9), 1);

        assertArrayEquals(bytes(2, 0xC3, 0xA9), written(writer));
    }

    /**
     * Varint sizes at the boundaries of each byte count.
     */
    @Test
    void testVarSizes()
    {
        assertEquals(1, NetWriter.varIntBytes(0));
        assertEquals(1, NetWriter.varIntBytes(0x7F));
        assertEquals(2, NetWriter.varIntBytes(0x80));
        assertEquals(2, NetWriter.varIntBytes(0x3FFF));
        assertEquals(3, NetWriter.varIntBytes(0x4000));
        assertEquals(4, NetWriter.varIntBytes(0x1FFFFF + 1));
        assertEquals(5, NetWriter.varIntBytes(0x0FFFFFFF + 1));
        assertEquals(5, NetWriter.varIntBytes(-1));
        assertEquals(1, NetWriter.varLongBytes(0L));
        assertEquals(9, NetWriter.varLongBytes(Long.MAX_VALUE));
        assertEquals(10, NetWriter.varLongBytes(-1L));
        assertEquals(-1L, NetWriter.utf8Bytes(text(0xD83D)));
        assertEquals(4L, NetWriter.utf8Bytes(SMILE));
    }

    /**
     * The low 16 bits of a sequence number are written on 2 bytes, and 4 bytes already written can be replaced.
     */
    @Test
    void testShortAndSetInt()
    {
        final NetWriter writer = new NetWriter(8);

        writer.writeInt(0);
        writer.writeShort(0x1FFFE);
        writer.setInt(0, 0xA1B2C3D4);

        assertArrayEquals(hex("A1B2C3D4FFFE"), written(writer));
    }

    /**
     * Bytes are written from a range of an array and copied out whole; a range out of its array, a missing array and
     * bytes that do not fit are refused, nothing being written.
     */
    @Test
    void testBytes()
    {
        final NetWriter writer = new NetWriter(4);
        writer.writeBytes(bytes(1, 2, 3, 4, 5), 1, 3);
        writer.writeBytes(bytes(9), 1, 0);

        assertArrayEquals(bytes(2, 3, 4), written(writer));

        final byte[] target = new byte[5];
        writer.copyTo(target, 2);

        assertArrayEquals(bytes(0, 0, 2, 3, 4), target);
        assertThrows(IllegalArgumentException.class, () -> writer.writeBytes(target, 0, 2));
        assertThrows(IllegalArgumentException.class, () -> writer.writeBytes(null, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> writer.writeBytes(target, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> writer.writeBytes(target, 0, -1));
        assertThrows(IllegalArgumentException.class, () -> writer.writeBytes(target, 5, 1));
        assertThrows(IllegalArgumentException.class, () -> writer.writeBytes(target, Integer.MAX_VALUE, 1));
        assertThrows(IllegalArgumentException.class, () -> writer.copyTo(target, 3));
        assertThrows(IllegalArgumentException.class, () -> writer.copyTo(target, -1));
        assertThrows(IllegalArgumentException.class, () -> writer.copyTo(null, 0));
        assertArrayEquals(bytes(2, 3, 4), written(writer));
    }
}
