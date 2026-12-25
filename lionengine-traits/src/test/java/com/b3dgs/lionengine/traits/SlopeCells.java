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
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.SlopeQuery;

/**
 * A {@link SlopeQuery} over a grid of cells of 1 m whose origin is {@code (0, 0)}, whose slopes change: the stand-in of
 * the slopes of a tile map for the tests of {@link HangSystem} (ADR-0517).
 *
 * <p>
 * The cell {@code (column, row)} covers {@code [column, column + 1] x [row, row + 1]}; the found slopes are written row
 * by row from the bottom, each row from the left; allocates nothing per query.
 * </p>
 */
final class SlopeCells implements SlopeQuery
{
    /** Half of a cell. */
    private static final double HALF = 0.5;

    /** The columns. */
    private final int columns;
    /** The slopes, row by row from the bottom, {@code null} for a cell without slope. */
    private final Slope[] slopes;

    /**
     * Creates the grid without slopes.
     *
     * @param columns The columns, positive.
     * @param rows The rows, positive.
     */
    SlopeCells(int columns, int rows)
    {
        this.columns = columns;
        slopes = new Slope[columns * rows];
    }

    /**
     * Sets the slope of a cell.
     *
     * @param column The column.
     * @param row The row.
     * @param left The height at the left edge, a fraction of the cell.
     * @param right The height at the right edge, a fraction of the cell.
     * @return This grid.
     */
    SlopeCells set(int column, int row, double left, double right)
    {
        slopes[row * columns + column] = new Slope(column + HALF, row + HALF, 1.0, 1.0, left, right);
        return this;
    }

    @Override
    public int query(Box area, Slope[] results)
    {
        int count = 0;
        for (final Slope slope : slopes)
        {
            if (slope != null && slope.overlaps(area))
            {
                if (count < results.length)
                {
                    results[count].set(slope);
                }
                count++;
            }
        }
        return count;
    }
}
