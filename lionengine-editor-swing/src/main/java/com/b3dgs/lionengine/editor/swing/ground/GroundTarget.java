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
import java.util.List;

/**
 * The line of ground wanted: a height for each side of its columns.
 * 
 * @param x The first column of the map.
 * @param heights The heights, half tiles from the bottom of the map: one more than the columns.
 * @param kept The columns at each end that exist already, changed only when the link needs it.
 * @param filled For each column, {@code true} for a ground filled down, {@code false} for one that hangs.
 * @param seed The seed of the choice among columns as good.
 * @param tops For each column, the value wanted over its surface, {@link #CLEAN} for a ground with nothing on it,
 *            {@link #ANY} for a kept column that may carry something.
 */
record GroundTarget(int x, int[] heights, Kept kept, boolean[] filled, long seed, int[] tops)
{
    /** Any top. */
    static final int ANY = -2;
    /** A clean top. */
    static final int CLEAN = -1;

    /**
     * Create the target of a line drawn: clean columns, and kept ones with any top.
     * 
     * @param x The first column of the map.
     * @param heights The heights.
     * @param kept The columns that exist already.
     * @param filled The columns filled down.
     * @param seed The seed.
     */
    GroundTarget(int x, int[] heights, Kept kept, boolean[] filled, long seed)
    {
        this(x, heights, kept, filled, seed, new int[filled.length]);
        for (int i = 0; i < tops.length; i++)
        {
            tops[i] = isKept(i) ? ANY : CLEAN;
        }
    }

    /**
     * Get the number of columns.
     * 
     * @return The number of columns.
     */
    int width()
    {
        return heights.length - 1;
    }

    /**
     * Tell whether a column exists already.
     * 
     * @param column The column, from the first one.
     * @return {@code true} if it does.
     */
    boolean isKept(int column)
    {
        return column < kept.left || column >= width() - kept.right;
    }

    @Override
    public boolean equals(Object object)
    {
        return object instanceof final GroundTarget other && getParts().equals(other.getParts());
    }

    @Override
    public int hashCode()
    {
        return getParts().hashCode();
    }

    @Override
    public String toString()
    {
        return "GroundTarget" + getParts();
    }

    /**
     * Get what two equal lines have in common.
     * 
     * @return The parts, compared by content.
     */
    private List<Object> getParts()
    {
        return List.of(Integer.valueOf(x),
                       Arrays.toString(heights),
                       kept,
                       Arrays.toString(filled),
                       Long.valueOf(seed),
                       Arrays.toString(tops));
    }

    /**
     * The columns that exist already at each end.
     * 
     * @param left Their number at the left.
     * @param right Their number at the right.
     */
    record Kept(int left, int right)
    {
        /** None. */
        static final Kept NONE = new Kept(0, 0);
    }
}
