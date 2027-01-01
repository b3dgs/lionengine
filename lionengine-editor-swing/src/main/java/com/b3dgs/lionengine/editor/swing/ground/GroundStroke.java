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
 * A stroke of the brush, from a side of a column to another one.
 * 
 * @param fromX The side where it starts, cells from the left of the map.
 * @param fromY The height where it starts, half tiles from the bottom of the map.
 * @param toX The side where it ends.
 * @param toY The height where it ends.
 */
record GroundStroke(int fromX, int fromY, int toX, int toY)
{
    /** The slope of a line that has none of its own. */
    static final int NONE = Integer.MIN_VALUE;

    /**
     * Get the first column.
     * 
     * @return The column at the left.
     */
    int left()
    {
        return Math.min(fromX, toX);
    }

    /**
     * Get the number of columns.
     * 
     * @return The number of columns, 0 for a click.
     */
    int width()
    {
        return Math.abs(toX - fromX);
    }

    /**
     * Get the slope, the same for every column.
     * 
     * @return The half tiles a column goes up from the left to the right, {@link #NONE} if the columns do not go up
     *         by the same height.
     */
    int slope()
    {
        final int width = width();
        final int rise = toX < fromX ? fromY - toY : toY - fromY;
        final int slope;
        if (width == 0)
        {
            slope = 0;
        }
        else
        {
            slope = rise % width == 0 ? rise / width : NONE;
        }
        return slope;
    }

    /**
     * Get the heights of the sides of the columns, from the left, along the straight line.
     * 
     * @return The heights, one more than the columns.
     */
    int[] heights()
    {
        final int width = width();
        final int[] heights = new int[width + 1];
        for (int i = 0; i <= width; i++)
        {
            final int height = fromY + (int) Math.round((toY - fromY) * (double) i / Math.max(1, width));
            heights[toX < fromX ? width - i : i] = height;
        }
        return heights;
    }
}
