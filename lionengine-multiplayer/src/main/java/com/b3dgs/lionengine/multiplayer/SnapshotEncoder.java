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

import com.b3dgs.lionengine.Sorts;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * Captures the replicated state of a server world: every object carrying {@link Replicated}, by ascending network id,
 * with its replicated traits encoded by their codecs, into a {@link Capture} (REQ-MP-004, ADR-0113, ADR-0115).
 *
 * <p>
 * Allocates nothing once its arrays fit the replicated objects (they double at a capture that needs more, a warm-up
 * cost). The objects are sorted by network id, in place ({@link Sorts}). The {@link Replicated} traits are read by
 * position in the query, checked once by the reader instead of once per object (ADR-0157).
 * </p>
 */
final class SnapshotEncoder
{
    /** Initial number of objects the arrays hold. */
    private static final int INITIAL_OBJECTS = 64;
    /** The bits of a position, below the network id, in {@link #objects}. */
    private static final int POSITION_BITS = Integer.SIZE;

    /** The replicated traits. */
    private final WorldTraits traits;
    /** The replication traits, by position in {@link #query}. */
    private final TraitReader<Replicated> replicated;
    /** The objects carrying {@link Replicated}. */
    private final Query query;
    /** The bytes of one trait. */
    private final NetWriter traitBytes = new NetWriter(SnapshotMessage.CAPACITY);
    /**
     * The network id of each object, then its position in {@link #query} in the {@value #POSITION_BITS} low bits,
     * sorted at each capture.
     */
    private long[] objects = new long[INITIAL_OBJECTS];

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
            writeObject(into, (int) (objects[i] >> POSITION_BITS), (int) objects[i]);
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
        if (count > objects.length)
        {
            objects = new long[Math.max(count, objects.length * 2)];
        }
        for (int i = 0; i < count; i++)
        {
            objects[i] = (long) replicated.get(i).getNetworkId() << POSITION_BITS | i;
        }
        Sorts.sort(objects, count);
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
                into.addTrait(rank, traitBytes);
            }
        }
    }
}
