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

import java.util.Arrays;

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BroadPhase;

/**
 * A uniform grid of boxes ({@link BroadPhase}), each box mapped to a value, whose query returns each value once, the
 * values of the boxes overlapping an area: a value may own several boxes (an object added again at each of its moves).
 *
 * <p>
 * Values are non-negative integers, such as indices of arrays. The order of the values found depends only on the boxes
 * and the area, as the grid's; it is not sorted. Nothing is allocated once the arrays fit the busiest step (a warm-up
 * cost). Runtime thread only.
 * </p>
 */
final class MappedGrid
{
    /** The grid. */
    private final BroadPhase grid;
    /** The value of each box, by box index. */
    private int[] values = new int[0];
    /** The last query that found each value, by value. */
    private int[] seen = new int[0];
    /** The current query. */
    private int stamp;
    /** The box indices then the values found by the last query. */
    private int[] found = new int[0];

    /**
     * Creates an empty grid.
     *
     * @param cellSize The cell size, in meters, positive and finite.
     * @throws IllegalArgumentException If the cell size is not positive and finite.
     */
    MappedGrid(double cellSize)
    {
        grid = new BroadPhase(cellSize, 1);
    }

    /**
     * Removes every box.
     */
    void clear()
    {
        grid.clear();
    }

    /**
     * Adds a box mapped to a value.
     *
     * @param box The box, read only and not kept.
     * @param value The value, non-negative.
     */
    void add(Box box, int value)
    {
        final int index = grid.add(box);
        if (index >= values.length)
        {
            values = Arrays.copyOf(values, Math.max(index + 1, values.length * 2));
        }
        values[index] = value;
        if (value >= seen.length)
        {
            seen = Arrays.copyOf(seen, Math.max(value + 1, seen.length * 2));
        }
    }

    /**
     * Finds the values of the boxes overlapping an area (strictly, as {@link Box#overlaps(Box)}), each once.
     *
     * @param area The area, read only and not kept.
     * @return The number of values found, read with {@link #get(int)}.
     */
    int query(Box area)
    {
        int count = grid.query(area, found);
        if (count > found.length)
        {
            found = new int[Math.max(count, found.length * 2)];
            count = grid.query(area, found);
        }
        stamp++;
        if (stamp == 0)
        {
            Arrays.fill(seen, 0);
            stamp = 1;
        }
        int distinct = 0;
        for (int i = 0; i < count; i++)
        {
            final int value = values[found[i]];
            if (seen[value] != stamp)
            {
                seen[value] = stamp;
                found[distinct] = value;
                distinct++;
            }
        }
        return distinct;
    }

    /**
     * Returns a value found by the last query.
     *
     * @param i The rank, in [0, count of the last query).
     * @return The value.
     */
    int get(int i)
    {
        return found[i];
    }
}
