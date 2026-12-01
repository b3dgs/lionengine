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
 * Walks the objects of a snapshot applied, in complete form, by ascending network id, and loads the bytes of their
 * traits, for the interpolation of the proxies (REQ-MP-008, ADR-0123).
 *
 * <p>
 * The snapshot was checked when it was applied: the cursor reads it without checking it again. Allocates nothing once
 * its readers fit the snapshots and the traits read (they grow at a larger one, a warm-up cost).
 * </p>
 */
final class SnapshotCursor
{
    /** The network id after the last object, above every valid one. */
    static final int END = Integer.MAX_VALUE;

    /** Initial capacity of the readers, in bytes. */
    private static final int INITIAL_BYTES = 2048;

    /** The offset of each trait of the current object in the snapshot, by rank. */
    private final int[] offsets;
    /** The length of each trait of the current object, by rank. */
    private final int[] lengths;
    /** The reader of the snapshot. */
    private NetReader reader = new NetReader(INITIAL_BYTES);
    /** The reader of one trait. */
    private NetReader traitReader = new NetReader(INITIAL_BYTES);
    /** The snapshot. */
    private SnapshotMessage message;
    /** The number of objects of the snapshot. */
    private int count;
    /** The number of objects read. */
    private int read;
    /** The network id of the current object, {@link #END} past the last. */
    private int networkId = END;
    /** The trait mask of the current object, {@code 0} past the last. */
    private long mask;

    /**
     * Creates a cursor.
     *
     * @param traitCount The number of replicated traits of the schema.
     */
    SnapshotCursor(int traitCount)
    {
        offsets = new int[traitCount];
        lengths = new int[traitCount];
    }

    /**
     * Starts walking a snapshot, on its first object.
     *
     * @param snapshot The snapshot applied, in complete form, kept unchanged while walked.
     */
    void start(SnapshotMessage snapshot)
    {
        message = snapshot;
        reader = snapshot.load(reader);
        reader.readByte();
        reader.readVarInt();
        count = reader.readVarInt();
        read = 0;
        next();
    }

    /**
     * Moves to the first object whose network id is not below a network id.
     *
     * @param target The network id.
     */
    void seek(int target)
    {
        while (networkId < target)
        {
            next();
        }
    }

    /**
     * Tells whether the current object has a network id and holds a trait.
     *
     * @param target The network id.
     * @param rank The trait rank.
     * @return {@code true} if the current object is {@code target} and its mask holds {@code rank}.
     */
    boolean holds(int target, int rank)
    {
        return networkId == target && (mask & 1L << rank) != 0L;
    }

    /**
     * Loads the bytes of a trait of the current object into a reader.
     *
     * @param rank The trait rank, held by the current object.
     * @return The reader, on the first byte of the trait, its size the length of the trait.
     */
    NetReader load(int rank)
    {
        traitReader = message.load(traitReader, offsets[rank], lengths[rank]);
        return traitReader;
    }

    /**
     * Reads the header of the next object and the place of its traits, or moves past the last.
     */
    private void next()
    {
        if (read < count)
        {
            networkId = reader.readVarInt();
            reader.readVarInt();
            reader.readVarInt();
            mask = reader.readVarLong();
            for (int rank = 0; rank < offsets.length; rank++)
            {
                if ((mask & 1L << rank) != 0L)
                {
                    skipTrait(rank);
                }
            }
            read++;
        }
        else
        {
            networkId = END;
            mask = 0L;
        }
    }

    /**
     * Records the place of a trait of the current object and skips its bytes.
     *
     * @param rank The trait rank.
     */
    private void skipTrait(int rank)
    {
        final int length = reader.readVarInt();
        offsets[rank] = reader.getPosition();
        lengths[rank] = length;
        for (int i = 0; i < length; i++)
        {
            reader.readByte();
        }
    }
}
