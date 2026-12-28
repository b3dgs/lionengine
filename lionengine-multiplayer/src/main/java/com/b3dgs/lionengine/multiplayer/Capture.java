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
import com.b3dgs.lionengine.network.NetWriter;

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
    /** No entry. */
    static final int NO_ENTRY = -1;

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
     * Adds an object after the last one; its traits follow with {@link #addTrait(int, NetWriter)}.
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
            networkIds = Growth.grow(networkIds, count + 1);
            typeRanks = Growth.grow(typeRanks, count + 1);
            owners = Growth.grow(owners, count + 1);
            masks = Growth.grow(masks, count + 1);
            objects = Growth.grow(objects, count + 1);
            firstEntries = Arrays.copyOf(firstEntries, networkIds.length + 1);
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
     * @param source The writer of its bytes.
     */
    void addTrait(int rank, NetWriter source)
    {
        final int length = source.getSize();
        if (entryCount == offsets.length)
        {
            offsets = Growth.grow(offsets, entryCount + 1);
            lengths = Growth.grow(lengths, entryCount + 1);
            ranks = Growth.grow(ranks, entryCount + 1);
        }
        if (size + length > bytes.length)
        {
            bytes = Growth.grow(bytes, size + length);
        }
        offsets[entryCount] = size;
        lengths[entryCount] = length;
        ranks[entryCount] = rank;
        source.copyTo(bytes, size);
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
     * Loads the bytes of an entry into a reader, or into a new reader when they exceed its capacity (a warm-up cost).
     *
     * @param entry The entry.
     * @param reader The reader.
     * @return The reader loaded: {@code reader}, or a new one of at least twice its capacity.
     */
    NetReader load(int entry, NetReader reader)
    {
        final int length = lengths[entry];
        NetReader loaded = reader;
        if (length > reader.getCapacity())
        {
            loaded = new NetReader(Math.max(length, reader.getCapacity() * 2));
        }
        loaded.load(bytes, offsets[entry], length);
        return loaded;
    }

    /**
     * Finds the entry of a trait of an object.
     *
     * @param networkId The network id of the object.
     * @param rank The trait rank.
     * @return The entry, or {@link #NO_ENTRY} if this capture lacks the object or its trait.
     */
    int findEntry(int networkId, int rank)
    {
        final int index = Arrays.binarySearch(networkIds, 0, count, networkId);
        int found = NO_ENTRY;
        if (index >= 0 && (masks[index] & 1L << rank) != 0L)
        {
            found = firstEntries[index];
            while (ranks[found] != rank)
            {
                found++;
            }
        }
        return found;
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
