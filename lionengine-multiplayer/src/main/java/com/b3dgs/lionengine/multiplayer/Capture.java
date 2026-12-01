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
package com.b3dgs.lionengine.multiplayer;

import java.util.Arrays;

import com.b3dgs.lionengine.network.NetReader;

/**
 * The replicated state of a server world at one snapshot tick, kept by the {@link SnapshotHistory} for the deltas:
 * every object carrying {@link Replicated} by ascending network id, with its type rank, owner, trait mask and the bytes
 * its codecs wrote for each of its replicated traits (ADR-0115).
 *
 * <p>
 * The traits of an object are entries {@link #getFirstEntry(int)} to {@code getFirstEntry(index + 1) - 1}, by
 * ascending rank. The arrays grow at a larger capture (a warm-up cost) and are reused by the next capture of the same
 * slot.
 * </p>
 */
final class Capture
{
    /** The tick of no capture. */
    static final int NO_TICK = -1;

    /** Initial number of objects. */
    private static final int INITIAL_OBJECTS = 64;
    /** Initial number of trait entries. */
    private static final int INITIAL_ENTRIES = 128;
    /** Initial number of bytes. */
    private static final int INITIAL_BYTES = 2048;

    /** The tick, {@link #NO_TICK} if none. */
    private int tick = NO_TICK;
    /** The number of objects. */
    private int count;
    /** The network ids, ascending. */
    private int[] networkIds = new int[INITIAL_OBJECTS];
    /** The object type ranks. */
    private int[] typeRanks = new int[INITIAL_OBJECTS];
    /** The owners. */
    private int[] owners = new int[INITIAL_OBJECTS];
    /** The trait masks. */
    private long[] masks = new long[INITIAL_OBJECTS];
    /** The object IDs in the world at the capture. */
    private long[] objects = new long[INITIAL_OBJECTS];
    /** The first entry of each object, and the entry count after the last. */
    private int[] firstEntries = new int[INITIAL_OBJECTS + 1];
    /** The number of trait entries. */
    private int entryCount;
    /** The offset of the bytes of each entry. */
    private int[] offsets = new int[INITIAL_ENTRIES];
    /** The number of bytes of each entry. */
    private int[] lengths = new int[INITIAL_ENTRIES];
    /** The trait rank of each entry. */
    private int[] ranks = new int[INITIAL_ENTRIES];
    /** The bytes of the traits. */
    private byte[] bytes = new byte[INITIAL_BYTES];
    /** The number of bytes used. */
    private int size;

    /**
     * Creates an empty capture.
     */
    Capture()
    {
        super();
    }

    /**
     * Starts the capture of a tick, forgetting the one held.
     *
     * @param captureTick The server tick, not negative.
     */
    void start(int captureTick)
    {
        tick = captureTick;
        count = 0;
        entryCount = 0;
        size = 0;
        firstEntries[0] = 0;
    }

    /**
     * Adds an object after the last one; its traits follow with {@link #addTrait(int, NetReader, int)}.
     *
     * @param networkId The network id, above the one of the last object.
     * @param typeRank The object type rank.
     * @param owner The owner player id.
     * @param mask The trait mask.
     * @param objectId The object ID in the world.
     */
    void addObject(int networkId, int typeRank, int owner, long mask, long objectId)
    {
        if (count == networkIds.length)
        {
            final int capacity = count * 2;
            networkIds = Arrays.copyOf(networkIds, capacity);
            typeRanks = Arrays.copyOf(typeRanks, capacity);
            owners = Arrays.copyOf(owners, capacity);
            masks = Arrays.copyOf(masks, capacity);
            objects = Arrays.copyOf(objects, capacity);
            firstEntries = Arrays.copyOf(firstEntries, capacity + 1);
        }
        networkIds[count] = networkId;
        typeRanks[count] = typeRank;
        owners[count] = owner;
        masks[count] = mask;
        objects[count] = objectId;
        firstEntries[count] = entryCount;
        count++;
        firstEntries[count] = entryCount;
    }

    /**
     * Adds a trait to the last object, after its traits of lower rank.
     *
     * @param rank The trait rank.
     * @param source The reader of the bytes, positioned on the first.
     * @param length The number of bytes.
     */
    void addTrait(int rank, NetReader source, int length)
    {
        if (entryCount == offsets.length)
        {
            final int capacity = entryCount * 2;
            offsets = Arrays.copyOf(offsets, capacity);
            lengths = Arrays.copyOf(lengths, capacity);
            ranks = Arrays.copyOf(ranks, capacity);
        }
        if (size + length > bytes.length)
        {
            bytes = Arrays.copyOf(bytes, Math.max(size + length, bytes.length * 2));
        }
        offsets[entryCount] = size;
        lengths[entryCount] = length;
        ranks[entryCount] = rank;
        for (int i = 0; i < length; i++)
        {
            bytes[size + i] = source.readByte();
        }
        size += length;
        entryCount++;
        firstEntries[count] = entryCount;
    }

    /**
     * Returns the tick.
     *
     * @return The server tick, {@link #NO_TICK} if never started.
     */
    int getTick()
    {
        return tick;
    }

    /**
     * Returns the number of objects.
     *
     * @return The count.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the network id of an object.
     *
     * @param index The index, in {@code [0, getCount())}.
     * @return The network id.
     */
    int getNetworkId(int index)
    {
        return networkIds[index];
    }

    /**
     * Returns the object type rank of an object.
     *
     * @param index The index, in {@code [0, getCount())}.
     * @return The rank.
     */
    int getTypeRank(int index)
    {
        return typeRanks[index];
    }

    /**
     * Returns the owner of an object.
     *
     * @param index The index, in {@code [0, getCount())}.
     * @return The owner player id.
     */
    int getOwner(int index)
    {
        return owners[index];
    }

    /**
     * Returns the trait mask of an object.
     *
     * @param index The index, in {@code [0, getCount())}.
     * @return The mask.
     */
    long getMask(int index)
    {
        return masks[index];
    }

    /**
     * Returns the object ID of an object in the world at the capture.
     *
     * @param index The index, in {@code [0, getCount())}.
     * @return The object ID.
     */
    long getObject(int index)
    {
        return objects[index];
    }

    /**
     * Returns the first trait entry of an object; its last is the first of the next object less one.
     *
     * @param index The index, in {@code [0, getCount()]}.
     * @return The entry.
     */
    int getFirstEntry(int index)
    {
        return firstEntries[index];
    }

    /**
     * Returns the trait rank of an entry.
     *
     * @param entry The entry.
     * @return The rank.
     */
    int getRank(int entry)
    {
        return ranks[entry];
    }

    /**
     * Returns the number of bytes of an entry.
     *
     * @param entry The entry.
     * @return The length.
     */
    int getLength(int entry)
    {
        return lengths[entry];
    }

    /**
     * Appends the bytes of an entry to a message.
     *
     * @param entry The entry.
     * @param message The message.
     */
    void appendBytes(int entry, SnapshotMessage message)
    {
        message.append(bytes, offsets[entry], lengths[entry]);
    }

    /**
     * Tells whether an entry holds the same bytes as an entry of another capture.
     *
     * @param entry The entry.
     * @param other The other capture.
     * @param otherEntry The entry of the other capture.
     * @return {@code true} if the lengths and bytes are equal.
     */
    boolean isSame(int entry, Capture other, int otherEntry)
    {
        final int length = lengths[entry];
        boolean same = length == other.lengths[otherEntry];
        final int offset = offsets[entry];
        final int otherOffset = other.offsets[otherEntry];
        for (int i = 0; same && i < length; i++)
        {
            same = bytes[offset + i] == other.bytes[otherOffset + i];
        }
        return same;
    }
}
