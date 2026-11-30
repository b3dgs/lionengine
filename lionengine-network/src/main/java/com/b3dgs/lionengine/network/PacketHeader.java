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

/**
 * Header of a packet, 21 bytes, big-endian (REQ-NET-003, ADR-0039 section 2, ADR-0100): checksum (4 bytes, written
 * last by {@link PacketCodec}), type (1), session token (8), sequence (2), ack (2), ack bits (4).
 *
 * <p>
 * A mutable holder, reused for every packet so that nothing is allocated: set before a packet is written, filled when
 * one is read. Runtime thread; not thread-safe.
 * </p>
 */
final class PacketHeader
{
    /** Bytes of the header. */
    static final int SIZE = 21;
    /** Bytes of the checksum, the first field. */
    static final int CHECKSUM_BYTES = 4;

    /** Error message of a missing type. */
    private static final String ERROR_TYPE = "Missing packet type";
    /** Error message of a sequence number out of range. */
    private static final String ERROR_SEQUENCE = "Sequence number out of [0, 65535]: ";

    /**
     * Checks that a value is a sequence number.
     *
     * @param value The value.
     * @throws IllegalArgumentException If out of {@code [0, 65535]}.
     */
    private static void checkSequence(int value)
    {
        if (value < 0 || value > Sequences.MASK)
        {
            throw new IllegalArgumentException(ERROR_SEQUENCE + value);
        }
    }

    /** Type. */
    private PacketType type = PacketType.DATA;
    /** Session token, {@code 0} before the acceptance. */
    private long token;
    /** Sequence number of the packet. */
    private int sequence;
    /** Newest sequence number received from the peer. */
    private int ack;
    /** Sequence numbers received before the ack, see {@link AckWindow}. */
    private int ackBits;

    /**
     * Creates a header: {@link PacketType#DATA}, every other field {@code 0}.
     */
    PacketHeader()
    {
        super();
    }

    /**
     * Sets every field but the checksum.
     *
     * @param type The type (never {@code null}).
     * @param token The session token, {@code 0} before the acceptance.
     * @param sequence The sequence number, in {@code [0, 65535]}.
     * @param ack The newest sequence number received, in {@code [0, 65535]}.
     * @param ackBits The sequence numbers received before the ack.
     * @throws IllegalArgumentException If {@code type} is {@code null} or a sequence number is out of range.
     */
    void set(PacketType type, long token, int sequence, int ack, int ackBits)
    {
        if (type == null)
        {
            throw new IllegalArgumentException(ERROR_TYPE);
        }
        checkSequence(sequence);
        checkSequence(ack);
        this.type = type;
        this.token = token;
        this.sequence = sequence;
        this.ack = ack;
        this.ackBits = ackBits;
    }

    /**
     * Returns the type.
     *
     * @return The type.
     */
    PacketType getType()
    {
        return type;
    }

    /**
     * Returns the session token.
     *
     * @return The token.
     */
    long getToken()
    {
        return token;
    }

    /**
     * Returns the sequence number.
     *
     * @return The sequence number, in {@code [0, 65535]}.
     */
    int getSequence()
    {
        return sequence;
    }

    /**
     * Returns the ack.
     *
     * @return The newest sequence number received by the sender, in {@code [0, 65535]}.
     */
    int getAck()
    {
        return ack;
    }

    /**
     * Returns the ack bits.
     *
     * @return Bit {@code i} set when the sender received {@code ack - 1 - i}.
     */
    int getAckBits()
    {
        return ackBits;
    }
}
