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
package com.b3dgs.lionengine.dynamics;

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.ShapeQuery;

/**
 * The solid tiles found in an area, sorted by their center: vertical, then horizontal coordinate (REQ-DYN-002,
 * REQ-DYN-003, ADR-0227, ADR-0233).
 *
 * <p>
 * The boxes are reused; the buffer doubles when a query finds more tiles than it holds, then never shrinks, so a steady
 * step allocates nothing.
 * </p>
 */
final class TileBuffer
{
    /** No box. */
    private static final Box[] NO_BOXES = new Box[0];

    /** The tiles found. */
    private Box[] tiles = NO_BOXES;
    /** The order of the tiles found, by center. */
    private int[] order = new int[0];

    /**
     * Creates an empty buffer.
     */
    TileBuffer()
    {
        super();
    }

    /**
     * Finds the tiles overlapping an area, growing the buffer when they do not fit, and sorts them by center.
     *
     * @param query The solid tiles.
     * @param area The area.
     * @return The number of tiles found.
     */
    int query(ShapeQuery query, Box area)
    {
        int count = query.query(area, tiles);
        if (count > tiles.length)
        {
            final Box[] larger = new Box[Math.max(count, tiles.length * 2)];
            for (int i = 0; i < larger.length; i++)
            {
                larger[i] = new Box();
            }
            tiles = larger;
            order = new int[larger.length];
            count = query.query(area, tiles);
        }
        for (int t = 0; t < count; t++)
        {
            int j = t;
            while (j > 0 && before(t, order[j - 1]))
            {
                order[j] = order[j - 1];
                j--;
            }
            order[j] = t;
        }
        return count;
    }

    /**
     * Returns a tile of the last query, by rank.
     *
     * @param rank The rank, in {@code [0, count)}.
     * @return The tile, owned by the buffer.
     */
    Box get(int rank)
    {
        return tiles[order[rank]];
    }

    /**
     * Tells whether a tile comes before another one: lower center, then left center.
     *
     * @param t The tile index.
     * @param other The other tile index.
     * @return {@code true} if the tile comes first.
     */
    private boolean before(int t, int other)
    {
        int comparison = Double.compare(tiles[t].getY(), tiles[other].getY());
        if (comparison == 0)
        {
            comparison = Double.compare(tiles[t].getX(), tiles[other].getX());
        }
        return comparison < 0;
    }
}
