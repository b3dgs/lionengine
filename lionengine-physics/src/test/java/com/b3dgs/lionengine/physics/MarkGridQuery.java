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
package com.b3dgs.lionengine.physics;

/**
 * A {@link MarkQuery} over a grid of cells of 1 m whose origin is {@code (0, 0)}: the reference of the contract, for
 * the tests of the ground probe (ADR-0045, ADR-0423).
 *
 * <p>
 * Public in the {@code physics} test JAR. The cell {@code (column, row)} covers
 * {@code [column, column + 1) x [row, row + 1)}; the found cells are written row by row from the bottom, each row from
 * the left; allocates nothing per query.
 * </p>
 *
 * @since 11.0.0
 */
public final class MarkGridQuery implements MarkQuery
{
    /** Half of a cell. */
    private static final double HALF = 0.5;

    /** The columns. */
    private final int columns;
    /** The rows. */
    private final int rows;
    /** The marks of each cell, row by row from the bottom. */
    private final int[] marks;

    /**
     * Creates the query.
     *
     * @param columns The columns, positive.
     * @param rows The rows, positive.
     * @param marks The marks of each cell, row by row from the bottom, {@code columns * rows} values, copied.
     */
    public MarkGridQuery(int columns, int rows, int... marks)
    {
        this.columns = columns;
        this.rows = rows;
        this.marks = marks.clone();
    }

    @Override
    public int getMarks(double x, double y)
    {
        int found = 0;
        final boolean inside = x >= 0.0 && x < columns && y >= 0.0 && y < rows;
        if (inside)
        {
            found = marks[(int) Math.floor(y) * columns + (int) Math.floor(x)];
        }
        return found;
    }

    @Override
    public int query(Box area, int mask, Box[] results)
    {
        if (area == null || results == null)
        {
            throw new IllegalArgumentException("Area or results are null");
        }
        int count = 0;
        for (int row = 0; row < rows; row++)
        {
            for (int column = 0; column < columns; column++)
            {
                final boolean overlaps = Box.overlaps(column, column + 1.0, area.getMinX(), area.getMaxX())
                                         && Box.overlaps(row, row + 1.0, area.getMinY(), area.getMaxY());
                if (overlaps && (marks[row * columns + column] & mask) != 0)
                {
                    if (count < results.length)
                    {
                        results[count].set(column + HALF, row + HALF, 1.0, 1.0);
                    }
                    count++;
                }
            }
        }
        return count;
    }
}
