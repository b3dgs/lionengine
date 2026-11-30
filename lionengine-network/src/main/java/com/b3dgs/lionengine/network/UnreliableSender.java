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
 * Unreliable messages queued for one peer until the next update sends them, each once, with the next sequence of its
 * stream (REQ-NET-004, REQ-NET-016, ADR-0039 section 3, ADR-0106).
 *
 * <p>
 * The messages are copied one after another into one array, each as a record: stream ({@code uint8}), sequence
 * ({@code uint16}), length ({@code int}), bytes. The array doubles when a message does not fit and is then reused, so
 * that queuing the same traffic every step allocates nothing. Runtime thread; not thread-safe.
 * </p>
 */
final class UnreliableSender
{
    /** Initial capacity of the queue, in bytes: one large datagram. */
    private static final int INITIAL_CAPACITY = UdpTransport.HIGHEST_MAX_PAYLOAD;
    /** Bytes of a record before the message: stream, sequence and length. */
    private static final int RECORD_BYTES = 1 + 2 + NetWriter.INT_BYTES;
    /** Offset of the sequence in a record. */
    private static final int SEQUENCE_OFFSET = 1;
    /** Offset of the length in a record. */
    private static final int LENGTH_OFFSET = 1 + 2;

    /** Next sequence of each stream. */
    private final int[] sequences = new int[Protocol.STREAMS];
    /** Records of the queued messages. */
    private byte[] queue = new byte[INITIAL_CAPACITY];
    /** Bytes queued. */
    private int queued;
    /** Offset of the record being read, from {@link #rewind()}. */
    private int current;
    /** Offset of the next record to read. */
    private int nextRecord;

    /**
     * Creates an empty queue.
     */
    UnreliableSender()
    {
        super();
    }

    /**
     * Forgets the queued messages and the sequences, at the start of a connection.
     */
    void reset()
    {
        for (int i = 0; i < Protocol.STREAMS; i++)
        {
            sequences[i] = 0;
        }
        clear();
    }

    /**
     * Queues a message with the next sequence of its stream.
     *
     * @param stream The stream id, in {@code [0, 255]}.
     * @param data The bytes, copied.
     * @param length The number of bytes.
     */
    void add(int stream, byte[] data, int length)
    {
        final int needed = queued + RECORD_BYTES + length;
        if (needed > queue.length)
        {
            final byte[] grown = new byte[Math.max(needed, queue.length * 2)];
            System.arraycopy(queue, 0, grown, 0, queued);
            queue = grown;
        }
        final int sequence = sequences[stream];
        sequences[stream] = Sequences.next(sequence);
        queue[queued] = (byte) stream;
        queue[queued + SEQUENCE_OFFSET] = (byte) (sequence >>> NetWriter.BYTE_BITS);
        queue[queued + SEQUENCE_OFFSET + 1] = (byte) sequence;
        for (int i = 0; i < NetWriter.INT_BYTES; i++)
        {
            final int shift = (NetWriter.INT_BYTES - 1 - i) * NetWriter.BYTE_BITS;
            queue[queued + LENGTH_OFFSET + i] = (byte) (length >>> shift);
        }
        System.arraycopy(data, 0, queue, queued + RECORD_BYTES, length);
        queued = needed;
    }

    /**
     * Starts reading the queued messages from the first.
     */
    void rewind()
    {
        current = 0;
        nextRecord = 0;
    }

    /**
     * Moves to the next queued message.
     *
     * @return {@code true} if there is one, read with the getters.
     */
    boolean next()
    {
        current = nextRecord;
        final boolean found = current < queued;
        if (found)
        {
            nextRecord = current + RECORD_BYTES + getLength();
        }
        return found;
    }

    /**
     * Forgets the queued messages, once sent.
     */
    void clear()
    {
        queued = 0;
        rewind();
    }

    /**
     * Tells whether messages are queued.
     *
     * @return {@code true} if at least one is queued.
     */
    boolean isEmpty()
    {
        return queued == 0;
    }

    /**
     * Returns the stream of the current message.
     *
     * @return The stream id.
     */
    int getStream()
    {
        return queue[current] & NetWriter.BYTE_MASK;
    }

    /**
     * Returns the sequence of the current message.
     *
     * @return The stream sequence.
     */
    int getSequence()
    {
        return ((queue[current + SEQUENCE_OFFSET] & NetWriter.BYTE_MASK) << NetWriter.BYTE_BITS)
               | (queue[current + SEQUENCE_OFFSET + 1] & NetWriter.BYTE_MASK);
    }

    /**
     * Returns the length of the current message.
     *
     * @return The length, in bytes.
     */
    int getLength()
    {
        return PacketCodec.getInt(queue, current + LENGTH_OFFSET);
    }

    /**
     * Returns the offset of the current message in {@link #getQueue()}.
     *
     * @return The index of its first byte.
     */
    int getOffset()
    {
        return current + RECORD_BYTES;
    }

    /**
     * Returns the array of the records.
     *
     * @return The array, shared, valid until the next message is queued.
     */
    byte[] getQueue()
    {
        return queue;
    }
}
