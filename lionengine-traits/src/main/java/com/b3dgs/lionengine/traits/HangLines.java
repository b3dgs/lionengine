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

import com.b3dgs.lionengine.physics.MarkQuery;

/**
 * The lines of the rows of marks: the ends of the run of consecutive cells of one kind around a cell, read through a
 * {@link MarkQuery} (REQ-STD-024, ADR-0426).
 *
 * <p>
 * A cell is of a kind when its marks meet the marks of the kind; the run walks the cells of the row from the given
 * cell, one width at a time, read at their centers, until a cell that is not of the kind (a cell outside the provider
 * has no mark, so the walk ends there). Allocates nothing.
 * </p>
 */
final class HangLines
{
    /** Half of a size. */
    private static final double HALF = 0.5;

    /**
     * Private constructor.
     */
    private HangLines()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Tells whether the cell holding a point is of a kind.
     *
     * @param marks The marks of the cells.
     * @param mask The marks of the kind.
     * @param x The horizontal coordinate of the point, in meters.
     * @param y The vertical coordinate of the point, in meters.
     * @return {@code true} if the marks of the cell meet the mask.
     */
    static boolean isOf(MarkQuery marks, int mask, double x, double y)
    {
        return (marks.getMarks(x, y) & mask) != 0;
    }

    /**
     * Returns the left end of the run of cells of a kind holding a cell.
     *
     * @param marks The marks of the cells.
     * @param mask The marks of the kind.
     * @param x The horizontal center of a cell of the run, in meters.
     * @param y The vertical center of the row, in meters.
     * @param width The width of a cell, in meters, positive.
     * @return The left edge of the first cell of the run, in meters.
     */
    static double left(MarkQuery marks, int mask, double x, double y, double width)
    {
        double cells = 1.0;
        while (isOf(marks, mask, x - cells * width, y))
        {
            cells += 1.0;
        }
        return x - (cells - HALF) * width;
    }

    /**
     * Returns the right end of the run of cells of a kind holding a cell.
     *
     * @param marks The marks of the cells.
     * @param mask The marks of the kind.
     * @param x The horizontal center of a cell of the run, in meters.
     * @param y The vertical center of the row, in meters.
     * @param width The width of a cell, in meters, positive.
     * @return The right edge of the last cell of the run, in meters.
     */
    static double right(MarkQuery marks, int mask, double x, double y, double width)
    {
        double cells = 1.0;
        while (isOf(marks, mask, x + cells * width, y))
        {
            cells += 1.0;
        }
        return x + (cells - HALF) * width;
    }
}
