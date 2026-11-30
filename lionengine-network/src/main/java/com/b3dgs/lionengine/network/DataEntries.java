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
 * The entries of a received {@code DATA} packet, read and checked before anything is delivered, so that a malformed
 * packet is dropped whole (REQ-NET-003, REQ-NET-004, ADR-0106).
 *
 * <p>
 * A packet is malformed ({@link DropCause#MALFORMED}) when an entry has an unknown tag, is cut, holds a fragment index
 * not below its count, a count outside {@code [2, 255]}, a fragment length other than the fragment size of the
 * connection (or {@code 1} to that size for the last fragment), or a reliable id beyond the window of the receiver.
 * The content of each entry stays in the packet and is read from its offset. Arrays allocated once, for the most
 * entries a packet can hold. Runtime thread; not thread-safe.
 * </p>
 */
final class DataEntries
{
    /** Entries of a packet at most, the last one possibly cut. */
    private static final int MAX_ENTRIES = (UdpTransport.HIGHEST_MAX_PAYLOAD - PacketHeader.SIZE)
                                           / Entries.MIN_ENTRY_BYTES
                                           + 1;

    /**
     * Checks the index, count and length of a fragment.
     *
     * @param index Its index.
     * @param count The fragments of its message.
     * @param length Its length.
     * @param fragmentSize The fragment size of its channel.
     * @return {@code true} if valid.
     */
    private static boolean isFragment(int index, int count, int length, int fragmentSize)
    {
        return count >= 2 && index < count && Entries.isFragmentLength(index, count, length, fragmentSize);
    }

    /** Tag of each entry. */
    private final int[] tags = new int[MAX_ENTRIES];
    /** Reliable id, or stream id, of each entry. */
    private final int[] ids = new int[MAX_ENTRIES];
    /** Stream sequence of each unreliable entry. */
    private final int[] sequences = new int[MAX_ENTRIES];
    /** Fragment index of each entry, {@code 0} for a whole message. */
    private final int[] indexes = new int[MAX_ENTRIES];
    /** Fragments of the message of each entry, {@code 1} for a whole message. */
    private final int[] counts = new int[MAX_ENTRIES];
    /** Offset of the content of each entry in the packet. */
    private final int[] offsets = new int[MAX_ENTRIES];
    /** Length of the content of each entry. */
    private final int[] lengths = new int[MAX_ENTRIES];
    /** Entries read. */
    private int size;
    /** {@code true} when an entry is reliable. */
    private boolean reliable;

    /**
     * Creates an empty table.
     */
    DataEntries()
    {
        super();
    }

    /**
     * Reads and checks the entries of a packet whose header was read.
     *
     * @param reader The reader of the packet, after its header.
     * @param payload The datagram size of the connection.
     * @param receiver The reliable receiver of the connection, for the window.
     * @return {@code true} if every entry is well-formed, {@code false} if the packet is malformed.
     */
    boolean read(NetReader reader, int payload, ReliableReceiver receiver)
    {
        size = 0;
        reliable = false;
        while (!reader.hasFailed() && reader.getRemaining() > 0)
        {
            final int tag = reader.readByte() & NetWriter.BYTE_MASK;
            tags[size] = tag;
            switch (tag)
            {
                case Entries.RELIABLE, Entries.RELIABLE_FRAGMENT -> readReliable(reader, payload, receiver);
                case Entries.UNRELIABLE, Entries.UNRELIABLE_FRAGMENT -> readUnreliable(reader, payload);
                default -> reader.fail();
            }
            size++;
        }
        return !reader.hasFailed();
    }

    /**
     * Returns the entries read.
     *
     * @return The number of entries.
     */
    int size()
    {
        return size;
    }

    /**
     * Tells whether an entry is reliable.
     *
     * @return {@code true} if at least one entry is reliable.
     */
    boolean hasReliable()
    {
        return reliable;
    }

    /**
     * Tells whether an entry is reliable.
     *
     * @param entry The entry index.
     * @return {@code true} for a reliable message or fragment.
     */
    boolean isReliable(int entry)
    {
        return tags[entry] == Entries.RELIABLE || tags[entry] == Entries.RELIABLE_FRAGMENT;
    }

    /**
     * Returns the reliable id or the stream id of an entry.
     *
     * @param entry The entry index.
     * @return The id.
     */
    int getId(int entry)
    {
        return ids[entry];
    }

    /**
     * Returns the stream sequence of an unreliable entry.
     *
     * @param entry The entry index.
     * @return The sequence.
     */
    int getSequence(int entry)
    {
        return sequences[entry];
    }

    /**
     * Returns the fragment index of an entry.
     *
     * @param entry The entry index.
     * @return The index, {@code 0} for a whole message.
     */
    int getIndex(int entry)
    {
        return indexes[entry];
    }

    /**
     * Returns the fragments of the message of an entry.
     *
     * @param entry The entry index.
     * @return The count, {@code 1} for a whole message.
     */
    int getCount(int entry)
    {
        return counts[entry];
    }

    /**
     * Returns the offset of the content of an entry in the packet.
     *
     * @param entry The entry index.
     * @return The index of its first byte.
     */
    int getOffset(int entry)
    {
        return offsets[entry];
    }

    /**
     * Returns the length of the content of an entry.
     *
     * @param entry The entry index.
     * @return The length, in bytes.
     */
    int getLength(int entry)
    {
        return lengths[entry];
    }

    /**
     * Reads a reliable entry after its tag.
     *
     * @param reader The reader of the packet.
     * @param payload The datagram size of the connection.
     * @param receiver The reliable receiver of the connection.
     */
    private void readReliable(NetReader reader, int payload, ReliableReceiver receiver)
    {
        reliable = true;
        final int id = reader.readUnsignedShort();
        ids[size] = id;
        readContent(reader, tags[size] == Entries.RELIABLE_FRAGMENT, Entries.reliableFragmentSize(payload));
        if (!receiver.isValid(id))
        {
            reader.fail();
        }
    }

    /**
     * Reads an unreliable entry after its tag.
     *
     * @param reader The reader of the packet.
     * @param payload The datagram size of the connection.
     */
    private void readUnreliable(NetReader reader, int payload)
    {
        ids[size] = reader.readByte() & NetWriter.BYTE_MASK;
        sequences[size] = reader.readUnsignedShort();
        readContent(reader, tags[size] == Entries.UNRELIABLE_FRAGMENT, Entries.unreliableFragmentSize(payload));
    }

    /**
     * Reads the fragment index and count of an entry, if fragmented, then its length, and skips its content.
     *
     * @param reader The reader of the packet.
     * @param fragmented {@code true} for a fragment.
     * @param fragmentSize The fragment size of its channel.
     */
    private void readContent(NetReader reader, boolean fragmented, int fragmentSize)
    {
        int index = 0;
        int count = 1;
        if (fragmented)
        {
            index = reader.readByte() & NetWriter.BYTE_MASK;
            count = reader.readByte() & NetWriter.BYTE_MASK;
        }
        final int length = reader.readVarInt();
        if (length < 0 || fragmented && !isFragment(index, count, length, fragmentSize))
        {
            reader.fail();
        }
        indexes[size] = index;
        counts[size] = count;
        offsets[size] = reader.getPosition();
        lengths[size] = length;
        reader.skip(length);
    }
}
