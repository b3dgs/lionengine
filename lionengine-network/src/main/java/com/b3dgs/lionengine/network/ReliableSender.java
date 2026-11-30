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
 * Reliable messages sent to one peer: the send queue, the window of messages in flight and their acknowledgements
 * (REQ-NET-004, ADR-0039 section 3, ADR-0106).
 *
 * <ul>
 * <li>A message is given an id ({@code uint16}, from {@code 0}, wrapping); a message larger than a packet is cut into
 * fragments, each a message with its own id, the ids of a message following each other.</li>
 * <li>The queue holds at most {@value Protocol#RELIABLE_QUEUE} messages not acknowledged; a message that would exceed
 * it is refused whole, and the connection ends with {@link DisconnectReason#OVERFLOW}.</li>
 * <li>Only the first {@value Protocol#RELIABLE_WINDOW} messages from the oldest one not acknowledged are sent (in
 * flight); each is sent again, at most once every 0.1 s, until a packet that carried it is acknowledged.</li>
 * <li>Each message in flight keeps the sequence numbers of the last {@value Protocol#COPIES} packets that carried it:
 * an acknowledgement of any of them acknowledges it, which holds for a round trip under 0.8 s.</li>
 * </ul>
 *
 * <p>
 * Arrays allocated once; a queued message keeps a copy of its bytes until acknowledged. Runtime thread; not
 * thread-safe.
 * </p>
 */
final class ReliableSender
{
    /** Mask of the queue index. */
    private static final int QUEUE_MASK = Protocol.RELIABLE_QUEUE - 1;
    /** Mask of the window index. */
    private static final int WINDOW_MASK = Protocol.RELIABLE_WINDOW - 1;
    /** Mask of the copy index. */
    private static final int COPY_MASK = Protocol.COPIES - 1;
    /** Shortest time between two copies of a message, in nanoseconds. */
    private static final long RESEND = Protocol.nanos(Protocol.RESEND_RELIABLE_INTERVAL);

    /** Bytes of each queued message, shared by its fragments, by queue index. */
    private final byte[][] data = new byte[Protocol.RELIABLE_QUEUE][];
    /** Offset of each queued message in its bytes, by queue index. */
    private final int[] offsets = new int[Protocol.RELIABLE_QUEUE];
    /** Length of each queued message, by queue index. */
    private final int[] lengths = new int[Protocol.RELIABLE_QUEUE];
    /** Fragment index of each queued message, by queue index. */
    private final int[] indexes = new int[Protocol.RELIABLE_QUEUE];
    /** Fragments of the message of each queued one, {@code 1} for a whole message, by queue index. */
    private final int[] counts = new int[Protocol.RELIABLE_QUEUE];
    /** Time of the last copy sent of each message in flight, in nanoseconds, by window index. */
    private final long[] lastSends = new long[Protocol.RELIABLE_WINDOW];
    /** Copies sent of each message in flight, by window index. */
    private final int[] sends = new int[Protocol.RELIABLE_WINDOW];
    /** {@code true} when the message in flight is acknowledged, by window index. */
    private final boolean[] acked = new boolean[Protocol.RELIABLE_WINDOW];
    /** Sequence numbers of the last copies of each message in flight, {@link Protocol#COPIES} per window index. */
    private final int[] copies = new int[Protocol.RELIABLE_WINDOW * Protocol.COPIES];
    /** Oldest id not acknowledged. */
    private int base;
    /** Messages queued, from {@link #base}. */
    private int size;
    /** Messages sent and not acknowledged. */
    private int inFlight;

    /**
     * Creates an empty queue.
     */
    ReliableSender()
    {
        super();
    }

    /**
     * Forgets every message, at the start of a connection: the next id is {@code 0}.
     */
    void reset()
    {
        for (int i = 0; i < size; i++)
        {
            data[(base + i) & QUEUE_MASK] = null;
        }
        for (int i = 0; i < Protocol.RELIABLE_WINDOW; i++)
        {
            clearSlot(i);
        }
        base = 0;
        size = 0;
        inFlight = 0;
    }

    /**
     * Queues a message, cut into fragments when its whole entry does not fit a packet.
     *
     * @param message The bytes of the message, kept until acknowledged and never changed.
     * @param payload The datagram size of the connection.
     * @return {@code true} if queued, {@code false} if it would exceed the queue: nothing is queued.
     */
    boolean add(byte[] message, int payload)
    {
        final int length = message.length;
        final int fragmentSize = Entries.reliableFragmentSize(payload);
        final int count = Entries.fragments(length, Entries.reliableBytes(1, length), payload, fragmentSize);
        final boolean added = size + count <= Protocol.RELIABLE_QUEUE;
        if (added)
        {
            for (int i = 0; i < count; i++)
            {
                final int index = (base + size) & QUEUE_MASK;
                data[index] = message;
                offsets[index] = i * fragmentSize;
                lengths[index] = Entries.fragmentLength(length, fragmentSize, i, count);
                indexes[index] = i;
                counts[index] = count;
                size++;
            }
        }
        return added;
    }

    /**
     * Returns the messages that may be sent: the queued ones within the window.
     *
     * @return The number of messages from the oldest one not acknowledged, at most {@value Protocol#RELIABLE_WINDOW}.
     */
    int getSendable()
    {
        return Math.min(size, Protocol.RELIABLE_WINDOW);
    }

    /**
     * Returns the id of a message that may be sent.
     *
     * @param position Its position from the oldest message not acknowledged, below {@link #getSendable()}.
     * @return Its id.
     */
    int idAt(int position)
    {
        return (base + position) & Sequences.MASK;
    }

    /**
     * Tells whether a message that may be sent is due: not acknowledged, and never sent or last sent at least 0.1 s
     * ago.
     *
     * @param id Its id.
     * @param now The current time, in nanoseconds.
     * @return {@code true} if it is to be sent now.
     */
    boolean isDue(int id, long now)
    {
        final int slot = id & WINDOW_MASK;
        return !acked[slot] && (sends[slot] == 0 || Protocol.elapsed(now, lastSends[slot], RESEND));
    }

    /**
     * Returns the bytes of the entry of a queued message.
     *
     * @param id Its id.
     * @return The bytes of its entry in a packet.
     */
    int getEntryBytes(int id)
    {
        final int index = id & QUEUE_MASK;
        return Entries.reliableBytes(counts[index], lengths[index]);
    }

    /**
     * Writes the entry of a queued message.
     *
     * @param writer The writer of the packet, with room for {@link #getEntryBytes(int)}.
     * @param id Its id.
     */
    void write(NetWriter writer, int id)
    {
        final int index = id & QUEUE_MASK;
        Entries.beginReliable(writer, id, indexes[index], counts[index], lengths[index]);
        writer.writeBytes(data[index], offsets[index], lengths[index]);
    }

    /**
     * Records a copy of a message in flight written in a packet.
     *
     * @param id Its id.
     * @param sequence The sequence number of the packet.
     * @param now The current time, in nanoseconds.
     * @return {@code true} if it was sent before: a resent message.
     */
    boolean sent(int id, int sequence, long now)
    {
        final int slot = id & WINDOW_MASK;
        final boolean resent = sends[slot] > 0;
        if (!resent)
        {
            inFlight++;
        }
        copies[slot * Protocol.COPIES + (sends[slot] & COPY_MASK)] = sequence;
        sends[slot]++;
        lastSends[slot] = now;
        return resent;
    }

    /**
     * Records the acknowledgements of a received packet: every message in flight with a copy in an acknowledged packet
     * is acknowledged; then the acknowledged messages at the front of the queue are released.
     *
     * @param ack The newest sequence number the peer received.
     * @param ackBits Bit {@code i} set when the peer received {@code ack - 1 - i}.
     */
    void acknowledge(int ack, int ackBits)
    {
        final int sendable = getSendable();
        for (int i = 0; inFlight > 0 && i < sendable; i++)
        {
            final int slot = (base + i) & WINDOW_MASK;
            if (sends[slot] > 0 && !acked[slot] && hasAcknowledgedCopy(slot, ack, ackBits))
            {
                acked[slot] = true;
                inFlight--;
            }
        }
        while (size > 0 && acked[base & WINDOW_MASK])
        {
            data[base & QUEUE_MASK] = null;
            clearSlot(base & WINDOW_MASK);
            base = Sequences.next(base);
            size--;
        }
    }

    /**
     * Returns the messages queued and not acknowledged.
     *
     * @return The messages, in flight included.
     */
    int size()
    {
        return size;
    }

    /**
     * Returns the messages sent and not acknowledged.
     *
     * @return The messages in flight.
     */
    int getInFlight()
    {
        return inFlight;
    }

    /**
     * Checks whether a copy of a message is acknowledged.
     *
     * @param slot The window index of the message.
     * @param ack The newest sequence number the peer received.
     * @param ackBits Bit {@code i} set when the peer received {@code ack - 1 - i}.
     * @return {@code true} if one of its last copies is acknowledged.
     */
    private boolean hasAcknowledgedCopy(int slot, int ack, int ackBits)
    {
        final int kept = Math.min(sends[slot], Protocol.COPIES);
        boolean found = false;
        for (int i = 0; !found && i < kept; i++)
        {
            found = AckWindow.isAcknowledged(ack, ackBits, copies[slot * Protocol.COPIES + i]);
        }
        return found;
    }

    /**
     * Clears a window index for the message that takes it next.
     *
     * @param slot The window index.
     */
    private void clearSlot(int slot)
    {
        sends[slot] = 0;
        acked[slot] = false;
        lastSends[slot] = 0L;
    }
}
