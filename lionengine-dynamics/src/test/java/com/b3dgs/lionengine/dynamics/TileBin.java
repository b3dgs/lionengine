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
 * A bin of solid tiles of 1 m: a floor row and two wall columns, found by their cells, row by row, without
 * allocation; the benchmark's tiles.
 */
final class TileBin implements ShapeQuery
{
    /** Columns of the bin. */
    private final int columns;
    /** Rows of the bin. */
    private final int rows;
    /** Horizontal coordinate of the left edge of the bin, in meters. */
    private final double left;

    /**
     * Creates the bin, its floor top at {@code y = 0}, centered on {@code x = 0}.
     *
     * @param columns The columns, walls included.
     * @param rows The rows, floor included.
     */
    TileBin(int columns, int rows)
    {
        this.columns = columns;
        this.rows = rows;
        left = -columns / 2.0;
    }

    @Override
    public int query(Box area, Box[] results)
    {
        final int firstColumn = Math.max(0, (int) Math.floor(area.getMinX() - left));
        final int lastColumn = Math.min(columns - 1, (int) Math.ceil(area.getMaxX() - left) - 1);
        final int firstRow = Math.max(0, (int) Math.floor(area.getMinY() + 1.0));
        final int lastRow = Math.min(rows - 1, (int) Math.ceil(area.getMaxY() + 1.0) - 1);
        int count = 0;
        for (int row = firstRow; row <= lastRow; row++)
        {
            for (int column = firstColumn; column <= lastColumn; column++)
            {
                count = add(area, results, count, row, column);
            }
        }
        return count;
    }

    /**
     * Adds a cell to the results when it is solid and overlaps the area.
     *
     * @param area The area.
     * @param results The results.
     * @param count The count so far.
     * @param row The row.
     * @param column The column.
     * @return The new count.
     */
    private int add(Box area, Box[] results, int count, int row, int column)
    {
        final boolean solid = row == 0 || column == 0 || column == columns - 1;
        final double minX = left + column;
        final double minY = row - 1.0;
        int result = count;
        if (solid
            && Box.overlaps(minX, minX + 1.0, area.getMinX(), area.getMaxX())
            && Box.overlaps(minY, minY + 1.0, area.getMinY(), area.getMaxY()))
        {
            if (count < results.length)
            {
                results[count].set(minX + 0.5, minY + 0.5, 1.0, 1.0);
            }
            result++;
        }
        return result;
    }
}
