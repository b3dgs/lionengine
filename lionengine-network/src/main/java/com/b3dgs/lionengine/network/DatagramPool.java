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

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Pool of {@link Datagram} of one capacity (REQ-NET-016, ADR-0101).
 *
 * <p>
 * A datagram is created when the pool is empty and given back once polled, so that the pool grows to the largest
 * number of datagrams waiting at once and then allocates nothing. Runtime thread; not thread-safe.
 * </p>
 */
final class DatagramPool
{
    /** Datagrams free for reuse. */
    private final Deque<Datagram> free = new ArrayDeque<>();
    /** Capacity of each datagram, in bytes. */
    private final int capacity;

    /**
     * Creates a pool.
     *
     * @param capacity The capacity of each datagram, in bytes.
     */
    DatagramPool(int capacity)
    {
        this.capacity = capacity;
    }

    /**
     * Takes a datagram and sets its content by copy.
     *
     * @param source The bytes, from the first.
     * @param length The bytes to copy, at most the capacity.
     * @param sender The sender.
     * @return The datagram.
     */
    Datagram obtain(byte[] source, int length, NetAddress sender)
    {
        Datagram datagram = free.pollFirst();
        if (datagram == null)
        {
            datagram = new Datagram(capacity);
        }
        datagram.set(source, length, sender);
        return datagram;
    }

    /**
     * Takes a datagram holding a copy of another one.
     *
     * @param original The datagram to copy.
     * @return The copy, with the same bytes and sender.
     */
    Datagram copy(Datagram original)
    {
        return obtain(original.getData(), original.getSize(), original.getSender());
    }

    /**
     * Gives a datagram back for reuse.
     *
     * @param datagram The datagram, no longer referenced by its user.
     */
    void recycle(Datagram datagram)
    {
        datagram.clear();
        free.addFirst(datagram);
    }
}
