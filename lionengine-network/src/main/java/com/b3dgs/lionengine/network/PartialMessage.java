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
 * An unreliable message being reassembled from its fragments, received in any order (REQ-NET-004, ADR-0106).
 *
 * <p>
 * Fragment {@code i} is copied at {@code i} times the fragment size; the message is complete once every fragment
 * arrived. Its array grows to the largest message it held and is then reused. Runtime thread; not thread-safe.
 * </p>
 */
final class PartialMessage
{
    /** {@code true} when the fragment of the index arrived. */
    private final boolean[] received = new boolean[Protocol.MAX_FRAGMENTS];
    /** Bytes of the message, fragment {@code i} at {@code i * fragmentSize}. */
    private byte[] data = new byte[0];
    /** Stream id. */
    private int stream;
    /** Stream sequence. */
    private int sequence;
    /** Fragments of the message. */
    private int count;
    /** Fragments not arrived yet. */
    private int missing;
    /** Fragment size of the connection. */
    private int fragmentSize;
    /** Length of the last fragment, once arrived. */
    private int lastLength;
    /** Time of the first fragment, in nanoseconds. */
    private long start;
    /** {@code true} while a message is being reassembled. */
    private boolean used;

    /**
     * Creates an unused partial message.
     */
    PartialMessage()
    {
        super();
    }

    /**
     * Starts reassembling a message.
     *
     * @param streamId The stream id.
     * @param streamSequence The stream sequence.
     * @param fragments The fragments of the message, {@code 2} to {@value Protocol#MAX_FRAGMENTS}.
     * @param size The fragment size of the connection.
     * @param now The time of its first fragment, in nanoseconds.
     */
    void start(int streamId, int streamSequence, int fragments, int size, long now)
    {
        stream = streamId;
        sequence = streamSequence;
        count = fragments;
        missing = fragments;
        fragmentSize = size;
        lastLength = 0;
        start = now;
        used = true;
        for (int i = 0; i < fragments; i++)
        {
            received[i] = false;
        }
        final int capacity = fragments * size;
        if (data.length < capacity)
        {
            data = new byte[capacity];
        }
    }

    /**
     * Copies a fragment, once.
     *
     * @param index Its index, below the count.
     * @param packet The bytes of the packet.
     * @param offset The index of its first byte in the packet.
     * @param length Its length, checked against the fragment size.
     */
    void put(int index, byte[] packet, int offset, int length)
    {
        if (!received[index])
        {
            System.arraycopy(packet, offset, data, index * fragmentSize, length);
            received[index] = true;
            missing--;
            if (index == count - 1)
            {
                lastLength = length;
            }
        }
    }

    /**
     * Forgets the message.
     */
    void clear()
    {
        used = false;
    }

    /**
     * Tells whether a message is being reassembled.
     *
     * @return {@code true} if used.
     */
    boolean isUsed()
    {
        return used;
    }

    /**
     * Tells whether the message is complete.
     *
     * @return {@code true} once every fragment arrived.
     */
    boolean isComplete()
    {
        return used && missing == 0;
    }

    /**
     * Tells whether the message was kept for its lifetime.
     *
     * @param now The current time, in nanoseconds.
     * @param lifetime The lifetime, in nanoseconds.
     * @return {@code true} if used and started at least {@code lifetime} ago.
     */
    boolean isExpired(long now, long lifetime)
    {
        return used && Protocol.elapsed(now, start, lifetime);
    }

    /**
     * Tells whether this is the message of a stream sequence.
     *
     * @param streamId The stream id.
     * @param streamSequence The stream sequence.
     * @return {@code true} if used for it.
     */
    boolean matches(int streamId, int streamSequence)
    {
        return used && stream == streamId && sequence == streamSequence;
    }

    /**
     * Returns the stream id.
     *
     * @return The stream id.
     */
    int getStream()
    {
        return stream;
    }

    /**
     * Returns the stream sequence.
     *
     * @return The stream sequence.
     */
    int getSequence()
    {
        return sequence;
    }

    /**
     * Returns the fragments of the message.
     *
     * @return The count.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the time of the first fragment.
     *
     * @return The time, in nanoseconds.
     */
    long getStart()
    {
        return start;
    }

    /**
     * Returns the bytes of the complete message.
     *
     * @return The bytes, valid from {@code 0} to {@link #getLength()}.
     */
    byte[] getData()
    {
        return data;
    }

    /**
     * Returns the length of the complete message.
     *
     * @return The length, in bytes.
     */
    int getLength()
    {
        return (count - 1) * fragmentSize + lastLength;
    }
}
