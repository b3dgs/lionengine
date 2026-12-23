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

import com.b3dgs.lionengine.Clock;

/**
 * A datagram waiting in the queue of a loopback or conditioned transport: its bytes, size and sender, and for the
 * conditioned transport the times at which it may be returned (REQ-NET-002, REQ-NET-016, ADR-0101).
 *
 * <p>
 * A mutable holder taken from a {@link DatagramPool} and given back once polled, so that queuing allocates nothing in
 * steady state. Times are {@link Clock} values, compared by difference so that they may wrap. Runtime thread;
 * not thread-safe.
 * </p>
 */
final class Datagram
{
    /** Bytes, allocated once. */
    private final byte[] data;
    /** Bytes used. */
    private int size;
    /** Sender, {@code null} while pooled. */
    private NetAddress sender;
    /** Time from which the datagram may be returned, in nanoseconds. */
    private long release;
    /** Time at which a datagram held for reordering is released if no other one came, in nanoseconds. */
    private long deadline;

    /**
     * Creates a datagram.
     *
     * @param capacity The largest size, in bytes.
     */
    Datagram(int capacity)
    {
        data = new byte[capacity];
    }

    /**
     * Sets the content by copy.
     *
     * @param source The bytes, from the first.
     * @param length The bytes to copy, at most the capacity.
     * @param from The sender.
     */
    void set(byte[] source, int length, NetAddress from)
    {
        System.arraycopy(source, 0, data, 0, length);
        size = length;
        sender = from;
    }

    /**
     * Loads the content into a reader and forgets the sender.
     *
     * @param into The reader, its capacity at least the size.
     * @return The sender.
     */
    NetAddress load(NetReader into)
    {
        into.load(data, 0, size);
        final NetAddress from = sender;
        sender = null;
        return from;
    }

    /**
     * Forgets the sender, before the datagram goes back to its pool unread.
     */
    void clear()
    {
        sender = null;
        size = 0;
    }

    /**
     * Returns the bytes, shared, for a copy.
     *
     * @return The bytes, valid from {@code 0} to the size.
     */
    byte[] getData()
    {
        return data;
    }

    /**
     * Returns the size.
     *
     * @return The bytes used.
     */
    int getSize()
    {
        return size;
    }

    /**
     * Returns the sender.
     *
     * @return The sender, {@code null} while pooled.
     */
    NetAddress getSender()
    {
        return sender;
    }

    /**
     * Returns the time from which the datagram may be returned.
     *
     * @return The time, in nanoseconds.
     */
    long getRelease()
    {
        return release;
    }

    /**
     * Sets the time from which the datagram may be returned.
     *
     * @param time The time, in nanoseconds.
     */
    void setRelease(long time)
    {
        release = time;
    }

    /**
     * Returns the time at which a held datagram is released if no other one came.
     *
     * @return The time, in nanoseconds.
     */
    long getDeadline()
    {
        return deadline;
    }

    /**
     * Sets the time at which a held datagram is released if no other one came.
     *
     * @param time The time, in nanoseconds.
     */
    void setDeadline(long time)
    {
        deadline = time;
    }
}
