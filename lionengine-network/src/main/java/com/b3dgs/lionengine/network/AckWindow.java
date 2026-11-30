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
 * Received sequence numbers of a connection, as sent back in the header: the newest received sequence (the ack) and a
 * 32-bit field for the 32 sequences before it (REQ-NET-003, ADR-0039 section 2, ADR-0100).
 *
 * <p>
 * Bit {@code i} of the ack bits, {@code 1 << i}, is set when the sequence {@code ack - 1 - i} was received, with
 * wrap-around. Before anything is received the ack is {@code 65535} and the bits are {@code 0}: the sequence before
 * {@code 0}, the first sequence a peer sends, so that it names a packet that is not in flight (a peer sends
 * {@code 65535} only after {@code 65535} packets, long after a peer that receives nothing has timed out). A sequence
 * newer than the ack moves the window; an older one within 32 sets its bit; an older one beyond 32, or exactly
 * {@code 32768} away, cannot be acknowledged. No allocation. Runtime thread; not thread-safe.
 * </p>
 */
final class AckWindow
{
    /** Number of sequences before the ack in the ack bits. */
    static final int BITS = 32;
    /** Ack before anything is received: the sequence before {@code 0}. */
    static final int INITIAL_ACK = Sequences.MASK;

    /**
     * Tells whether a header acknowledges a sequence number: it is the ack, or its bit is set.
     *
     * @param ack The ack of the header.
     * @param ackBits The ack bits of the header.
     * @param sequence The sequence number sent.
     * @return {@code true} if acknowledged.
     */
    static boolean isAcknowledged(int ack, int ackBits, int sequence)
    {
        final int back = (ack - sequence) & Sequences.MASK;
        return back == 0 || back <= BITS && (ackBits & (1 << (back - 1))) != 0;
    }

    /** Newest received sequence number. */
    private int ack = INITIAL_ACK;
    /** Received sequence numbers before the ack. */
    private int ackBits;
    /** {@code true} once a sequence number was received. */
    private boolean received;

    /**
     * Creates an empty window: ack {@value #INITIAL_ACK}, no ack bit.
     */
    AckWindow()
    {
        super();
    }

    /**
     * Records a received sequence number.
     *
     * @param sequence The sequence number, its low 16 bits used.
     * @return {@code true} if recorded, {@code false} if already received or too old to be acknowledged.
     */
    boolean receive(int sequence)
    {
        final int value = sequence & Sequences.MASK;
        final boolean recorded;
        if (!received)
        {
            received = true;
            ack = value;
            recorded = true;
        }
        else if (Sequences.isNewer(value, ack))
        {
            advance((value - ack) & Sequences.MASK);
            ack = value;
            recorded = true;
        }
        else
        {
            recorded = recordOlder((ack - value) & Sequences.MASK);
        }
        return recorded;
    }

    /**
     * Forgets every received sequence number, at the start of a connection.
     */
    void reset()
    {
        ack = INITIAL_ACK;
        ackBits = 0;
        received = false;
    }

    /**
     * Tells whether a sequence number was received.
     *
     * @return {@code true} once one was received.
     */
    boolean hasReceived()
    {
        return received;
    }

    /**
     * Returns the ack: the newest received sequence number.
     *
     * @return The ack, {@value #INITIAL_ACK} before anything is received.
     */
    int getAck()
    {
        return ack;
    }

    /**
     * Returns the ack bits: bit {@code i} set when {@code ack - 1 - i} was received.
     *
     * @return The ack bits.
     */
    int getAckBits()
    {
        return ackBits;
    }

    /**
     * Moves the window to a newer ack, the old ack becoming a bit.
     *
     * @param distance The distance from the old ack to the new one, in {@code [1, 32767]}.
     */
    private void advance(int distance)
    {
        if (distance < BITS)
        {
            ackBits = (ackBits << distance) | (1 << (distance - 1));
        }
        else if (distance == BITS)
        {
            ackBits = 1 << (BITS - 1);
        }
        else
        {
            ackBits = 0;
        }
    }

    /**
     * Records a sequence number that is not newer than the ack.
     *
     * @param back The distance from the sequence number to the ack, in {@code [0, 32768]}.
     * @return {@code true} if recorded.
     */
    private boolean recordOlder(int back)
    {
        boolean recorded = false;
        if (back > 0 && back <= BITS)
        {
            final int bit = 1 << (back - 1);
            recorded = (ackBits & bit) == 0;
            ackBits |= bit;
        }
        return recorded;
    }
}
