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

/**
 * Writes and checks packet headers and their salted checksum, and counts the dropped packets by cause (REQ-NET-003,
 * ADR-0039 section 2, ADR-0100).
 *
 * <p>
 * The checksum is the CRC32 ({@link CRC32}) of the protocol id {@value #PROTOCOL_ID} and the protocol version
 * {@value #PROTOCOL_VERSION}, each as 4 big-endian bytes that are not sent, followed by the bytes of the packet after
 * the checksum: a packet of another game, of another protocol version or corrupted fails it. A received packet is
 * dropped and counted when it is shorter than the header, fails its checksum, has an unknown type, or when its content
 * is malformed ({@link NetReader#hasFailed()} after it was read); nothing is thrown. No allocation. Runtime thread; not
 * thread-safe.
 * </p>
 */
final class PacketCodec
{
    /** Protocol id, {@code "LION"} in ASCII, part of every checksum. */
    static final int PROTOCOL_ID = 0x4C494F4E;
    /** Protocol version, part of every checksum. */
    static final int PROTOCOL_VERSION = 1;

    /** Bytes of the salt: the protocol id and version. */
    private static final int SALT_BYTES = 2 * NetWriter.INT_BYTES;
    /** Drop causes, by ordinal. */
    private static final DropCause[] CAUSES = DropCause.values();
    /** Error message of a missing argument. */
    private static final String ERROR_NULL = "Missing argument";
    /** Error message of a packet shorter than its header. */
    private static final String ERROR_SHORT = "Packet shorter than its header: ";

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

    /** Protocol id and version, fed to the checksum before the packet. */
    private final byte[] salt = new byte[SALT_BYTES];
    /** Checksum, reset for each packet. */
    private final CRC32 crc = new CRC32();
    /** Dropped packets, by cause ordinal. */
    private final int[] drops = new int[CAUSES.length];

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
        putInt(salt, 0, protocolId);
        putInt(salt, NetWriter.INT_BYTES, protocolVersion);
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
        if (writer == null || header == null)
        {
            throw new IllegalArgumentException(ERROR_NULL);
        }
        writer.clear();
        writer.writeInt(0);
        writer.writeByte((byte) header.getType().getCode());
        writer.writeLong(header.getToken());
        writer.writeShort(header.getSequence());
        writer.writeShort(header.getAck());
        writer.writeInt(header.getAckBits());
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
        if (writer == null)
        {
            throw new IllegalArgumentException(ERROR_NULL);
        }
        if (writer.getSize() < PacketHeader.SIZE)
        {
            throw new IllegalArgumentException(ERROR_SHORT + writer.getSize());
        }
        writer.setInt(0, checksum(writer.getBuffer(), writer.getSize()));
    }

    /**
     * Opens a received packet: checks its size, checksum and type, then reads its header, leaving the reader at its
     * content. A refused packet is counted by cause.
     *
     * @param reader The reader, loaded with one received packet and not read yet (never {@code null}).
     * @param header The header to fill (never {@code null}), unchanged if the packet is refused.
     * @return {@code true} if the packet can be read, {@code false} if it is dropped.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    boolean open(NetReader reader, PacketHeader header)
    {
        if (reader == null || header == null)
        {
            throw new IllegalArgumentException(ERROR_NULL);
        }
        final DropCause cause = check(reader);
        if (cause == null)
        {
            final PacketType type = PacketType.fromCode(reader.readByte() & NetWriter.BYTE_MASK);
            final long token = reader.readLong();
            final int sequence = reader.readUnsignedShort();
            final int ack = reader.readUnsignedShort();
            header.set(type, token, sequence, ack, reader.readInt());
        }
        else
        {
            drops[cause.ordinal()]++;
        }
        return cause == null;
    }

    /**
     * Ends the reading of a packet opened by {@link #open(NetReader, PacketHeader)}: a reader that failed means a
     * malformed content, so the packet is dropped and counted.
     *
     * @param reader The reader of the packet (never {@code null}).
     * @return {@code true} if the content was read without failure, {@code false} if the packet is dropped.
     * @throws IllegalArgumentException If {@code reader} is {@code null}.
     */
    boolean close(NetReader reader)
    {
        if (reader == null)
        {
            throw new IllegalArgumentException(ERROR_NULL);
        }
        if (reader.hasFailed())
        {
            drops[DropCause.MALFORMED.ordinal()]++;
        }
        return !reader.hasFailed();
    }

    /**
     * Returns the packets dropped for a cause since the creation.
     *
     * @param cause The cause (never {@code null}).
     * @return The count.
     * @throws IllegalArgumentException If {@code cause} is {@code null}.
     */
    int getDrops(DropCause cause)
    {
        if (cause == null)
        {
            throw new IllegalArgumentException(ERROR_NULL);
        }
        return drops[cause.ordinal()];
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
        else if (reader.readInt() != checksum(reader.getBuffer(), size))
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
     * @param packet The bytes of the packet.
     * @param size The size of the packet, at least the header.
     * @return The checksum, its 32 bits.
     */
    private int checksum(byte[] packet, int size)
    {
        crc.reset();
        crc.update(salt, 0, SALT_BYTES);
        crc.update(packet, PacketHeader.CHECKSUM_BYTES, size - PacketHeader.CHECKSUM_BYTES);
        return (int) crc.getValue();
    }
}
