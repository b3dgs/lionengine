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

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.MarkQuery;

/**
 * A {@link MarkQuery} over a grid of square cells, of 1 m by default, whose origin is {@code (0, 0)}, whose marks
 * change: the stand-in of the marks of a tile map for the tests of {@link HangSystem} (ADR-0426).
 *
 * <p>
 * The cell {@code (column, row)} covers {@code [column, column + 1) x [row, row + 1)}, in cells; the found cells are
 * written row by row from the bottom, each row from the left; allocates nothing per query.
 * </p>
 */
final class MarkCells implements MarkQuery
{
    /** Half of a cell. */
    private static final double HALF = 0.5;

    /** The columns. */
    private final int columns;
    /** The rows. */
    private final int rows;
    /** The side of a cell, in meters. */
    private final double size;
    /** The marks of each cell, row by row from the bottom. */
    private final int[] marks;

    /**
     * Creates the grid of cells of 1 m, without marks.
     *
     * @param columns The columns, positive.
     * @param rows The rows, positive.
     */
    MarkCells(int columns, int rows)
    {
        this(columns, rows, 1.0);
    }

    /**
     * Creates the grid without marks.
     *
     * @param columns The columns, positive.
     * @param rows The rows, positive.
     * @param size The side of a cell, in meters, positive.
     */
    MarkCells(int columns, int rows, double size)
    {
        this.size = size;
        this.columns = columns;
        this.rows = rows;
        marks = new int[columns * rows];
    }

    /**
     * Sets the marks of a run of cells of a row.
     *
     * @param column The first column.
     * @param row The row.
     * @param count The number of cells.
     * @param mask The marks.
     * @return This grid.
     */
    MarkCells set(int column, int row, int count, int mask)
    {
        for (int c = column; c < column + count; c++)
        {
            marks[row * columns + c] = mask;
        }
        return this;
    }

    @Override
    public int getMarks(double x, double y)
    {
        int found = 0;
        final boolean inside = x >= 0.0 && x < columns * size && y >= 0.0 && y < rows * size;
        if (inside)
        {
            found = marks[(int) Math.floor(y / size) * columns + (int) Math.floor(x / size)];
        }
        return found;
    }

    @Override
    public int query(Box area, int mask, Box[] results)
    {
        int count = 0;
        for (int row = 0; row < rows; row++)
        {
            for (int column = 0; column < columns; column++)
            {
                final boolean overlaps = isOver(column, area.getMinX(), area.getMaxX())
                                         && isOver(row, area.getMinY(), area.getMaxY());
                if (overlaps && (marks[row * columns + column] & mask) != 0)
                {
                    if (count < results.length)
                    {
                        results[count].set((column + HALF) * size, (row + HALF) * size, size, size);
                    }
                    count++;
                }
            }
        }
        return count;
    }

    /**
     * Tells whether a cell overlaps an area on an axis.
     *
     * @param index The column or the row of the cell.
     * @param min The start of the area, in meters.
     * @param max The end of the area, in meters.
     * @return {@code true} if they overlap.
     */
    private boolean isOver(int index, double min, double max)
    {
        return Box.overlaps(index * size, (index + 1.0) * size, min, max);
    }
}
