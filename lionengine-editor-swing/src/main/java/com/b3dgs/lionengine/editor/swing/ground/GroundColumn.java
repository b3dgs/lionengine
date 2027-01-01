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

import java.util.Arrays;

/**
 * A column of ground cut from a map: its surface, what hangs or stands under it, and what grows on it. Its rows count
 * from {@link #DOWN} rows under the one that holds its surface, its heights are half tiles over that row.
 * 
 * @param cells The values, the lowest first.
 * @param marks The marks of these cells.
 * @param left The height of the surface at the left.
 * @param right The height of the surface at the right.
 * @param bottom How the ground ends under it.
 * @param decorated {@code true} if something stands on it.
 * @param surface The value of the cell of the surface.
 * @param over The value of the cell over it.
 * @param cut What the cuts cost: a plant cut over the surface, a ground cut under it.
 */
record GroundColumn(int[] cells, int[] marks, int left, int right, Bottom bottom, boolean decorated, int surface,
        int over, double cut)
{
    /** The rows under the surface. */
    static final int DOWN = 14;
    /** The rows over the surface. */
    static final int UP = 12;
    /** The number of rows. */
    static final int ROWS = DOWN + UP + 1;

    /** How a ground ends. */
    enum Bottom
    {
        /** It hangs over the outside. */
        HANGING,
        /** It goes down to the bottom of the map. */
        OPEN,
        /** It goes down to a plain inside. */
        FILLED,
        /** It goes further than the column holds. */
        DEEP
    }

    /**
     * Get how the surface goes.
     * 
     * @return The half tiles it goes up from left to right, below 0 for down.
     */
    int slope()
    {
        return right - left;
    }

    /**
     * Get the number of rows of the ground.
     * 
     * @param outside The value around the grounds.
     * @return The rows from the surface down.
     */
    int depth(int outside)
    {
        int depth = 0;
        for (int i = 0; i <= DOWN; i++)
        {
            depth += cells[i] == outside ? 0 : 1;
        }
        return depth;
    }

    /**
     * Tell whether the outside is seen through the ground.
     * 
     * @param outside The value around the grounds.
     * @return {@code true} if a cell of the ground is empty, with the ground over and under it.
     */
    boolean hasHole(int outside)
    {
        boolean ground = false;
        boolean hole = false;
        for (int i = 0; i <= DOWN; i++)
        {
            hole |= ground && cells[i] == outside;
            ground |= cells[i] != outside;
        }
        return hole;
    }

    @Override
    public boolean equals(Object object)
    {
        return object instanceof final GroundColumn other
               && Arrays.equals(cells, other.cells)
               && Arrays.equals(marks, other.marks)
               && left == other.left
               && right == other.right
               && bottom == other.bottom
               && decorated == other.decorated;
    }

    @Override
    public int hashCode()
    {
        return (Arrays.hashCode(cells) * 31 + left) * 31 + right;
    }

    @Override
    public String toString()
    {
        return surface + ' ' + left + ".." + right + ' ' + bottom;
    }
}
