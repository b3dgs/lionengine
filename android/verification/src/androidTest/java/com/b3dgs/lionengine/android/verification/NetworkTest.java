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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.zip.CRC32;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * Runs the wire code path of {@code network} on Android API 21 (ADR-0039, ADR-0044, ADR-0100): the exact big-endian
 * bytes of every value type, the varint and zigzag forms at the edges of the {@code int} and {@code long} ranges,
 * {@code float} and {@code double} with their raw bits (a NaN payload kept), UTF-8 strings with two-, three- and
 * four-byte sequences through {@code Character.isSurrogate} and {@code new String(bytes, UTF_8)}, the strict refusals
 * (overlong, surrogate code point, cut sequence, varint too long or not in its shortest form, boolean byte), the read
 * past the end and the sticky failure, and the salted CRC32 of the reference packet with {@code java.util.zip.CRC32},
 * also with another protocol id and version. The packet header codec itself is package-private pure Java over these
 * calls and is run on the JVM. Expected values are the ones of the JVM tests of {@code lionengine-network}
 * (NetWriterTest, NetReaderTest, PacketCodecTest).
 */
@RunWith(AndroidJUnit4.class)
public final class NetworkTest
{
    /** Capacity of the test buffers. */
    private static final int CAPACITY = 256;
    /** Reference packet of PacketCodecTest, checksum computed independently with Python zlib.crc32. */
    private static final String REFERENCE = "BD934EBF" + "05" + "0123456789ABCDEF" + "1234" + "FFFF" + "80000001"
                                            + "AC02" + "0A4C696F6E456E67696E65";

    /**
     * Returns bytes from their hexadecimal form.
     *
     * @param hex The bytes, two hexadecimal digits each.
     * @return The bytes.
     */
    private static byte[] hex(String hex)
    {
        final byte[] bytes = new byte[hex.length() / 2];
        for (int i = 0; i < bytes.length; i++)
        {
            bytes[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        return bytes;
    }

    /**
     * Returns a string from its UTF-16 code units, unpaired surrogates included.
     *
     * @param units The code units.
     * @return The string.
     */
    private static String text(int... units)
    {
        final char[] chars = new char[units.length];
        for (int i = 0; i < units.length; i++)
        {
            chars[i] = (char) units[i];
        }
        return new String(chars);
    }

    /**
     * Returns the bytes written, read back one by one through a reader.
     *
     * @param writer The writer.
     * @return The bytes written.
     */
    private static byte[] written(NetWriter writer)
    {
        final NetReader reader = new NetReader(writer.getCapacity());
        reader.load(writer);
        final byte[] bytes = new byte[writer.getSize()];
        for (int i = 0; i < bytes.length; i++)
        {
            bytes[i] = reader.readByte();
        }
        return bytes;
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
     * Returns the salted checksum of a packet.
     *
     * @param id The protocol id.
     * @param version The protocol version.
     * @param packet The packet, checksum first.
     * @return The checksum.
     */
    private static int checksum(int id, int version, byte[] packet)
    {
        final NetWriter salt = new NetWriter(8);
        salt.writeInt(id);
        salt.writeInt(version);
        final CRC32 crc = new CRC32();
        crc.update(written(salt), 0, 8);
        crc.update(packet, 4, packet.length - 4);
        return (int) crc.getValue();
    }

    /**
     * Fixed-size values are written big-endian with their exact bits, and read back.
     */
    @Test
    public void testFixedValues()
    {
        final NetWriter writer = new NetWriter(CAPACITY);
        writer.writeByte((byte) -2);
        writer.writeBoolean(true);
        writer.writeBoolean(false);
        writer.writeInt(0x01020304);
        writer.writeLong(0x0102030405060708L);
        writer.writeFloat(Float.intBitsToFloat(0x7FC12345));
        writer.writeDouble(Double.longBitsToDouble(0x7FF8000012345678L));
        writer.writeDouble(-0.0);

        assertArrayEquals(hex("FE0100" + "01020304" + "0102030405060708" + "7FC12345" + "7FF8000012345678"
                              + "8000000000000000"),
                          written(writer));

        final NetReader reader = new NetReader(CAPACITY);
        reader.load(writer);

        assertEquals(-2, reader.readByte());
        assertTrue(reader.readBoolean());
        assertFalse(reader.readBoolean());
        assertEquals(0x01020304, reader.readInt());
        assertEquals(0x0102030405060708L, reader.readLong());
        assertEquals(0x7FC12345, Float.floatToRawIntBits(reader.readFloat()));
        assertEquals(0x7FF8000012345678L, Double.doubleToRawLongBits(reader.readDouble()));
        assertEquals(0x8000000000000000L, Double.doubleToRawLongBits(reader.readDouble()));
        assertEquals(0, reader.getRemaining());
        assertFalse(reader.hasFailed());
    }

    /**
     * Varints and zigzag at the edges of the ranges, with the bytes of the JVM tests.
     */
    @Test
    public void testVarints()
    {
        final NetWriter writer = new NetWriter(CAPACITY);
        writer.writeVarInt(300);
        writer.writeVarInt(-1);
        writer.writeVarInt(Integer.MIN_VALUE);
        writer.writeSignedVarInt(-65);
        writer.writeSignedVarInt(Integer.MAX_VALUE);
        writer.writeVarLong(-1L);
        writer.writeSignedVarLong(Long.MIN_VALUE);

        assertArrayEquals(hex("AC02" + "FFFFFFFF0F" + "8080808008" + "8101" + "FEFFFFFF0F" + "FFFFFFFFFFFFFFFFFF01"
                              + "FFFFFFFFFFFFFFFFFF01"),
                          written(writer));

        final NetReader reader = new NetReader(CAPACITY);
        reader.load(writer);

        assertEquals(300, reader.readVarInt());
        assertEquals(-1, reader.readVarInt());
        assertEquals(Integer.MIN_VALUE, reader.readVarInt());
        assertEquals(-65, reader.readSignedVarInt());
        assertEquals(Integer.MAX_VALUE, reader.readSignedVarInt());
        assertEquals(-1L, reader.readVarLong());
        assertEquals(Long.MIN_VALUE, reader.readSignedVarLong());
        assertFalse(reader.hasFailed());
    }

    /**
     * Strings: the UTF-8 byte count, then the bytes; read back with the JDK decoder after the strict check.
     */
    @Test
    public void testStrings()
    {
        final String value = text(0x41, 0xE9, 0x20AC, 0xD83D, 0xDE00);
        final NetWriter writer = new NetWriter(CAPACITY);
        writer.writeString(value, 5);
        writer.writeString("", 0);

        assertArrayEquals(hex("0A41C3A9E282ACF09F9880" + "00"), written(writer));

        final NetReader reader = new NetReader(CAPACITY);
        reader.load(writer);

        assertEquals(value, reader.readString(5));
        assertEquals("", reader.readString(0));
        assertFalse(reader.hasFailed());

        reader.load(writer);

        assertEquals("", reader.readString(4));
        assertTrue(reader.hasFailed());
        assertThrows(IllegalArgumentException.class, () -> writer.writeString(text(0x61, 0xD83D), 8));
        assertThrows(IllegalArgumentException.class, () -> writer.writeString("abc", 2));
    }

    /**
     * Malformed UTF-8 fails without exception: overlong, surrogate code point, above {@code U+10FFFF}, cut.
     */
    @Test
    public void testMalformedStrings()
    {
        final String[] malformed =
        {
            "0180", "02C080", "03E08080", "03EDA080", "04F4908080", "02E282", "03F09F98", "01FF"
        };
        for (final String data : malformed)
        {
            final NetReader reader = reader(data);

            assertEquals(data, "", reader.readString(8));
            assertTrue(data, reader.hasFailed());
        }
        assertEquals(text(0xD7FF), reader("03ED9FBF").readString(1));
        assertEquals(text(0xDBFF, 0xDFFF), reader("04F48FBFBF").readString(2));
    }

    /**
     * A read past the end, a varint too long or not in its shortest form and a boolean byte other than 0 or 1 fail;
     * the failure is sticky until the next load; a codec can fail the reader.
     */
    @Test
    public void testFailures()
    {
        final NetReader reader = reader("010203");

        assertEquals(0, reader.readInt());
        assertTrue(reader.hasFailed());
        assertEquals(0, reader.readByte());

        reader.load(hex("05"), 0, 1);

        assertFalse(reader.hasFailed());
        assertEquals(5, reader.readByte());

        reader.fail();

        assertTrue(reader.hasFailed());

        final String[] varints =
        {
            "8000", "8080808010", "FFFFFFFF8F01", "80"
        };
        for (final String data : varints)
        {
            final NetReader varint = reader(data);

            assertEquals(data, 0, varint.readVarInt());
            assertTrue(data, varint.hasFailed());
        }
        final NetReader varLong = reader("FFFFFFFFFFFFFFFFFF02");

        assertEquals(0L, varLong.readVarLong());
        assertTrue(varLong.hasFailed());

        final NetReader bool = reader("02");

        assertFalse(bool.readBoolean());
        assertTrue(bool.hasFailed());
        assertThrows(IllegalArgumentException.class, () -> new NetWriter(0).getCapacity());
        assertThrows(IllegalArgumentException.class, () -> new NetWriter(1).writeInt(1));
    }

    /**
     * The salted CRC32 of the reference packet, written field by field, matches the independent value, and differs
     * with another protocol id or version.
     */
    @Test
    public void testChecksum()
    {
        final NetWriter writer = new NetWriter(CAPACITY);
        writer.writeInt(0);
        writer.writeByte((byte) 5);
        writer.writeLong(0x0123456789ABCDEFL);
        writer.writeByte((byte) 0x12);
        writer.writeByte((byte) 0x34);
        writer.writeByte((byte) 0xFF);
        writer.writeByte((byte) 0xFF);
        writer.writeInt(0x80000001);
        writer.writeVarInt(300);
        writer.writeString("LionEngine", 16);
        final byte[] packet = written(writer);

        assertEquals(0xBD934EBF, checksum(0x4C494F4E, 1, packet));
        assertEquals(0x720D5977, checksum(0x4C494F4F, 1, packet));
        assertEquals(0xAEBB77CC, checksum(0x4C494F4E, 2, packet));

        final byte[] reference = hex(REFERENCE);
        System.arraycopy(reference, 0, packet, 0, 4);

        assertArrayEquals(reference, packet);
    }
}
