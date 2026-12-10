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
package com.b3dgs.lionengine.traits;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.physics.Box;

/**
 * The state of the movers of a {@link SolidPass} by query position: their order by ID, the resolution order, what
 * carried, pushed or lifted them, and their boxes at their previous positions. Nothing is allocated once the arrays
 * fit the busiest step.
 */
final class MoverSlots
{
    /** The boxes of the movers at their previous positions. */
    private final MoverStarts starts = new MoverStarts();
    /** The pushable entry of each mover, by query position, {@link SolidObjects#NONE} if not a pushable. */
    private int[] pushableOf = new int[0];
    /** The query positions of the movers in the order of their resolution: the pushables, then the others. */
    private int[] resolution = new int[0];
    /** The rank of each mover in ascending ID, by query position. */
    private int[] ranks = new int[0];
    /** The query positions of the movers, in ascending ID. */
    private int[] order = new int[0];
    /** The IDs of the movers, sorted with their positions. */
    private long[] keys = new long[0];
    /** The entry that carried each mover, by query position, {@link SolidObjects#NONE} if none. */
    private int[] carriers = new int[0];
    /** The last entry that pushed or carried each mover, by query position, {@link SolidObjects#NONE} if none. */
    private int[] pushers = new int[0];
    /** The vertical displacement of the carrier of each mover, by query position, in meters. */
    private double[] carriedY = new double[0];
    /** The movers lifted by an object, by query position. */
    private boolean[] lifted = new boolean[0];
    /** The movers resolved in the step, by query position. */
    private boolean[] resolved = new boolean[0];

    /**
     * Creates the state, none.
     */
    MoverSlots()
    {
        super();
    }

    /**
     * Resets the state of the movers of the step, in query order, and sorts their IDs.
     *
     * @param pushed The movers and the other objects of the push-out.
     * @param count The number of objects of the push-out query.
     */
    void reset(Query pushed, int count)
    {
        if (order.length < count)
        {
            grow(Math.max(count, order.length * 2));
        }
        for (int i = 0; i < count; i++)
        {
            order[i] = i;
            keys[i] = pushed.getId(i);
            carriers[i] = SolidObjects.NONE;
            pushers[i] = SolidObjects.NONE;
            pushableOf[i] = SolidObjects.NONE;
            carriedY[i] = 0.0;
            lifted[i] = false;
            resolved[i] = false;
        }
    }

    /**
     * Sorts the movers by ID, then gives each its rank.
     *
     * @param count The number of objects of the push-out query.
     */
    void sort(int count)
    {
        HeapSort.sort(keys, order, count);
        for (int rank = 0; rank < count; rank++)
        {
            ranks[order[rank]] = rank;
        }
    }

    /**
     * Orders the resolution of the movers: the pushables in ascending ID, then the other objects in ascending ID.
     *
     * @param count The number of objects of the push-out query.
     */
    void orderResolution(int count)
    {
        int rank = 0;
        for (int i = 0; i < count; i++)
        {
            if (pushableOf[order[i]] != SolidObjects.NONE)
            {
                resolution[rank] = order[i];
                rank++;
            }
        }
        for (int i = 0; i < count; i++)
        {
            if (pushableOf[order[i]] == SolidObjects.NONE)
            {
                resolution[rank] = order[i];
                rank++;
            }
        }
    }

    /**
     * Returns the boxes of the movers at their previous positions.
     *
     * @return The boxes.
     */
    MoverStarts getStarts()
    {
        return starts;
    }

    /**
     * Returns the query position of the mover of a rank in ascending ID.
     *
     * @param rank The rank.
     * @return The query position.
     */
    int getOrdered(int rank)
    {
        return order[rank];
    }

    /**
     * Returns the rank of a mover in ascending ID.
     *
     * @param position The query position of the mover.
     * @return The rank.
     */
    int getRank(int position)
    {
        return ranks[position];
    }

    /**
     * Returns the query position of the mover of a rank in the order of the resolution.
     *
     * @param rank The rank.
     * @return The query position.
     */
    int getResolved(int rank)
    {
        return resolution[rank];
    }

    /**
     * Returns the pushable entry of a mover.
     *
     * @param position The query position of the mover.
     * @return The entry, {@link SolidObjects#NONE} if the mover is not a pushable.
     */
    int getPushable(int position)
    {
        return pushableOf[position];
    }

    /**
     * Sets the pushable entry of a mover.
     *
     * @param position The query position of the mover.
     * @param entry The entry.
     */
    void setPushable(int position, int entry)
    {
        pushableOf[position] = entry;
    }

    /**
     * Returns the entry that carried a mover.
     *
     * @param position The query position of the mover.
     * @return The entry, {@link SolidObjects#NONE} if none.
     */
    int getCarrier(int position)
    {
        return carriers[position];
    }

    /**
     * Sets the entry that carried a mover.
     *
     * @param position The query position of the mover.
     * @param entry The entry.
     */
    void setCarrier(int position, int entry)
    {
        carriers[position] = entry;
    }

    /**
     * Returns the last entry that pushed or carried a mover.
     *
     * @param position The query position of the mover.
     * @return The entry, {@link SolidObjects#NONE} if none.
     */
    int getPusher(int position)
    {
        return pushers[position];
    }

    /**
     * Sets the last entry that pushed or carried a mover.
     *
     * @param position The query position of the mover.
     * @param entry The entry.
     */
    void setPusher(int position, int entry)
    {
        pushers[position] = entry;
    }

    /**
     * Returns the vertical displacement of the carrier of a mover.
     *
     * @param position The query position of the mover.
     * @return The displacement, in meters.
     */
    double getCarriedY(int position)
    {
        return carriedY[position];
    }

    /**
     * Sets the vertical displacement of the carrier of a mover.
     *
     * @param position The query position of the mover.
     * @param displacement The displacement, in meters.
     */
    void setCarriedY(int position, double displacement)
    {
        carriedY[position] = displacement;
    }

    /**
     * Tells whether a mover was lifted by an object.
     *
     * @param position The query position of the mover.
     * @return {@code true} if lifted.
     */
    boolean isLifted(int position)
    {
        return lifted[position];
    }

    /**
     * Marks a mover lifted by an object.
     *
     * @param position The query position of the mover.
     */
    void setLifted(int position)
    {
        lifted[position] = true;
    }

    /**
     * Tells whether a mover was resolved in the step.
     *
     * @param position The query position of the mover.
     * @return {@code true} if resolved.
     */
    boolean isResolved(int position)
    {
        return resolved[position];
    }

    /**
     * Marks a mover resolved in the step.
     *
     * @param position The query position of the mover.
     */
    void setResolved(int position)
    {
        resolved[position] = true;
    }

    /**
     * Records the box of a mover at its previous position.
     *
     * @param position The query position of the mover.
     * @param box The box, copied.
     */
    void setStart(int position, Box box)
    {
        starts.set(position, box);
    }

    /**
     * Grows the arrays of the movers.
     *
     * @param capacity The new capacity.
     */
    private void grow(int capacity)
    {
        order = new int[capacity];
        keys = new long[capacity];
        ranks = new int[capacity];
        carriers = new int[capacity];
        pushers = new int[capacity];
        pushableOf = new int[capacity];
        resolution = new int[capacity];
        carriedY = new double[capacity];
        lifted = new boolean[capacity];
        resolved = new boolean[capacity];
        starts.grow(capacity);
    }
}
