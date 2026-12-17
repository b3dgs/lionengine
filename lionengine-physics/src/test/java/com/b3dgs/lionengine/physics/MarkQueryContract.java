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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Contract suite of {@link MarkQuery} (REQ-MAP-023, ADR-0045, ADR-0423).
 *
 * <p>
 * Published in the {@code physics} test JAR: every provider of marks binds it by extending this class and creating a
 * provider of given cells, so that all providers honor the same contract (first {@link MarkGridQuery}, then the marks
 * of a tile map of {@code tilemap}). The cells of the suite are tiles of 1 m on a grid whose origin is {@code (0, 0)},
 * the cell {@code (column, row)} covering {@code [column, column + 1) x [row, row + 1)}, so a tile map of 1 m per tile
 * placed at the origin represents them.
 * </p>
 *
 * <p>
 * The suite checks the marks of the cell holding a point (inside, on the edges between cells, outside the grid, not a
 * number), the cells found by the strict overlap of their box whose marks meet a mask, rows from the bottom up and each
 * from the left, the count returned beyond the buffer, the boxes left unchanged after the written count, the null
 * arguments, and that a query allocates nothing (JVM only, per-thread allocation counter, 1 KiB tolerance over
 * {@value #QUERIES} queries, measured by {@link AllocationMeasure} of the core test JAR).
 * </p>
 *
 * @since 11.0.0
 */
public abstract class MarkQueryContract
{
    /** Queries of the allocation measure. */
    private static final int QUERIES = 10_000;
    /** Allocation tolerance, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** A marker value no cell of the suite has. */
    private static final double MARKER = 99.0;
    /** The mark 31, the highest. */
    private static final int HIGHEST = 1 << 31;
    /** The marks of the cells of the suite, a grid of 4 by 3, row by row from the bottom. */
    private static final int[] CELLS =
    {
        0, 1, 2, 3, 0, 0, HIGHEST, 0, 5, 0, 0, 1
    };

    /**
     * Creates a provider of marked cells.
     *
     * @param columns The columns, positive.
     * @param rows The rows, positive.
     * @param marks The marks of each cell, row by row from the bottom, {@code columns * rows} values; not kept.
     * @return The provider.
     */
    protected abstract MarkQuery create(int columns, int rows, int... marks);

    /**
     * Returns a buffer of boxes holding the marker.
     *
     * @param length The length.
     * @return The buffer.
     */
    private static Box[] buffer(int length)
    {
        final Box[] boxes = new Box[length];
        for (int i = 0; i < length; i++)
        {
            boxes[i] = new Box(MARKER, MARKER, 1.0, 1.0);
        }
        return boxes;
    }

    /**
     * The marks of the cell holding a point: inside a cell, on its left and bottom edges (the cell holds them), on its
     * right and top edges (the next cell holds them).
     */
    @Test
    void testMarks()
    {
        final MarkQuery query = create(4, 3, CELLS);

        assertEquals(1, query.getMarks(1.5, 0.5));
        assertEquals(1, query.getMarks(1.0, 0.0));
        assertEquals(2, query.getMarks(2.0, 0.5));
        assertEquals(3, query.getMarks(3.99, 0.99));
        assertEquals(HIGHEST, query.getMarks(2.5, 1.0));
        assertEquals(5, query.getMarks(0.0, 2.0));
        assertEquals(1, query.getMarks(3.5, 2.5));
        assertEquals(0, query.getMarks(0.5, 0.5));
    }

    /**
     * A point outside the grid, or not a number, has no mark.
     */
    @Test
    void testOutside()
    {
        final MarkQuery query = create(4, 3, CELLS);

        assertEquals(0, query.getMarks(-0.01, 0.5));
        assertEquals(0, query.getMarks(4.0, 0.5));
        assertEquals(0, query.getMarks(1.5, 3.0));
        assertEquals(0, query.getMarks(1.5, -1.0));
        assertEquals(0, query.getMarks(Double.NaN, 0.5));
        assertEquals(0, query.getMarks(1.5, Double.NaN));
        assertEquals(0, query.getMarks(Double.POSITIVE_INFINITY, 0.5));
    }

    /**
     * The cells overlapping the area whose marks meet the mask are found, rows from the bottom up and each from the
     * left; the cells only touching the area are not; a mask of {@code 0} finds nothing.
     */
    @Test
    void testQuery()
    {
        final MarkQuery query = create(4, 3, CELLS);
        final Box[] results = buffer(5);

        assertEquals(4, query.query(new Box(2.0, 1.5, 4.0, 3.0), 1, results));
        assertEquals(1.5, results[0].getX());
        assertEquals(0.5, results[0].getY());
        assertEquals(3.5, results[1].getX());
        assertEquals(0.5, results[1].getY());
        assertEquals(0.5, results[2].getX());
        assertEquals(2.5, results[2].getY());
        assertEquals(1.0, results[2].getWidth());
        assertEquals(3.5, results[3].getX());
        assertEquals(2.5, results[3].getY());
        assertEquals(MARKER, results[4].getX());
        assertEquals(1, query.query(new Box(2.0, 1.5, 4.0, 3.0), HIGHEST, results));
        assertEquals(2.5, results[0].getX());
        assertEquals(1.5, results[0].getY());
        assertEquals(0, query.query(new Box(2.0, 1.5, 4.0, 3.0), 0, results));
        assertEquals(0, query.query(new Box(1.5, 1.5, 1.0, 1.0), HIGHEST, results));
        assertEquals(1, query.query(new Box(1.5, 1.5, 1.000001, 1.0), HIGHEST, results));
    }

    /**
     * The count is returned even beyond the buffer, the buffer receiving that many found cells.
     */
    @Test
    void testCountBeyondBuffer()
    {
        final MarkQuery query = create(4, 3, CELLS);
        final Box[] small = buffer(1);

        assertEquals(4, query.query(new Box(2.0, 1.5, 4.0, 3.0), 1, small));
        assertEquals(1.5, small[0].getX());
        assertEquals(4, query.query(new Box(2.0, 1.5, 4.0, 3.0), 1, new Box[0]));
    }

    /**
     * A {@code null} argument is refused.
     */
    @Test
    void testNull()
    {
        final MarkQuery query = create(4, 3, CELLS);
        final Box[] results = buffer(1);
        final Box area = new Box(0.5, 0.5, 1.0, 1.0);

        assertThrows(IllegalArgumentException.class, () -> query.query(null, 1, results));
        assertThrows(IllegalArgumentException.class, () -> query.query(area, 1, null));
    }

    /**
     * The queries allocate nothing in steady state, after the warm-up.
     */
    @Test
    void testAllocatesNothing()
    {
        final MarkQuery query = create(4, 3, CELLS);
        final Box area = new Box(2.0, 1.5, 4.0, 3.0);
        final Box[] results = buffer(4);
        final int[] found = new int[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            found[0] = 0;
            for (int i = 0; i < QUERIES; i++)
            {
                found[0] += query.query(area, 1, results) + query.getMarks(1.5, 0.5);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(5 * QUERIES, found[0]);
    }
}
