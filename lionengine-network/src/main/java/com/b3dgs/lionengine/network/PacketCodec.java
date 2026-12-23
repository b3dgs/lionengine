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

import java.util.zip.CRC32;

import com.b3dgs.lionengine.Checks;

/**
 * Writes and checks packet headers and their salted checksum (REQ-NET-003, REQ-NET-005, REQ-NET-013, ADR-0039
 * section 2, ADR-0100, ADR-0103, ADR-0110).
 *
 * <p>
 * The checksum is the CRC32 ({@link CRC32}) of the protocol id {@value #PROTOCOL_ID} and the protocol version
 * {@value #PROTOCOL_VERSION}, each as 4 big-endian bytes that are not sent, followed by the bytes of the packet after
 * the checksum: a packet of another game, of another protocol version or corrupted fails it. A received packet shorter
 * than the header, failing its checksum or of an unknown type is refused with its {@link DropCause}, counted by the
 * session; nothing is thrown. A connect or information request of another protocol version can still be recognized
 * by its frozen prefix (the header, then the protocol version and the nonce), so that the server answers it, with
 * {@link RejectReason#PROTOCOL_MISMATCH} or its information, sealed with that version. No allocation. Runtime thread;
 * not thread-safe.
 * </p>
 */
final class PacketCodec
{
    /** Protocol id, {@code "LION"} in ASCII, part of every checksum. */
    static final int PROTOCOL_ID = 0x4C494F4E;
    /** Protocol version, part of every checksum. */
    static final int PROTOCOL_VERSION = 2;

    /** Bytes of the salt: the protocol id and version. */
    private static final int SALT_BYTES = 2 * NetWriter.INT_BYTES;
    /** Error message of a packet shorter than its header. */
    private static final String ERROR_SHORT = "Packet shorter than its header: ";
    /** Name of the argument in the message of a check. */
    private static final String WRITER_NAME = "Writer";
    /** Name of the argument in the message of a check. */
    private static final String HEADER_NAME = "Header";
    /** Name of the argument in the message of a check. */
    private static final String READER_NAME = "Reader";

    /**
     * Stores an {@code int} on 4 big-endian bytes.
     *
     * @param target The array.
     * @param index The index of the first byte.
     * @param value The value.
     */
    private static void putInt(byte[] target, int index, int value)
    {
        for (int i = 0; i < NetWriter.INT_BYTES; i++)
        {
            target[index + i] = (byte) (value >>> ((NetWriter.INT_BYTES - 1 - i) * NetWriter.BYTE_BITS));
        }
    }

    /**
     * Reads a big-endian {@code long} from an array.
     *
     * @param source The array.
     * @param index The index of the first byte.
     * @return The value.
     */
    static long getLong(byte[] source, int index)
    {
        long value = 0L;
        for (int i = 0; i < NetWriter.LONG_BYTES; i++)
        {
            value = (value << NetWriter.BYTE_BITS) | (source[index + i] & NetWriter.BYTE_MASK);
        }
        return value;
    }

    /**
     * Reads a big-endian {@code int} from an array.
     *
     * @param source The array.
     * @param index The index of the first byte.
     * @return The value.
     */
    static int getInt(byte[] source, int index)
    {
        int value = 0;
        for (int i = 0; i < NetWriter.INT_BYTES; i++)
        {
            value = (value << NetWriter.BYTE_BITS) | (source[index + i] & NetWriter.BYTE_MASK);
        }
        return value;
    }

    /**
     * Starts a packet: clears the writer, then writes the header with a checksum of {@code 0}, so that the content
     * follows. {@link #seal(NetWriter)} writes the checksum once the content is written.
     *
     * @param writer The writer of the packet (never {@code null}).
     * @param header The header (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null} or the header does not fit.
     */
    static void begin(NetWriter writer, PacketHeader header)
    {
        Checks.notNull(writer, WRITER_NAME);
        Checks.notNull(header, HEADER_NAME);
        writer.clear();
        writer.writeInt(0);
        writer.writeByte((byte) header.getType().getCode());
        writer.writeLong(header.getToken());
        writer.writeShort(header.getSequence());
        writer.writeShort(header.getAck());
        writer.writeInt(header.getAckBits());
    }

    /**
     * Ends the reading of a packet opened by {@link #open(NetReader, PacketHeader)}: a reader that failed means a
     * malformed content.
     *
     * @param reader The reader of the packet (never {@code null}).
     * @return {@code null} if the content was read without failure, {@link DropCause#MALFORMED} otherwise.
     * @throws IllegalArgumentException If {@code reader} is {@code null}.
     */
    static DropCause close(NetReader reader)
    {
        Checks.notNull(reader, READER_NAME);
        DropCause cause = null;
        if (reader.hasFailed())
        {
            cause = DropCause.MALFORMED;
        }
        return cause;
    }

    /** Protocol id and version, fed to the checksum before the packet. */
    private final byte[] salt = new byte[SALT_BYTES];
    /** Protocol id and another version, for the packets of another protocol version. */
    private final byte[] foreignSalt = new byte[SALT_BYTES];
    /** Checksum, reset for each packet. */
    private final CRC32 crc = new CRC32();
    /** Protocol version. */
    private final int protocolVersion;

    /**
     * Creates a codec of protocol id {@value #PROTOCOL_ID} and version {@value #PROTOCOL_VERSION}.
     */
    PacketCodec()
    {
        this(PROTOCOL_ID, PROTOCOL_VERSION);
    }

    /**
     * Creates a codec of a protocol: another id or version is another game or protocol.
     *
     * @param protocolId The protocol id.
     * @param protocolVersion The protocol version.
     */
    PacketCodec(int protocolId, int protocolVersion)
    {
        this.protocolVersion = protocolVersion;
        putInt(salt, 0, protocolId);
        putInt(salt, NetWriter.INT_BYTES, protocolVersion);
        putInt(foreignSalt, 0, protocolId);
    }

    /**
     * Writes the checksum of a packet whose header and content are written.
     *
     * @param writer The writer of the packet, started by {@link #begin(NetWriter, PacketHeader)} (never
     *            {@code null}).
     * @throws IllegalArgumentException If {@code writer} is {@code null} or holds less than a header.
     */
    void seal(NetWriter writer)
    {
        seal(writer, protocolVersion);
    }

    /**
     * Writes the checksum of a packet salted with a protocol version, which may be another one than the version of
     * the codec: the answer {@link RejectReason#PROTOCOL_MISMATCH} to a client of another version is sealed with its
     * version.
     *
     * @param writer The writer of the packet, started by {@link #begin(NetWriter, PacketHeader)} (never
     *            {@code null}).
     * @param version The protocol version of the salt.
     * @throws IllegalArgumentException If {@code writer} is {@code null} or holds less than a header.
     */
    void seal(NetWriter writer, int version)
    {
        Checks.notNull(writer, WRITER_NAME);
        if (writer.getSize() < PacketHeader.SIZE)
        {
            throw new IllegalArgumentException(ERROR_SHORT + writer.getSize());
        }
        writer.setInt(0, checksum(saltOf(version), writer.getBuffer(), writer.getSize()));
    }

    /**
     * Opens a received packet: checks its size, checksum and type, then reads its header, leaving the reader at its
     * content.
     *
     * @param reader The reader, loaded with one received packet and not read yet (never {@code null}).
     * @param header The header to fill (never {@code null}), unchanged if the packet is refused.
     * @return {@code null} if the packet can be read, otherwise the cause of its drop.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    DropCause open(NetReader reader, PacketHeader header)
    {
        Checks.notNull(reader, READER_NAME);
        Checks.notNull(header, HEADER_NAME);
        final DropCause cause = check(reader);
        if (cause == null)
        {
            final PacketType type = PacketType.fromCode(reader.readByte() & NetWriter.BYTE_MASK);
            final long token = reader.readLong();
            final int sequence = reader.readUnsignedShort();
            final int ack = reader.readUnsignedShort();
            header.set(type, token, sequence, ack, reader.readInt());
        }
        return cause;
    }

    /**
     * Checks whether a received packet that failed the checksum is a connect or information request of another
     * protocol version: at least {@value Protocol#MIN_REQUEST} bytes, the type of a connect or information request,
     * another version in its frozen prefix, and a checksum right when salted with that version. Reads nothing.
     *
     * @param reader The reader, loaded with one received packet (never {@code null}).
     * @return {@link PacketType#CONNECT_REQUEST} or {@link PacketType#INFO_REQUEST} if it is such a request of another
     *         protocol version, {@code null} otherwise.
     */
    PacketType getForeignRequest(NetReader reader)
    {
        final byte[] packet = reader.getBuffer();
        final int size = reader.getSize();
        PacketType type = null;
        if (size >= Protocol.MIN_REQUEST)
        {
            type = PacketType.fromCode(packet[PacketHeader.CHECKSUM_BYTES] & NetWriter.BYTE_MASK);
        }
        if (type == PacketType.CONNECT_REQUEST || type == PacketType.INFO_REQUEST)
        {
            final int version = getInt(packet, Protocol.VERSION_OFFSET);
            if (version == protocolVersion || getInt(packet, 0) != checksum(saltOf(version), packet, size))
            {
                type = null;
            }
        }
        else
        {
            type = null;
        }
        return type;
    }

    /**
     * Returns the salt of a protocol version.
     *
     * @param version The version.
     * @return The salt of the codec for its version, the foreign salt set to the version otherwise.
     */
    private byte[] saltOf(int version)
    {
        final byte[] used;
        if (version == protocolVersion)
        {
            used = salt;
        }
        else
        {
            putInt(foreignSalt, NetWriter.INT_BYTES, version);
            used = foreignSalt;
        }
        return used;
    }

    /**
     * Checks the size, the checksum and the type of a received packet, reading its checksum.
     *
     * @param reader The reader, loaded and not read yet.
     * @return The cause of the drop, or {@code null} if accepted.
     */
    private DropCause check(NetReader reader)
    {
        DropCause cause = null;
        final int size = reader.getSize();
        if (size < PacketHeader.SIZE)
        {
            cause = DropCause.TRUNCATED;
        }
        else if (reader.readInt() != checksum(salt, reader.getBuffer(), size))
        {
            cause = DropCause.CHECKSUM;
        }
        else if (PacketType.fromCode(reader.getBuffer()[PacketHeader.CHECKSUM_BYTES] & NetWriter.BYTE_MASK) == null)
        {
            cause = DropCause.UNKNOWN_TYPE;
        }
        return cause;
    }

    /**
     * Computes the checksum of a packet: the salt, then its bytes after the checksum.
     *
     * @param saltBytes The salt.
     * @param packet The bytes of the packet.
     * @param size The size of the packet, at least the header.
     * @return The checksum, its 32 bits.
     */
    private int checksum(byte[] saltBytes, byte[] packet, int size)
    {
        crc.reset();
        crc.update(saltBytes, 0, SALT_BYTES);
        crc.update(packet, PacketHeader.CHECKSUM_BYTES, size - PacketHeader.CHECKSUM_BYTES);
        return (int) crc.getValue();
    }
}
