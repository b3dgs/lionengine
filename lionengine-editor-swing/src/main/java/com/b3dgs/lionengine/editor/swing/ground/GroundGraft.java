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
package com.b3dgs.lionengine.editor.swing.ground;

/**
 * Joins the top of a ground drawn again to the bottom it had: what is deep under a surface stays as it was, from the
 * row where the seams show the least.
 * 
 * @param pairs The pairs seen.
 * @param before The map before.
 * @param drawn The map with the ground drawn again.
 */
record GroundGraft(GroundPairs pairs, GroundMap before, GroundMap drawn)
{
    /** The most rows taken from the ground drawn again. */
    private static final int DEEPEST = 12;
    /** What each of these rows costs. */
    private static final double DEEP = 0.05;
    /** What an opening costs where the ground had none. */
    private static final double OPENED = 6.0;

    /**
     * Join the grounds.
     * 
     * @param heights The heights of the ground, from the left.
     * @param first Its first column.
     * @return The map.
     */
    GroundMap join(int[] heights, int first)
    {
        GroundMap best = null;
        double lowest = Double.POSITIVE_INFINITY;
        for (int rows = 1; rows <= DEEPEST; rows++)
        {
            final GroundMap joined = join(heights, first, rows);
            final double cost = measure(joined, heights, first) + DEEP * rows;
            if (cost < lowest)
            {
                lowest = cost;
                best = joined;
            }
        }
        return best;
    }

    /**
     * Join the grounds at a row.
     * 
     * @param heights The heights of the ground.
     * @param first Its first column.
     * @param rows The rows taken from the ground drawn again, from the one of the surface.
     * @return The map.
     */
    private GroundMap join(int[] heights, int first, int rows)
    {
        final GroundMap joined = before.copy();
        for (int i = 0; i < heights.length - 1; i++)
        {
            final int x = first + i;
            final int low = Math.floorDiv(Math.min(heights[i], heights[i + 1]), 2) - rows;
            for (int y = Math.max(0, low); y < joined.getHeight(); y++)
            {
                joined.set(x, y, drawn.get(x, y), drawn.getMarks(x, y));
            }
        }
        return joined;
    }

    /**
     * Get the cost of the seams of a ground.
     * 
     * @param map The map.
     * @param heights The heights of the ground.
     * @param first Its first column.
     * @return The cost.
     */
    private double measure(GroundMap map, int[] heights, int first)
    {
        double cost = 0.0;
        for (int i = 0; i < heights.length - 1; i++)
        {
            final int x = first + i;
            final int high = Math.floorDiv(Math.max(heights[i], heights[i + 1]), 2);
            for (int y = Math.max(0, high - DEEPEST - 2); y <= high; y++)
            {
                cost += pairs.getBeside(map.get(x - 1, y), map.get(x, y))
                        + pairs.getOver(map.get(x, y), map.get(x, y + 1));
                cost += isOpened(map, x, y) ? OPENED : 0.0;
                cost += i == heights.length - 2 ? pairs.getBeside(map.get(x, y), map.get(x + 1, y)) : 0.0;
            }
        }
        return cost;
    }

    /**
     * Tell whether a cell shows the outside where the ground was full, there and under it.
     * 
     * @param map The map.
     * @param x The column.
     * @param y The row.
     * @return {@code true} if it does.
     */
    private boolean isOpened(GroundMap map, int x, int y)
    {
        return pairs.isOpen(map.get(x, y)) && !pairs.isOpen(before.get(x, y)) && !pairs.isOpen(before.get(x, y - 2));
    }
}
