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

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * Captures the complete snapshot of a server world: every object carrying {@link Replicated}, by ascending network id,
 * with its replicated traits encoded by their codecs, in the layout of {@link SnapshotMessage} (REQ-MP-004, ADR-0113).
 *
 * <p>
 * Allocates nothing once its arrays fit the replicated objects (they double at a capture that needs more, a warm-up
 * cost). The objects are sorted by network id with a heapsort, in place.
 * </p>
 */
final class SnapshotEncoder
{
    /** Initial number of objects the arrays hold. */
    private static final int INITIAL_OBJECTS = 64;
    /** Largest bytes of the header of an object: three {@code int} varints and one {@code long} varint. */
    private static final int MAX_OBJECT_HEADER = 25;
    /** Largest bytes of the length of a trait. */
    private static final int MAX_LENGTH_BYTES = 5;

    /** The replicated traits. */
    private final WorldTraits traits;
    /** The replication traits. */
    private final TraitStorage<Replicated> replicated;
    /** The objects carrying {@link Replicated}. */
    private final Query query;
    /** The snapshot being encoded. */
    private final NetWriter snapshot = new NetWriter(SnapshotMessage.CAPACITY);
    /** The bytes of one trait. */
    private final NetWriter traitBytes = new NetWriter(SnapshotMessage.CAPACITY);
    /** Reads the bytes of a writer to copy them. */
    private final NetReader copy = new NetReader(SnapshotMessage.CAPACITY);
    /** The last snapshot captured. */
    private final SnapshotMessage message = new SnapshotMessage();
    /** The network ids of the objects, sorted at each capture. */
    private int[] networkIds = new int[INITIAL_OBJECTS];
    /** The object IDs, in the order of {@link #networkIds}. */
    private long[] objects = new long[INITIAL_OBJECTS];

    /**
     * Creates an encoder.
     *
     * @param traits The replicated traits.
     * @param replicated The replication traits.
     * @param query The query of the objects carrying {@link Replicated}.
     */
    SnapshotEncoder(WorldTraits traits, TraitStorage<Replicated> replicated, Query query)
    {
        this.traits = traits;
        this.replicated = replicated;
        this.query = query;
    }

    /**
     * Captures the snapshot of a tick.
     *
     * @param tick The server tick, not negative.
     * @return {@code true} if captured, {@code false} if larger than {@value SnapshotMessage#CAPACITY} bytes.
     * @throws IllegalArgumentException If a codec writes more than {@value SnapshotMessage#CAPACITY} bytes for one
     *             trait.
     */
    boolean capture(int tick)
    {
        final int count = collect();
        snapshot.clear();
        snapshot.writeByte(SnapshotMessage.COMPLETE);
        snapshot.writeVarInt(tick);
        snapshot.writeVarInt(count);
        boolean fits = true;
        for (int i = 0; fits && i < count; i++)
        {
            fits = writeObject(networkIds[i], objects[i]);
        }
        if (fits)
        {
            copy.load(snapshot);
            message.copyFrom(copy);
        }
        return fits;
    }

    /**
     * Returns the last snapshot captured.
     *
     * @return The snapshot, reused.
     */
    SnapshotMessage getMessage()
    {
        return message;
    }

    /**
     * Collects the replicated objects and sorts them by network id.
     *
     * @return The number of objects.
     */
    private int collect()
    {
        final int count = query.getCount();
        if (count > networkIds.length)
        {
            final int capacity = Math.max(count, networkIds.length * 2);
            networkIds = new int[capacity];
            objects = new long[capacity];
        }
        for (int i = 0; i < count; i++)
        {
            final long objectId = query.getId(i);
            networkIds[i] = replicated.get(objectId).getNetworkId();
            objects[i] = objectId;
        }
        sort(count);
        return count;
    }

    /**
     * Writes an object and its replicated traits.
     *
     * @param networkId The network id.
     * @param objectId The object.
     * @return {@code false} if the snapshot is full.
     */
    private boolean writeObject(int networkId, long objectId)
    {
        boolean fits = snapshot.getRemaining() >= MAX_OBJECT_HEADER;
        if (fits)
        {
            final Replicated mark = replicated.get(objectId);
            snapshot.writeVarInt(networkId);
            snapshot.writeVarInt(mark.getTypeRank());
            snapshot.writeVarInt(mark.getOwnerId());
            long mask = 0L;
            for (int rank = 0; rank < traits.size(); rank++)
            {
                if (traits.has(rank, objectId))
                {
                    mask |= 1L << rank;
                }
            }
            snapshot.writeVarLong(mask);
            for (int rank = 0; fits && rank < traits.size(); rank++)
            {
                if ((mask & 1L << rank) != 0L)
                {
                    fits = writeTrait(rank, objectId);
                }
            }
        }
        return fits;
    }

    /**
     * Writes a trait of an object: its length, then its bytes.
     *
     * @param rank The trait rank.
     * @param objectId The object, having the trait.
     * @return {@code false} if the snapshot is full.
     */
    private boolean writeTrait(int rank, long objectId)
    {
        traitBytes.clear();
        traits.write(rank, objectId, traitBytes);
        final int length = traitBytes.getSize();
        final boolean fits = snapshot.getRemaining() >= MAX_LENGTH_BYTES + length;
        if (fits)
        {
            snapshot.writeVarInt(length);
            copy.load(traitBytes);
            for (int i = 0; i < length; i++)
            {
                snapshot.writeByte(copy.readByte());
            }
        }
        return fits;
    }

    /**
     * Sorts the first objects by ascending network id (heapsort, in place).
     *
     * @param count The number of objects.
     */
    private void sort(int count)
    {
        for (int i = count / 2 - 1; i >= 0; i--)
        {
            siftDown(i, count);
        }
        for (int end = count - 1; end > 0; end--)
        {
            swap(0, end);
            siftDown(0, end);
        }
    }

    /**
     * Moves an element down the heap.
     *
     * @param start The index of the element.
     * @param end The size of the heap.
     */
    private void siftDown(int start, int end)
    {
        int root = start;
        int child = 2 * root + 1;
        while (child < end)
        {
            if (child + 1 < end && networkIds[child + 1] > networkIds[child])
            {
                child++;
            }
            if (networkIds[child] > networkIds[root])
            {
                swap(root, child);
                root = child;
                child = 2 * root + 1;
            }
            else
            {
                child = end;
            }
        }
    }

    /**
     * Swaps two objects.
     *
     * @param first The first index.
     * @param second The second index.
     */
    private void swap(int first, int second)
    {
        final int id = networkIds[first];
        networkIds[first] = networkIds[second];
        networkIds[second] = id;
        final long object = objects[first];
        objects[first] = objects[second];
        objects[second] = object;
    }
}
