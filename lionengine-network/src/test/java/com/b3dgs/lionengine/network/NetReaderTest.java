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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static com.b3dgs.lionengine.network.WireData.SMILE;
import static com.b3dgs.lionengine.network.WireData.bytes;
import static com.b3dgs.lionengine.network.WireData.hex;
import static com.b3dgs.lionengine.network.WireData.text;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link NetReader}: round trips of every value type with its boundary values, the read past the end, the strict
 * varints, booleans and UTF-8 strings refused without exception, and the sticky failure (REQ-NET-015, REQ-NET-003,
 * ADR-0039 sections 2 and 9, ADR-0100).
 */
final class NetReaderTest
{
    /**
     * Returns a reader loaded with the bytes of a writer.
     *
     * @param writer The writer.
     * @return The reader.
     */
    private static NetReader reader(NetWriter writer)
    {
        final NetReader reader = new NetReader(writer.getCapacity());
        reader.load(writer);
        return reader;
    }

    /**
     * Returns a reader loaded with bytes.
     *
     * @param data The bytes, in hexadecimal.
     * @return The reader.
     */
    private static NetReader reader(String data)
    {
        final byte[] bytes = hex(data);
        final NetReader reader = new NetReader(bytes.length + 1);
        reader.load(bytes, 0, bytes.length);
        return reader;
    }

    /**
     * Asserts that a reader failed and that every later read returns its default value.
     *
     * @param reader The reader.
     */
    private static void assertFailed(NetReader reader)
    {
        assertTrue(reader.hasFailed());
        assertEquals(0, reader.readByte());
        assertFalse(reader.readBoolean());
        assertEquals(0, reader.readInt());
        assertEquals(0L, reader.readLong());
        assertEquals(0, reader.readVarInt());
        assertEquals(0, reader.readSignedVarInt());
        assertEquals(0L, reader.readVarLong());
        assertEquals(0L, reader.readSignedVarLong());
        assertEquals(0, Float.floatToRawIntBits(reader.readFloat()));
        assertEquals(0L, Double.doubleToRawLongBits(reader.readDouble()));
        assertEquals("", reader.readString(8));
        assertEquals(0, reader.readUnsignedShort());
        assertTrue(reader.hasFailed());
    }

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
        assertThrows(IllegalArgumentException.class, () -> new NetReader(capacity));
    }

    /**
     * A load outside its array, larger than the capacity or without data is refused.
     */
    @Test
    void testLoadRefused()
    {
        final NetReader reader = new NetReader(4);
        final byte[] data = new byte[8];
        final NetWriter large = new NetWriter(8);
        large.writeLong(1L);

        assertThrows(IllegalArgumentException.class, () -> reader.load(null, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> reader.load(data, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> reader.load(data, 0, -1));
        assertThrows(IllegalArgumentException.class, () -> reader.load(data, 6, 3));
        assertThrows(IllegalArgumentException.class, () -> reader.load(data, 0, 5));
        assertThrows(IllegalArgumentException.class, () -> reader.load((NetWriter) null));
        assertThrows(IllegalArgumentException.class, () -> reader.load(large));
        assertEquals(0, reader.getSize());
    }

    /**
     * Sizes and positions follow the loads and the reads; a load copies its bytes.
     */
    @Test
    void testPositions()
    {
        final NetReader reader = new NetReader(8);
        final byte[] data = bytes(9, 0, 0, 0, 1, 7);

        assertEquals(8, reader.getCapacity());
        assertEquals(0, reader.getSize());
        assertEquals(0, reader.getRemaining());

        reader.load(data, 1, 5);
        data[1] = 9;

        assertEquals(5, reader.getSize());
        assertEquals(0, reader.getPosition());
        assertEquals(1, reader.readInt());
        assertEquals(4, reader.getPosition());
        assertEquals(1, reader.getRemaining());
        assertEquals(7, reader.readByte());
        assertEquals(0, reader.getRemaining());
        assertFalse(reader.hasFailed());
    }

    /**
     * Every fixed-size value and its boundaries read back exactly.
     */
    @Test
    void testFixedRoundTrip()
    {
        final NetWriter writer = new NetWriter(128);
        writer.writeByte(Byte.MIN_VALUE);
        writer.writeByte(Byte.MAX_VALUE);
        writer.writeBoolean(true);
        writer.writeBoolean(false);
        writer.writeInt(Integer.MIN_VALUE);
        writer.writeInt(Integer.MAX_VALUE);
        writer.writeInt(-1);
        writer.writeLong(Long.MIN_VALUE);
        writer.writeLong(Long.MAX_VALUE);
        writer.writeLong(0x0102030405060708L);

        final NetReader reader = reader(writer);

        assertEquals(Byte.MIN_VALUE, reader.readByte());
        assertEquals(Byte.MAX_VALUE, reader.readByte());
        assertTrue(reader.readBoolean());
        assertFalse(reader.readBoolean());
        assertEquals(Integer.MIN_VALUE, reader.readInt());
        assertEquals(Integer.MAX_VALUE, reader.readInt());
        assertEquals(-1, reader.readInt());
        assertEquals(Long.MIN_VALUE, reader.readLong());
        assertEquals(Long.MAX_VALUE, reader.readLong());
        assertEquals(0x0102030405060708L, reader.readLong());
        assertEquals(0, reader.getRemaining());
        assertFalse(reader.hasFailed());
    }

    /**
     * {@code float} values read back with their exact bits: zeros, extremes, infinities and a NaN payload.
     *
     * @param bits The bits of the value.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, 0x80000000, 0x00000001, 0x007FFFFF, 0x00800000, 0x7F7FFFFF, 0x3F800000, 0xBF800000, 0x7F800000,
        0xFF800000, 0x7FC00000, 0x7FC12345, 0xFFC00001
    })
    void testFloatRoundTrip(int bits)
    {
        final NetWriter writer = new NetWriter(4);
        writer.writeFloat(Float.intBitsToFloat(bits));

        assertEquals(bits, Float.floatToRawIntBits(reader(writer).readFloat()));
    }

    /**
     * {@code double} values read back with their exact bits: zeros, extremes, infinities and a NaN payload.
     *
     * @param bits The bits of the value.
     */
    @ParameterizedTest
    @ValueSource(longs =
    {
        0L, 0x8000000000000000L, 1L, 0x000FFFFFFFFFFFFFL, 0x0010000000000000L, 0x7FEFFFFFFFFFFFFFL,
        0x3FF0000000000000L, 0x3FB999999999999AL, 0x7FF0000000000000L, 0xFFF0000000000000L, 0x7FF8000000000000L,
        0x7FF8000012345678L, 0xFFF8000000000001L
    })
    void testDoubleRoundTrip(long bits)
    {
        final NetWriter writer = new NetWriter(8);
        writer.writeDouble(Double.longBitsToDouble(bits));

        assertEquals(bits, Double.doubleToRawLongBits(reader(writer).readDouble()));
    }

    /**
     * Unsigned and zigzag varints of an {@code int} read back, at the boundaries of each byte count.
     *
     * @param value The value.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, 1, -1, 63, 64, -64, -65, 127, 128, 16383, 16384, 2097151, 2097152, 268435455, 268435456,
        Integer.MAX_VALUE, Integer.MIN_VALUE
    })
    void testVarIntRoundTrip(int value)
    {
        final NetWriter writer = new NetWriter(16);
        writer.writeVarInt(value);
        writer.writeSignedVarInt(value);

        final NetReader reader = reader(writer);

        assertEquals(value, reader.readVarInt());
        assertEquals(value, reader.readSignedVarInt());
        assertEquals(0, reader.getRemaining());
        assertFalse(reader.hasFailed());
    }

    /**
     * Unsigned and zigzag varints of a {@code long} read back, at the boundaries of each byte count.
     *
     * @param value The value.
     */
    @ParameterizedTest
    @ValueSource(longs =
    {
        0L, 1L, -1L, 63L, -64L, 127L, 128L, 0xFFFFFFFFL, 0x100000000L, 0x7FFFFFFFFFFFFFL, 0x80000000000000L,
        Long.MAX_VALUE, Long.MIN_VALUE, Long.MIN_VALUE + 1L
    })
    void testVarLongRoundTrip(long value)
    {
        final NetWriter writer = new NetWriter(32);
        writer.writeVarLong(value);
        writer.writeSignedVarLong(value);

        final NetReader reader = reader(writer);

        assertEquals(value, reader.readVarLong());
        assertEquals(value, reader.readSignedVarLong());
        assertEquals(0, reader.getRemaining());
        assertFalse(reader.hasFailed());
    }

    /**
     * The shortest forms at the edges of the {@code int} range are accepted.
     */
    @Test
    void testVarIntEdges()
    {
        assertEquals(-1, reader("FFFFFFFF0F").readVarInt());
        assertEquals(Integer.MIN_VALUE, reader("8080808008").readVarInt());
        assertEquals(128, reader("8001").readVarInt());
        assertEquals(-1L, reader("FFFFFFFFFFFFFFFFFF01").readVarLong());
        assertEquals(Long.MIN_VALUE, reader("80808080808080808001").readVarLong());
    }

    /**
     * An {@code int} varint that is cut, longer than 5 bytes, with bits beyond 32, or not in its shortest form fails.
     *
     * @param data The bytes, in hexadecimal.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "", "80", "FFFF", "8000", "FF00", "80808000", "8080808000", "8080808010", "808080808F", "FFFFFFFF1F",
        "FFFFFFFF8F01", "FFFFFFFFFF0F"
    })
    void testVarIntRefused(String data)
    {
        final NetReader reader = reader(data);

        assertEquals(0, reader.readVarInt());
        assertFailed(reader);
    }

    /**
     * A zigzag varint is refused like an unsigned one.
     */
    @Test
    void testSignedVarRefused()
    {
        final NetReader reader = reader("8100");

        assertEquals(0, reader.readSignedVarInt());
        assertFailed(reader);

        final NetReader longReader = reader("FFFFFFFFFFFFFFFFFF03");

        assertEquals(0L, longReader.readSignedVarLong());
        assertFailed(longReader);
    }

    /**
     * A {@code long} varint that is cut, longer than 10 bytes, with bits beyond 64, or not in its shortest form fails.
     *
     * @param data The bytes, in hexadecimal.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "", "FF", "8000", "FFFFFFFFFFFFFFFFFF02", "FFFFFFFFFFFFFFFFFF81", "80808080808080808000",
        "8080808080808080808001", "FFFFFFFFFFFFFFFFFF"
    })
    void testVarLongRefused(String data)
    {
        final NetReader reader = reader(data);

        assertEquals(0L, reader.readVarLong());
        assertFailed(reader);
    }

    /**
     * A boolean byte other than {@code 0} or {@code 1} fails.
     *
     * @param data The byte, in hexadecimal.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "02", "FF", "80", "7F"
    })
    void testBooleanRefused(String data)
    {
        final NetReader reader = reader(data);

        assertFalse(reader.readBoolean());
        assertFailed(reader);
    }

    /**
     * A read past the end fails, returns its default value, and every later read too, even with bytes left; the next
     * load clears the failure.
     */
    @Test
    void testReadPastEnd()
    {
        final byte[] data = hex("0102030405060708");
        final NetReader reader = new NetReader(8);

        reader.load(data, 0, 3);
        assertEquals(0, reader.readInt());
        assertEquals(0, reader.getPosition());
        assertFailed(reader);

        reader.load(data, 0, 7);
        assertEquals(0L, reader.readLong());
        assertFailed(reader);

        reader.load(data, 0, 1);
        assertEquals(1, reader.readByte());
        assertEquals(0, reader.readByte());
        assertFailed(reader);

        reader.load(data, 0, 0);
        assertFalse(reader.readBoolean());
        assertFailed(reader);

        reader.load(data, 0, 3);
        assertEquals(0, Float.floatToRawIntBits(reader.readFloat()));
        assertFailed(reader);

        reader.load(data, 0, 1);
        assertEquals(0, reader.readUnsignedShort());
        assertFailed(reader);

        reader.load(data, 0, 8);
        assertEquals(0x0102030405060708L, reader.readLong());
        assertFalse(reader.hasFailed());
    }

    /**
     * A codec marks a value out of its range with {@link NetReader#fail()}; the next load clears it.
     */
    @Test
    void testFail()
    {
        final NetReader reader = reader("01020304");

        assertEquals(1, reader.readByte());

        reader.fail();

        assertFailed(reader);

        reader.load(hex("05"), 0, 1);

        assertFalse(reader.hasFailed());
        assertEquals(5, reader.readByte());
    }

    /**
     * Unsigned 16-bit values read big-endian.
     */
    @Test
    void testUnsignedShort()
    {
        final NetReader reader = reader("FFFE0001");

        assertEquals(65534, reader.readUnsignedShort());
        assertEquals(1, reader.readUnsignedShort());
        assertFalse(reader.hasFailed());
    }

    /**
     * Strings read back: empty, ASCII, two-, three- and four-byte sequences, at their maximum length.
     *
     * @param units The UTF-16 code units of the string, in hexadecimal.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "0041", "004C 0069 006F 006E", "00E9 20AC D83D DE00", "007F 0080 07FF 0800 D7FF E000 FFFD FFFF",
        "DBFF DFFF D800 DC00", "0000"
    })
    void testStringRoundTrip(String units)
    {
        final String value = text(units);
        final NetWriter writer = new NetWriter(64);
        writer.writeString(value, value.length());
        writer.writeString("", 0);

        final NetReader reader = reader(writer);

        assertEquals(value, reader.readString(value.length()));
        assertEquals("", reader.readString(0));
        assertEquals(0, reader.getRemaining());
        assertFalse(reader.hasFailed());
    }

    /**
     * A string longer than its maximum fails, in UTF-16 code units: a supplementary character counts as two.
     */
    @Test
    void testStringTooLong()
    {
        final NetWriter writer = new NetWriter(64);
        writer.writeString("abcd", 4);
        writer.writeString(SMILE, 2);

        final NetReader reader = reader(writer);

        assertEquals("abcd", reader.readString(4));
        assertEquals(SMILE, reader.readString(2));

        reader.load(writer);

        assertEquals("", reader.readString(3));
        assertFailed(reader);

        reader.load(writer);
        reader.readString(4);

        assertEquals("", reader.readString(1));
        assertFailed(reader);
    }

    /**
     * A byte count above three bytes per code unit of the maximum fails before the bytes are decoded.
     */
    @Test
    void testStringByteCountAboveMaximum()
    {
        final NetReader reader = reader("07" + "41424344454647");

        assertEquals("", reader.readString(2));
        assertEquals(1, reader.getPosition());
        assertFailed(reader);
    }

    /**
     * A byte count past the end, negative as an {@code int}, or a malformed varint fails.
     *
     * @param data The bytes, in hexadecimal.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "054142", "FFFFFFFF0F41", "8000", "80", ""
    })
    void testStringPrefixRefused(String data)
    {
        final NetReader reader = reader(data);

        assertEquals("", reader.readString(Integer.MAX_VALUE));
        assertFailed(reader);
    }

    /**
     * Bytes that are not well-formed UTF-8 fail: a continuation byte first, an overlong form, a surrogate code point,
     * a code point above {@code U+10FFFF}, an invalid byte, a cut sequence or a missing continuation byte.
     *
     * @param data The UTF-8 bytes after the byte count, in hexadecimal.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "80", "BF", "C080", "C1BF", "C3", "C328", "C3C3", "E08080", "E09FBF", "EDA080", "EDBFBF", "E282", "E2822C",
        "F0808080", "F08FBFBF", "F4908080", "F5808080", "F8", "FE", "FF", "F09F98", "F09F9828", "41E282"
    })
    void testMalformedUtf8(String data)
    {
        final int count = data.length() / 2;
        final NetReader reader = reader(String.format("%02X", Integer.valueOf(count)) + data);

        assertEquals("", reader.readString(count));
        assertFailed(reader);
    }

    /**
     * Well-formed UTF-8 at the edges of each sequence length reads as the JDK decoder reads it.
     *
     * @param data The UTF-8 bytes after the byte count, in hexadecimal.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "00", "7F", "C280", "DFBF", "E0A080", "E0BFBF", "ED9FBF", "EE8080", "EFBFBF", "F0908080", "F48FBFBF",
        "F3BFBFBF", "41C3A9E282ACF09F9880"
    })
    void testWellFormedUtf8(String data)
    {
        final int count = data.length() / 2;
        final NetReader reader = reader(String.format("%02X", Integer.valueOf(count)) + data);

        assertEquals(new String(hex(data), StandardCharsets.UTF_8), reader.readString(count));
        assertFalse(reader.hasFailed());
        assertEquals(0, reader.getRemaining());
    }

    /**
     * A negative maximum length is an invalid argument of the local code.
     */
    @Test
    void testNegativeMaximumRefused()
    {
        final NetReader reader = reader("00");

        assertThrows(IllegalArgumentException.class, () -> reader.readString(-1));
        assertFalse(reader.hasFailed());
    }

    /**
     * Bytes are read into a range of an array and skipped, up to the last one.
     */
    @Test
    void testBytes()
    {
        final NetReader reader = reader("0102030405");
        final byte[] target = new byte[4];

        reader.skip(1);
        reader.readBytes(target, 1, 3);
        reader.readBytes(target, 4, 0);
        reader.skip(0);

        assertArrayEquals(new byte[]
        {
            0, 2, 3, 4
        }, target);
        assertEquals(1, reader.getRemaining());

        reader.skip(1);

        assertEquals(0, reader.getRemaining());
        assertFalse(reader.hasFailed());
    }

    /**
     * A count of bytes from the network that is negative, past the end or over the room of the array fails the reader,
     * the array unchanged; a range out of the array is an invalid argument of the local code.
     *
     * @param count The count.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        -1, Integer.MIN_VALUE, 3, 5, Integer.MAX_VALUE
    })
    void testBytesRefused(int count)
    {
        final byte[] target = new byte[4];
        final NetReader reader = reader("0102");

        reader.readBytes(target, 0, count);

        assertFailed(reader);
        assertArrayEquals(new byte[4], target);

        final NetReader skipped = reader("0102");
        skipped.skip(count);

        assertFailed(skipped);
        assertThrows(IllegalArgumentException.class, () -> reader.readBytes(null, 0, count));
        assertThrows(IllegalArgumentException.class, () -> reader.readBytes(target, -1, count));
        assertThrows(IllegalArgumentException.class, () -> reader.readBytes(target, 5, count));
    }
}
