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
 * Reliable messages received from one peer: kept by id until they can be delivered once and in order, fragments
 * assembled into their message (REQ-NET-004, ADR-0039 section 3, ADR-0106).
 *
 * <ul>
 * <li>Ids from the next one to deliver up to {@value Protocol#RELIABLE_WINDOW} after it are kept, each once; an older
 * id was delivered already and is ignored (its packet is acknowledged all the same); a newer one cannot come from a
 * peer that respects the window, and makes its packet malformed.</li>
 * <li>The fragments of a message come in order, from index {@code 0} to {@code count - 1}, with the same count; a
 * fragment out of this order, a whole message inside a fragmented one, or a message over
 * {@value Protocol#MAX_RELIABLE_SIZE} bytes is a broken protocol: the receiver fails and the connection ends with
 * {@link DisconnectReason#PROTOCOL_ERROR}.</li>
 * </ul>
 *
 * <p>
 * Each message received out of order is copied until delivered; the assembly buffer is allocated at the first
 * fragmented message. Runtime thread; not thread-safe.
 * </p>
 */
final class ReliableReceiver
{
    /** Mask of the window index. */
    private static final int WINDOW_MASK = Protocol.RELIABLE_WINDOW - 1;
    /** No bytes. */
    private static final byte[] EMPTY = new byte[0];

    /** Bytes of each kept message, {@code null} when not received, by window index. */
    private final byte[][] messages = new byte[Protocol.RELIABLE_WINDOW][];
    /** Fragment index of each kept message, by window index. */
    private final int[] indexes = new int[Protocol.RELIABLE_WINDOW];
    /** Fragments of the message of each kept one, {@code 1} for a whole message, by window index. */
    private final int[] counts = new int[Protocol.RELIABLE_WINDOW];
    /** Bytes of the message being assembled. */
    private byte[] assembly = EMPTY;
    /** Bytes of the delivered message, from {@link #poll()}. */
    private byte[] delivered = EMPTY;
    /** Length of the delivered message. */
    private int deliveredLength;
    /** Next id to deliver. */
    private int next;
    /** Bytes assembled. */
    private int assembled;
    /** Index of the next fragment of the message being assembled, {@code 0} when none. */
    private int fragment;
    /** Fragments of the message being assembled. */
    private int fragments;
    /** {@code true} once the peer broke the order of the fragments. */
    private boolean failed;

    /**
     * Creates an empty receiver.
     */
    ReliableReceiver()
    {
        super();
    }

    /**
     * Forgets every message, at the start of a connection: the next id is {@code 0}.
     */
    void reset()
    {
        for (int i = 0; i < Protocol.RELIABLE_WINDOW; i++)
        {
            messages[i] = null;
        }
        delivered = EMPTY;
        deliveredLength = 0;
        next = 0;
        assembled = 0;
        fragment = 0;
        fragments = 0;
        failed = false;
    }

    /**
     * Checks that an id can come from a peer that respects the window.
     *
     * @param id The id.
     * @return {@code true} if delivered already or within the window.
     */
    boolean isValid(int id)
    {
        final int distance = (id - next) & Sequences.MASK;
        return distance < Protocol.RELIABLE_WINDOW || distance >= Sequences.HALF;
    }

    /**
     * Keeps a received message by copy, if it is within the window and not kept yet.
     *
     * @param id Its id, {@linkplain #isValid(int) valid}.
     * @param index Its fragment index, {@code 0} for a whole message.
     * @param count The fragments of its message, {@code 1} for a whole message.
     * @param packet The bytes of the packet.
     * @param offset The index of its first byte in the packet.
     * @param length Its length.
     */
    void store(int id, int index, int count, byte[] packet, int offset, int length)
    {
        final int slot = id & WINDOW_MASK;
        if (((id - next) & Sequences.MASK) < Protocol.RELIABLE_WINDOW && messages[slot] == null)
        {
            final byte[] message = new byte[length];
            System.arraycopy(packet, offset, message, 0, length);
            messages[slot] = message;
            indexes[slot] = index;
            counts[slot] = count;
        }
    }

    /**
     * Takes the next message in order, if received: a whole message, or the last fragment of a message whose fragments
     * are assembled.
     *
     * @return {@code true} if a message is delivered, read with {@link #getMessage()} and {@link #getLength()};
     *         {@code false} if the next one is not received yet or the receiver failed.
     */
    boolean poll()
    {
        boolean ready = false;
        while (!ready && !failed && messages[next & WINDOW_MASK] != null)
        {
            final int slot = next & WINDOW_MASK;
            final byte[] message = messages[slot];
            messages[slot] = null;
            next = Sequences.next(next);
            if (counts[slot] == 1)
            {
                ready = takeWhole(message);
            }
            else
            {
                ready = takeFragment(message, indexes[slot], counts[slot]);
            }
        }
        return ready;
    }

    /**
     * Returns the bytes of the message delivered by {@link #poll()}.
     *
     * @return The bytes, valid from {@code 0} to {@link #getLength()} until the next poll.
     */
    byte[] getMessage()
    {
        return delivered;
    }

    /**
     * Returns the length of the message delivered by {@link #poll()}.
     *
     * @return The length, in bytes.
     */
    int getLength()
    {
        return deliveredLength;
    }

    /**
     * Tells whether the peer broke the order of the fragments.
     *
     * @return {@code true} if failed: nothing is delivered any more.
     */
    boolean hasFailed()
    {
        return failed;
    }

    /**
     * Takes a whole message.
     *
     * @param message Its bytes.
     * @return {@code true} if delivered, {@code false} if failed inside a fragmented message.
     */
    private boolean takeWhole(byte[] message)
    {
        failed = fragment != 0;
        if (!failed)
        {
            delivered = message;
            deliveredLength = message.length;
        }
        return !failed;
    }

    /**
     * Takes a fragment.
     *
     * @param message Its bytes.
     * @param index Its index.
     * @param count The fragments of its message.
     * @return {@code true} if it completes its message, delivered.
     */
    private boolean takeFragment(byte[] message, int index, int count)
    {
        if (index == 0 && fragment == 0)
        {
            fragments = count;
            assembled = 0;
        }
        failed = index != fragment || count != fragments || assembled + message.length > Protocol.MAX_RELIABLE_SIZE;
        boolean complete = false;
        if (!failed)
        {
            if (assembly.length < Protocol.MAX_RELIABLE_SIZE)
            {
                assembly = new byte[Protocol.MAX_RELIABLE_SIZE];
            }
            System.arraycopy(message, 0, assembly, assembled, message.length);
            assembled += message.length;
            fragment = index + 1;
            complete = fragment == count;
        }
        if (complete)
        {
            fragment = 0;
            delivered = assembly;
            deliveredLength = assembled;
        }
        return complete;
    }
}
