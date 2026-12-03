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
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * Captures the replicated state of a server world: every object carrying {@link Replicated}, by ascending network id,
 * with its replicated traits encoded by their codecs, into a {@link Capture} (REQ-MP-004, ADR-0113, ADR-0115).
 *
 * <p>
 * Allocates nothing once its arrays fit the replicated objects (they double at a capture that needs more, a warm-up
 * cost). The objects are sorted by network id with a heapsort, in place. The {@link Replicated} traits are read by
 * position in the query, checked once by the reader instead of once per object (ADR-0157).
 * </p>
 */
final class SnapshotEncoder
{
    /** Initial number of objects the arrays hold. */
    private static final int INITIAL_OBJECTS = 64;

    /** The replicated traits. */
    private final WorldTraits traits;
    /** The replication traits, by position in {@link #query}. */
    private final TraitReader<Replicated> replicated;
    /** The objects carrying {@link Replicated}. */
    private final Query query;
    /** The bytes of one trait. */
    private final NetWriter traitBytes = new NetWriter(SnapshotMessage.CAPACITY);
    /** Reads the bytes of a writer to copy them. */
    private final NetReader copy = new NetReader(SnapshotMessage.CAPACITY);
    /** The network ids of the objects, sorted at each capture. */
    private int[] networkIds = new int[INITIAL_OBJECTS];
    /** The positions of the objects in {@link #query}, in the order of {@link #networkIds}. */
    private int[] positions = new int[INITIAL_OBJECTS];

    /**
     * Creates an encoder.
     *
     * @param traits The replicated traits.
     * @param replicated The reader of the replication traits, over the query of the objects carrying
     *            {@link Replicated}.
     */
    SnapshotEncoder(WorldTraits traits, TraitReader<Replicated> replicated)
    {
        this.traits = traits;
        this.replicated = replicated;
        query = replicated.getQuery();
    }

    /**
     * Captures the replicated state of a tick.
     *
     * @param into The capture receiving it, started at the tick.
     * @param tick The server tick, not negative.
     * @throws IllegalArgumentException If a codec writes more than {@value SnapshotMessage#CAPACITY} bytes for one
     *             trait.
     */
    void capture(Capture into, int tick)
    {
        final int count = collect();
        into.start(tick);
        for (int i = 0; i < count; i++)
        {
            writeObject(into, networkIds[i], positions[i]);
        }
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
            positions = new int[capacity];
        }
        for (int i = 0; i < count; i++)
        {
            networkIds[i] = replicated.get(i).getNetworkId();
            positions[i] = i;
        }
        sort(count);
        return count;
    }

    /**
     * Captures an object and its replicated traits.
     *
     * @param into The capture.
     * @param networkId The network id.
     * @param position The position of the object in the query.
     */
    private void writeObject(Capture into, int networkId, int position)
    {
        final long objectId = query.getId(position);
        final Replicated mark = replicated.get(position);
        long mask = 0L;
        for (int rank = 0; rank < traits.size(); rank++)
        {
            if (traits.has(rank, objectId))
            {
                mask |= 1L << rank;
            }
        }
        into.addObject(networkId, mark.getTypeRank(), mark.getOwnerId(), mask, objectId);
        for (int rank = 0; rank < traits.size(); rank++)
        {
            if ((mask & 1L << rank) != 0L)
            {
                traitBytes.clear();
                traits.write(rank, objectId, traitBytes);
                copy.load(traitBytes);
                into.addTrait(rank, copy, traitBytes.getSize());
            }
        }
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
        final int position = positions[first];
        positions[first] = positions[second];
        positions[second] = position;
    }
}
