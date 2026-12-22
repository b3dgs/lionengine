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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static com.b3dgs.lionengine.network.WireData.hex;
import static com.b3dgs.lionengine.network.WireData.written;

import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link PacketCodec} and {@link PacketHeader}: the 21-byte header and its salted CRC32 against bytes computed
 * independently, every packet type, and the corrupted, foreign, truncated, unknown and malformed packets dropped and
 * counted by cause without exception (REQ-NET-003, ADR-0039 section 2, ADR-0100).
 */
final class PacketCodecTest
{

    /**
     * Reference packet: {@code DATA}, token {@code 0x0123456789ABCDEF}, sequence {@code 0x1234}, ack {@code 0xFFFF},
     * ack bits {@code 0x80000001}, content varint {@code 300} and string {@code "LionEngine"}; checksum computed with
     * an independent CRC32 (Python {@code zlib.crc32}) over {@code "LION"}, version {@code 2} on 4 bytes, then the
     * bytes after the checksum.
     */
    private static final String REFERENCE = "AEBB77CC" + "05" + "0123456789ABCDEF" + "1234" + "FFFF" + "80000001"
                                            + "AC02" + "0A4C696F6E456E67696E65";
    /** Token of the reference packet. */
    private static final long TOKEN = 0x0123456789ABCDEFL;
    /** Another protocol version. */
    private static final int OTHER = PacketCodec.PROTOCOL_VERSION + 1;
    /** Capacity of the test packets. */
    private static final int CAPACITY = 1200;

    /** Drop counts per codec, as a session keeps them. */
    private final Map<PacketCodec, int[]> counts = new IdentityHashMap<>();

    /**
     * Writes the reference packet.
     *
     * @param codec The codec.
     * @return The writer holding the packet.
     */
    private static NetWriter writeReference(PacketCodec codec)
    {
        final PacketHeader header = new PacketHeader();
        header.set(PacketType.DATA, TOKEN, 0x1234, 0xFFFF, 0x80000001);
        final NetWriter writer = new NetWriter(CAPACITY);
        PacketCodec.begin(writer, header);
        writer.writeVarInt(300);
        writer.writeString("LionEngine", 16);
        codec.seal(writer);
        return writer;
    }

    /**
     * Returns a reader loaded with bytes.
     *
     * @param data The bytes.
     * @param length The number of bytes loaded.
     * @return The reader.
     */
    private static NetReader reader(byte[] data, int length)
    {
        final NetReader reader = new NetReader(CAPACITY);
        reader.load(data, 0, length);
        return reader;
    }

    /**
     * Returns a header with recognizable values, to see that a refused packet leaves it unchanged.
     *
     * @return The header.
     */
    private static PacketHeader sentinel()
    {
        final PacketHeader header = new PacketHeader();
        header.set(PacketType.DISCONNECT, -7L, 7, 8, 9);
        return header;
    }

    /**
     * Asserts that a header holds the sentinel values.
     *
     * @param header The header.
     */
    private static void assertSentinel(PacketHeader header)
    {
        assertEquals(PacketType.DISCONNECT, header.getType());
        assertEquals(-7L, header.getToken());
        assertEquals(7, header.getSequence());
        assertEquals(8, header.getAck());
        assertEquals(9, header.getAckBits());
    }

    /**
     * Asserts the drop counts of a codec.
     *
     * @param codec The codec.
     * @param truncated The expected truncated packets.
     * @param checksum The expected checksum failures.
     * @param unknownType The expected unknown types.
     * @param malformed The expected malformed contents.
     */
    private void assertDrops(PacketCodec codec, int truncated, int checksum, int unknownType, int malformed)
    {
        final int[] actual = drops(codec);
        assertEquals(truncated, actual[DropCause.TRUNCATED.ordinal()]);
        assertEquals(checksum, actual[DropCause.CHECKSUM.ordinal()]);
        assertEquals(unknownType, actual[DropCause.UNKNOWN_TYPE.ordinal()]);
        assertEquals(malformed, actual[DropCause.MALFORMED.ordinal()]);
    }

    /**
     * Opens a packet, counting the cause of its drop for the codec as a session does.
     *
     * @param codec The codec.
     * @param reader The reader.
     * @param header The header.
     * @return {@code true} if the packet can be read.
     */
    private boolean open(PacketCodec codec, NetReader reader, PacketHeader header)
    {
        return count(codec, codec.open(reader, header));
    }

    /**
     * Closes a packet, counting a malformed content for the codec as a session does.
     *
     * @param codec The codec.
     * @param reader The reader.
     * @return {@code true} if the content was read without failure.
     */
    private boolean close(PacketCodec codec, NetReader reader)
    {
        return count(codec, PacketCodec.close(reader));
    }

    /**
     * Counts a drop cause for a codec.
     *
     * @param codec The codec.
     * @param cause The cause, or {@code null} when accepted.
     * @return {@code true} if accepted.
     */
    private boolean count(PacketCodec codec, DropCause cause)
    {
        if (cause != null)
        {
            drops(codec)[cause.ordinal()]++;
        }
        return cause == null;
    }

    /**
     * Returns the drop counts of a codec.
     *
     * @param codec The codec.
     * @return The counts by cause ordinal.
     */
    private int[] drops(PacketCodec codec)
    {
        return counts.computeIfAbsent(codec, key -> new int[DropCause.values().length]);
    }

    /**
     * The header layout, big-endian, and its salted CRC32 match bytes computed independently.
     */
    @Test
    void testReferenceBytes()
    {
        final NetWriter writer = writeReference(new PacketCodec());

        assertArrayEquals(hex(REFERENCE), written(writer));
        assertEquals(PacketHeader.SIZE + 13, writer.getSize());
    }

    /**
     * The reference packet opens: header fields, then its content, then a clean close.
     */
    @Test
    void testOpenReference()
    {
        final PacketCodec codec = new PacketCodec();
        final byte[] packet = hex(REFERENCE);
        final NetReader reader = reader(packet, packet.length);
        final PacketHeader header = new PacketHeader();

        assertTrue(open(codec, reader, header));
        assertEquals(PacketType.DATA, header.getType());
        assertEquals(TOKEN, header.getToken());
        assertEquals(0x1234, header.getSequence());
        assertEquals(0xFFFF, header.getAck());
        assertEquals(0x80000001, header.getAckBits());
        assertEquals(PacketHeader.SIZE, reader.getPosition());
        assertEquals(300, reader.readVarInt());
        assertEquals("LionEngine", reader.readString(16));
        assertTrue(close(codec, reader));
        assertDrops(codec, 0, 0, 0, 0);
    }

    /**
     * Every type goes through, with the extreme values of each field; a packet of the header alone is valid.
     *
     * @param type The type.
     */
    @ParameterizedTest
    @EnumSource(PacketType.class)
    void testTypes(PacketType type)
    {
        final PacketCodec codec = new PacketCodec();
        final PacketHeader header = new PacketHeader();
        header.set(type, Long.MIN_VALUE, 65535, 0, -1);
        final NetWriter writer = new NetWriter(PacketHeader.SIZE);
        PacketCodec.begin(writer, header);
        codec.seal(writer);

        final PacketHeader read = sentinel();

        assertTrue(open(codec, reader(writer.getBuffer(), writer.getSize()), read));
        assertEquals(type, read.getType());
        assertEquals(Long.MIN_VALUE, read.getToken());
        assertEquals(65535, read.getSequence());
        assertEquals(0, read.getAck());
        assertEquals(-1, read.getAckBits());
        assertEquals(type.getCode(), writer.getBuffer()[PacketHeader.CHECKSUM_BYTES]);
    }

    /**
     * The wire codes follow the order of ADR-0039 then ADR-0474, from {@code 0}; other codes are unknown.
     */
    @Test
    void testTypeCodes()
    {
        final PacketType[] order =
        {
            PacketType.INFO_REQUEST, PacketType.INFO_RESPONSE, PacketType.CONNECT_REQUEST, PacketType.CONNECT_ACCEPT,
            PacketType.CONNECT_REJECT, PacketType.DATA, PacketType.DISCONNECT, PacketType.CONNECT_CHALLENGE
        };
        for (int code = 0; code < order.length; code++)
        {
            assertEquals(code, order[code].getCode());
            assertEquals(order[code], PacketType.fromCode(code));
        }
        assertEquals(order.length, PacketType.values().length);
        assertNull(PacketType.fromCode(-1));
        assertNull(PacketType.fromCode(order.length));
        assertNull(PacketType.fromCode(255));
    }

    /**
     * Each single flipped bit of a packet, checksum included, is dropped as a checksum failure.
     */
    @Test
    void testCorrupted()
    {
        final PacketCodec codec = new PacketCodec();
        final byte[] packet = hex(REFERENCE);
        final PacketHeader header = sentinel();
        for (int index = 0; index < packet.length; index++)
        {
            for (int bit = 0; bit < Byte.SIZE; bit++)
            {
                final byte[] corrupted = packet.clone();
                corrupted[index] ^= (byte) (1 << bit);

                assertFalse(open(codec, reader(corrupted, corrupted.length), header));
            }
        }

        assertDrops(codec, 0, packet.length * Byte.SIZE, 0, 0);
        assertSentinel(header);
    }

    /**
     * A packet of another protocol id or version fails the checksum both ways; each protocol opens its own.
     *
     * @param foreignChecksum The checksum of the reference content under the foreign protocol, computed independently.
     * @param id The protocol id.
     * @param version The protocol version.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "720D5977, 1279872847, 1", "AEBB77CC, 1279872846, 2", "BD934EBF, 1279872846, 1"
    })
    void testForeign(String foreignChecksum, int id, int version)
    {
        final PacketCodec ours = new PacketCodec();
        final PacketCodec foreign = new PacketCodec(id, version);
        final NetWriter writer = writeReference(foreign);
        final boolean same = id == PacketCodec.PROTOCOL_ID && version == PacketCodec.PROTOCOL_VERSION;

        assertArrayEquals(hex(foreignChecksum), Arrays.copyOf(writer.getBuffer(), PacketHeader.CHECKSUM_BYTES));
        assertEquals(Boolean.valueOf(same),
                     Boolean.valueOf(open(ours, reader(writer.getBuffer(), writer.getSize()), new PacketHeader())));
        assertTrue(open(foreign, reader(writer.getBuffer(), writer.getSize()), new PacketHeader()));

        final byte[] packet = hex(REFERENCE);

        assertEquals(Boolean.valueOf(same), Boolean.valueOf(open(foreign, reader(packet, packet.length),
                                                                         new PacketHeader())));
        assertDrops(ours, 0, same ? 0 : 1, 0, 0);
        assertDrops(foreign, 0, same ? 0 : 1, 0, 0);
    }

    /**
     * A connect or information request of another protocol version, at least 512 bytes, is recognized by its frozen
     * prefix; another type, a short request, the same version or a wrong checksum are not (ADR-0103, ADR-0110).
     */
    @Test
    void testForeignRequest()
    {
        final PacketCodec ours = new PacketCodec();
        final PacketCodec foreign = new PacketCodec(PacketCodec.PROTOCOL_ID, OTHER);
        for (final PacketType type : PacketType.values())
        {
            final NetReader reader = new NetReader(UdpTransport.HIGHEST_MAX_PAYLOAD);
            reader.load(request(foreign, type, OTHER, Protocol.MIN_REQUEST));
            final boolean request = type == PacketType.CONNECT_REQUEST || type == PacketType.INFO_REQUEST;
            assertEquals(request ? type : null, ours.getForeignRequest(reader));

            reader.load(request(foreign, type, OTHER, Protocol.MIN_REQUEST - 1));
            assertNull(ours.getForeignRequest(reader));
            reader.load(request(ours, type, PacketCodec.PROTOCOL_VERSION, Protocol.MIN_REQUEST));
            assertNull(ours.getForeignRequest(reader));
            reader.load(request(foreign, type, OTHER + 1, Protocol.MIN_REQUEST));
            assertNull(ours.getForeignRequest(reader));
        }
    }

    /**
     * Writes a request with the frozen prefix, padded, sealed by a codec.
     *
     * @param codec The codec.
     * @param type The type.
     * @param version The protocol version of the prefix.
     * @param size The size.
     * @return The writer.
     */
    private static NetWriter request(PacketCodec codec, PacketType type, int version, int size)
    {
        final NetWriter writer = new NetWriter(UdpTransport.HIGHEST_MAX_PAYLOAD);
        final PacketHeader header = new PacketHeader();
        header.set(type, 0L, 0, AckWindow.INITIAL_ACK, 0);
        PacketCodec.begin(writer, header);
        writer.writeInt(version);
        writer.writeLong(1L);
        while (writer.getSize() < size)
        {
            writer.writeByte((byte) 0);
        }
        codec.seal(writer);
        return writer;
    }

    /**
     * A packet shorter than the header is truncated; one cut after the header fails its checksum.
     */
    @Test
    void testTruncated()
    {
        final PacketCodec codec = new PacketCodec();
        final byte[] packet = hex(REFERENCE);
        final PacketHeader header = sentinel();
        for (int length = 0; length < packet.length; length++)
        {
            assertFalse(open(codec, reader(packet, length), header));
        }

        assertDrops(codec, PacketHeader.SIZE, packet.length - PacketHeader.SIZE, 0, 0);
        assertSentinel(header);
    }

    /**
     * A packet with a valid checksum but an unknown type is dropped.
     *
     * @param code The unknown type code.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        8, 9, 127, 128, 255
    })
    void testUnknownType(int code)
    {
        final PacketCodec codec = new PacketCodec();
        final NetWriter writer = writeReference(codec);
        writer.getBuffer()[PacketHeader.CHECKSUM_BYTES] = (byte) code;
        codec.seal(writer);
        final PacketHeader header = sentinel();

        assertFalse(open(codec, reader(writer.getBuffer(), writer.getSize()), header));
        assertDrops(codec, 0, 0, 1, 0);
        assertSentinel(header);
    }

    /**
     * A content read past its end, or with a value refused by its codec, is dropped as malformed at the close.
     */
    @Test
    void testMalformedContent()
    {
        final PacketCodec codec = new PacketCodec();
        final byte[] packet = hex(REFERENCE);
        final PacketHeader header = new PacketHeader();

        final NetReader pastEnd = reader(packet, packet.length);
        assertTrue(open(codec, pastEnd, header));
        assertEquals(300, pastEnd.readVarInt());
        assertEquals(0x0A4C696F6E456E67L, pastEnd.readLong());
        assertEquals(0L, pastEnd.readLong());

        assertFalse(close(codec, pastEnd));

        final NetReader refused = reader(packet, packet.length);
        assertTrue(open(codec, refused, header));
        assertEquals(300, refused.readVarInt());
        refused.fail();

        assertFalse(close(codec, refused));

        final NetReader shortString = reader(packet, packet.length);
        assertTrue(open(codec, shortString, header));
        assertEquals(300, shortString.readVarInt());
        assertEquals("", shortString.readString(5));

        assertFalse(close(codec, shortString));
        assertDrops(codec, 0, 0, 0, 3);
    }

    /**
     * Missing arguments, a writer too small for the header, a packet shorter than its header and sequence numbers out
     * of range are refused.
     */
    @Test
    void testRefused()
    {
        final PacketCodec codec = new PacketCodec();
        final PacketHeader header = new PacketHeader();
        final NetWriter writer = new NetWriter(CAPACITY);
        final NetReader reader = new NetReader(CAPACITY);
        final NetWriter small = new NetWriter(PacketHeader.SIZE - 1);

        assertThrows(IllegalArgumentException.class, () -> PacketCodec.begin(null, header));
        assertThrows(IllegalArgumentException.class, () -> PacketCodec.begin(writer, null));
        assertThrows(IllegalArgumentException.class, () -> PacketCodec.begin(small, header));
        assertThrows(IllegalArgumentException.class, () -> codec.seal(null));
        assertThrows(IllegalArgumentException.class, () -> codec.seal(small));
        assertThrows(IllegalArgumentException.class, () -> codec.open(null, header));
        assertThrows(IllegalArgumentException.class, () -> codec.open(reader, null));
        assertThrows(IllegalArgumentException.class, () -> PacketCodec.close(null));
        assertThrows(IllegalArgumentException.class, () -> header.set(null, 0L, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> header.set(PacketType.DATA, 0L, -1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> header.set(PacketType.DATA, 0L, 65536, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> header.set(PacketType.DATA, 0L, 0, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> header.set(PacketType.DATA, 0L, 0, 65536, 0));
        assertEquals(PacketType.DATA, header.getType());
        assertDrops(codec, 0, 0, 0, 0);
    }
}
