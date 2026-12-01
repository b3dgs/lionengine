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

import com.b3dgs.lionengine.network.NetReader;

/**
 * Checks the structure of a received snapshot before the client world changes, keeping the header of each object, then
 * reads it again to apply the traits (REQ-MP-008, ADR-0113).
 *
 * <p>
 * A snapshot is valid when its kind is complete, its count fits its bytes, its network ids ascend from {@code 1} below
 * {@link Integer#MAX_VALUE}, its type ranks and owners are in range, its masks name only traits of the schema, its
 * trait lengths fit its bytes and nothing follows the last trait. Allocates nothing once its arrays and its reader fit
 * the objects received (they grow at a larger snapshot, a warm-up cost).
 * </p>
 */
final class SnapshotDecoder
{
    /** Initial number of objects the arrays hold. */
    private static final int INITIAL_OBJECTS = 64;
    /** Fewest bytes of an object: four one-byte varints. */
    private static final int MIN_OBJECT_BYTES = 4;
    /** Number of bits of a mask. */
    private static final int MASK_BITS = 64;

    /** The reader of the snapshot, replaced by a larger one for a larger snapshot. */
    private NetReader reader = new NetReader(SnapshotMessage.CAPACITY);
    /** The number of object types of the schema. */
    private final int typeCount;
    /** The number of replicated traits of the schema. */
    private final int traitCount;
    /** The tick of the snapshot. */
    private int tick;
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
    /** The index of the first trait byte of each object, its first trait length. */
    private int[] traitStarts = new int[INITIAL_OBJECTS];
    /** The index after the last trait byte of each object. */
    private int[] traitEnds = new int[INITIAL_OBJECTS];

    /**
     * Creates a decoder for a schema.
     *
     * @param schema The schema.
     */
    SnapshotDecoder(ReplicationSchema schema)
    {
        typeCount = schema.getObjectTypeCount();
        traitCount = schema.getTraitCount();
    }

    /**
     * Checks a snapshot and keeps its header and the header of each object.
     *
     * @param message The snapshot.
     * @return {@code true} if valid.
     */
    boolean decode(SnapshotMessage message)
    {
        reader = message.load(reader);
        final boolean kind = reader.readByte() == SnapshotMessage.COMPLETE;
        tick = reader.readVarInt();
        count = reader.readVarInt();
        boolean valid = kind && count >= 0 && count <= reader.getRemaining() / MIN_OBJECT_BYTES;
        if (valid)
        {
            ensureCapacity(count);
        }
        int previous = 0;
        for (int i = 0; valid && i < count; i++)
        {
            valid = readHeader(i, previous);
            traitStarts[i] = reader.getPosition();
            valid = valid && skipTraits(masks[i]);
            traitEnds[i] = reader.getPosition();
            previous = networkIds[i];
        }
        return valid && !reader.hasFailed() && reader.getRemaining() == 0;
    }

    /**
     * Reloads the snapshot decoded last and reads its header, so that {@link #readObjectHeader()} reads the first
     * object.
     *
     * @param message The snapshot decoded last.
     * @return The reader, positioned on the first object.
     */
    NetReader rewind(SnapshotMessage message)
    {
        reader = message.load(reader);
        reader.readByte();
        reader.readVarInt();
        reader.readVarInt();
        return reader;
    }

    /**
     * Reads the header of the next object again, checked by {@link #decode(SnapshotMessage)}, so that the reader is on
     * its first trait.
     */
    void readObjectHeader()
    {
        reader.readVarInt();
        reader.readVarInt();
        reader.readVarInt();
        reader.readVarLong();
    }

    /**
     * Returns the tick of the snapshot decoded last.
     *
     * @return The server tick.
     */
    int getTick()
    {
        return tick;
    }

    /**
     * Returns the number of objects of the snapshot decoded last.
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
     * @return The mask, bit {@code r} for the trait of rank {@code r}.
     */
    long getMask(int index)
    {
        return masks[index];
    }

    /**
     * Returns the index in the snapshot bytes of the first trait byte of an object: the length of its first trait.
     *
     * @param index The index, in {@code [0, getCount())}.
     * @return The index of the byte.
     */
    int getTraitStart(int index)
    {
        return traitStarts[index];
    }

    /**
     * Returns the index in the snapshot bytes after the last trait byte of an object.
     *
     * @param index The index, in {@code [0, getCount())}.
     * @return The index of the byte after its traits.
     */
    int getTraitEnd(int index)
    {
        return traitEnds[index];
    }

    /**
     * Reads and checks the header of an object.
     *
     * @param index The index of the object.
     * @param previous The network id of the object before, {@code 0} for the first.
     * @return {@code true} if valid.
     */
    private boolean readHeader(int index, int previous)
    {
        final int networkId = reader.readVarInt();
        final int typeRank = reader.readVarInt();
        final int owner = reader.readVarInt();
        final long mask = reader.readVarLong();
        networkIds[index] = networkId;
        typeRanks[index] = typeRank;
        owners[index] = owner;
        masks[index] = mask;
        return isNetworkId(networkId, previous) && isType(typeRank) && owner >= 0 && isMask(mask);
    }

    /**
     * Tells whether a network id follows the one before it.
     *
     * @param networkId The network id.
     * @param previous The network id before it, {@code 0} for the first.
     * @return {@code true} if above {@code previous} and below {@link Integer#MAX_VALUE}.
     */
    private static boolean isNetworkId(int networkId, int previous)
    {
        return networkId > previous && networkId < Integer.MAX_VALUE;
    }

    /**
     * Tells whether a rank names an object type of the schema.
     *
     * @param typeRank The rank.
     * @return {@code true} if in range.
     */
    private boolean isType(int typeRank)
    {
        return typeRank >= 0 && typeRank < typeCount;
    }

    /**
     * Tells whether a mask names only traits of the schema.
     *
     * @param mask The mask.
     * @return {@code true} if no bit is set at or above the trait count.
     */
    private boolean isMask(long mask)
    {
        return traitCount == MASK_BITS || (mask >>> traitCount) == 0L;
    }

    /**
     * Skips the traits of an object, checking their lengths.
     *
     * @param mask The mask of the object.
     * @return {@code true} if every length fits the bytes left.
     */
    private boolean skipTraits(long mask)
    {
        boolean valid = true;
        for (int rank = 0; valid && rank < traitCount; rank++)
        {
            if ((mask & 1L << rank) != 0L)
            {
                final int length = reader.readVarInt();
                valid = length >= 0 && length <= reader.getRemaining();
                for (int i = 0; valid && i < length; i++)
                {
                    reader.readByte();
                }
            }
        }
        return valid;
    }

    /**
     * Grows the arrays to hold a number of objects.
     *
     * @param objects The number of objects.
     */
    private void ensureCapacity(int objects)
    {
        if (objects > networkIds.length)
        {
            final int capacity = Math.max(objects, networkIds.length * 2);
            networkIds = new int[capacity];
            typeRanks = new int[capacity];
            owners = new int[capacity];
            masks = new long[capacity];
            traitStarts = new int[capacity];
            traitEnds = new int[capacity];
        }
    }
}
