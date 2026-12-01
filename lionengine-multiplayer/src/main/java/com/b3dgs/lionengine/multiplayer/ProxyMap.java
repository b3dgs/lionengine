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

import com.b3dgs.lionengine.ecs.World;

/**
 * The replicated objects of a client world by ascending network id, with their ECS IDs (REQ-MP-008, ADR-0113).
 *
 * <p>
 * Filled in order by appending; found by binary search. Allocates nothing once its arrays fit (they double when an
 * append needs more, a warm-up cost).
 * </p>
 */
final class ProxyMap
{
    /** Initial number of objects the arrays hold. */
    private static final int INITIAL_OBJECTS = 64;

    /** The network ids, ascending. */
    private int[] networkIds = new int[INITIAL_OBJECTS];
    /** The object IDs, in the order of {@link #networkIds}. */
    private long[] objects = new long[INITIAL_OBJECTS];
    /** The number of objects. */
    private int count;

    /**
     * Creates an empty map.
     */
    ProxyMap()
    {
        super();
    }

    /**
     * Removes every object.
     */
    void clear()
    {
        count = 0;
    }

    /**
     * Appends an object, its network id above those before it.
     *
     * @param networkId The network id.
     * @param objectId The object ID.
     */
    void append(int networkId, long objectId)
    {
        if (count == networkIds.length)
        {
            final int[] ids = new int[count * 2];
            final long[] ecs = new long[count * 2];
            System.arraycopy(networkIds, 0, ids, 0, count);
            System.arraycopy(objects, 0, ecs, 0, count);
            networkIds = ids;
            objects = ecs;
        }
        networkIds[count] = networkId;
        objects[count] = objectId;
        count++;
    }

    /**
     * Returns the number of objects.
     *
     * @return The count.
     */
    int size()
    {
        return count;
    }

    /**
     * Returns a network id.
     *
     * @param index The index, in {@code [0, size())}.
     * @return The network id.
     */
    int getNetworkId(int index)
    {
        return networkIds[index];
    }

    /**
     * Returns an object.
     *
     * @param index The index, in {@code [0, size())}.
     * @return The object ID.
     */
    long getObject(int index)
    {
        return objects[index];
    }

    /**
     * Finds the object of a network id.
     *
     * @param networkId The network id.
     * @return The object ID, or {@link World#NO_OBJECT} if none.
     */
    long find(int networkId)
    {
        int low = 0;
        int high = count - 1;
        long found = World.NO_OBJECT;
        while (found == World.NO_OBJECT && low <= high)
        {
            final int middle = (low + high) >>> 1;
            final int id = networkIds[middle];
            if (id < networkId)
            {
                low = middle + 1;
            }
            else if (id > networkId)
            {
                high = middle - 1;
            }
            else
            {
                found = objects[middle];
            }
        }
        return found;
    }
}
