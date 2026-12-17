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
 * Contract suite of {@link SideQuery} (REQ-MAP-021, ADR-0045, ADR-0423).
 *
 * <p>
 * Published in the {@code physics} test JAR: every provider of sided cells binds it by extending this class and
 * creating a provider holding given cells, so that all providers honor the same contract (first {@link SideListQuery},
 * then the tile map of {@code tilemap}). The cells of the suite are tiles of 1 m on a grid whose origin is
 * {@code (0, 0)}: boxes of size {@code 1 x 1} centered on {@code (column + 0.5, row + 0.5)}, columns and rows in
 * [0, 8), each with its sides, never {@link TileSides#NONE} ({@link #cell(int, int, int)}), so a tile map of 1 m per
 * tile placed at the origin, one sided tile per set of sides, represents them.
 * </p>
 *
 * <p>
 * The suite checks the found cells by the strict overlap of their box, the written boxes with their sides, the count
 * returned beyond the buffer, the boxes left unchanged after the written count, the null arguments, an order that
 * depends only on the content and the area, and that a query allocates nothing (JVM only, per-thread allocation
 * counter, 1 KiB tolerance over {@value #QUERIES} queries, measured by {@link AllocationMeasure} of the core test JAR).
 * </p>
 *
 * @since 11.0.0
 */
public abstract class SideQueryContract
{
    /** Queries of the allocation measure. */
    private static final int QUERIES = 10_000;
    /** Allocation tolerance, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** A marker value no cell of the suite has. */
    private static final double MARKER = 99.0;
    /** Half of a tile. */
    private static final double HALF = 0.5;

    /**
     * Creates a provider holding sided cells.
     *
     * @param boxes The cells: boxes of {@code 1 x 1} centered on {@code (column + 0.5, row + 0.5)}, columns and rows in
     *            [0, 8), each at most once, with at least one side; not kept.
     * @return The provider.
     */
    protected abstract SideQuery create(SidedBox... boxes);

    /**
     * Returns a sided cell of the suite.
     *
     * @param column The column, in [0, 8).
     * @param row The row, in [0, 8).
     * @param sides The sides, a mask of {@link TileSides}, not {@link TileSides#NONE}.
     * @return The cell.
     */
    protected static SidedBox cell(int column, int row, int sides)
    {
        return new SidedBox(column + HALF, row + HALF, 1.0, 1.0, sides);
    }

    /**
     * Returns a buffer of boxes holding the marker.
     *
     * @param length The length.
     * @return The buffer.
     */
    private static SidedBox[] buffer(int length)
    {
        final SidedBox[] boxes = new SidedBox[length];
        for (int i = 0; i < length; i++)
        {
            boxes[i] = new SidedBox(MARKER, MARKER, 1.0, 1.0, TileSides.NONE);
        }
        return boxes;
    }

    /**
     * Tells whether two sided boxes have the same box and sides.
     *
     * @param a The first box.
     * @param b The second box.
     * @return {@code true} if every value is equal.
     */
    private static boolean same(SidedBox a, SidedBox b)
    {
        return a.getX() == b.getX()
               && a.getY() == b.getY()
               && a.getWidth() == b.getWidth()
               && a.getHeight() == b.getHeight()
               && a.getSides() == b.getSides();
    }

    /**
     * Checks that the written boxes are exactly the expected ones, in any order, and that the rest of the buffer is
     * unchanged.
     *
     * @param results The buffer.
     * @param count The written count.
     * @param expected The expected boxes.
     */
    private static void assertCells(SidedBox[] results, int count, SidedBox... expected)
    {
        assertEquals(expected.length, count);
        for (final SidedBox box : expected)
        {
            boolean found = false;
            for (int i = 0; i < count; i++)
            {
                found |= same(results[i], box);
            }
            assertTrue(found, () -> "Cell not found: " + box);
        }
        for (int i = count; i < results.length; i++)
        {
            assertEquals(MARKER, results[i].getX());
        }
    }

    /**
     * Queries an area with a buffer of six boxes and checks the found cells.
     *
     * @param query The query.
     * @param area The area.
     * @param expected The expected cells.
     */
    private static void assertFound(SideQuery query, Box area, SidedBox... expected)
    {
        final SidedBox[] results = buffer(6);
        assertCells(results, query.query(area, results), expected);
    }

    /**
     * An empty provider finds nothing.
     */
    @Test
    void testEmpty()
    {
        final SideQuery query = create();
        final SidedBox[] results = buffer(2);

        assertCells(results, query.query(new Box(4.0, 4.0, 8.0, 8.0), results));
    }

    /**
     * The cells overlapping the area are found and written with their sides; the other ones are not.
     */
    @Test
    void testOverlapping()
    {
        final SidedBox wall = cell(0, 0, TileSides.LEFT);
        final SidedBox ceiling = cell(1, 0, TileSides.BOTTOM);
        final SidedBox floor = cell(2, 0, TileSides.TOP | TileSides.RIGHT);
        final SidedBox upper = cell(1, 1, TileSides.LEFT | TileSides.RIGHT | TileSides.BOTTOM);
        final SidedBox far = cell(5, 5, TileSides.RIGHT);
        final SideQuery query = create(wall, ceiling, floor, upper, far);

        assertFound(query, new Box(1.5, 0.5, 1.5, 0.5), wall, ceiling, floor);
        assertFound(query, new Box(1.5, 1.0, 0.5, 0.5), ceiling, upper);
        assertFound(query, new Box(5.5, 5.5, 0.1, 0.1), far);
        assertFound(query, new Box(4.0, 4.0, 8.0, 8.0), wall, ceiling, floor, upper, far);
    }

    /**
     * A cell that only touches the area by an edge or a corner is not found, on each side.
     */
    @Test
    void testTouching()
    {
        final SidedBox cell = cell(3, 3, TileSides.ALL & ~TileSides.TOP);
        final SideQuery query = create(cell);
        final SidedBox[] results = buffer(1);

        assertCells(results, query.query(new Box(3.5, 2.5, 1.0, 1.0), results));
        assertCells(results, query.query(new Box(3.5, 4.5, 1.0, 1.0), results));
        assertCells(results, query.query(new Box(2.5, 3.5, 1.0, 1.0), results));
        assertCells(results, query.query(new Box(4.5, 3.5, 1.0, 1.0), results));
        assertCells(results, query.query(new Box(2.5, 2.5, 1.0, 1.0), results));
        assertCells(results, query.query(new Box(3.5, 2.5, 1.0, 1.000001), results), cell);
    }

    /**
     * The count is returned even beyond the buffer; the buffer receives that many found cells; an empty buffer
     * receives none.
     */
    @Test
    void testCountBeyondBuffer()
    {
        final SideQuery query = create(cell(0, 0, TileSides.LEFT),
                                       cell(1, 0, TileSides.RIGHT),
                                       cell(2, 0, TileSides.TOP),
                                       cell(3, 0, TileSides.BOTTOM));
        final Box area = new Box(2.0, 0.5, 4.0, 0.5);
        final SidedBox[] small = buffer(2);
        final SidedBox[] full = buffer(4);

        assertEquals(4, query.query(area, small));
        assertEquals(4, query.query(area, full));
        assertEquals(4, query.query(area, new SidedBox[0]));
        for (int i = 0; i < small.length; i++)
        {
            assertTrue(same(full[i], small[i]), () -> "Cell differs: " + small[0]);
        }
    }

    /**
     * The order depends only on the content and the area: the same query twice gives the same cells in the same order.
     */
    @Test
    void testOrder()
    {
        final SideQuery query = create(cell(2, 1, TileSides.LEFT),
                                       cell(0, 0, TileSides.RIGHT),
                                       cell(1, 1, TileSides.LEFT),
                                       cell(2, 0, TileSides.TOP),
                                       cell(0, 1, TileSides.BOTTOM));
        final Box area = new Box(1.5, 1.0, 3.0, 2.0);
        final SidedBox[] first = buffer(5);
        final SidedBox[] second = buffer(5);

        assertEquals(5, query.query(area, first));
        assertEquals(5, query.query(area, second));
        for (int i = 0; i < first.length; i++)
        {
            assertTrue(same(first[i], second[i]), () -> "Order differs: " + first[0]);
        }
    }

    /**
     * The provider keeps neither the area nor the buffer: changing them after a query changes no later result.
     */
    @Test
    void testKeepsNothing()
    {
        final SidedBox cell = cell(1, 1, TileSides.LEFT);
        final SideQuery query = create(cell);
        final Box area = new Box(1.5, 1.5, 0.5, 0.5);
        final SidedBox[] results = buffer(1);
        assertEquals(1, query.query(area, results));

        area.set(6.5, 6.5, 0.5, 0.5);
        results[0].set(MARKER, MARKER, 1.0, 1.0, TileSides.NONE);
        final SidedBox[] other = buffer(1);

        assertCells(other, query.query(new Box(1.5, 1.5, 0.5, 0.5), other), cell);
        assertEquals(MARKER, results[0].getX());
    }

    /**
     * A {@code null} argument is refused.
     */
    @Test
    void testNull()
    {
        final SideQuery query = create(cell(0, 0, TileSides.LEFT));
        final SidedBox[] results = buffer(1);
        final Box area = new Box(0.5, 0.5, 1.0, 1.0);

        assertThrows(IllegalArgumentException.class, () -> query.query(null, results));
        assertThrows(IllegalArgumentException.class, () -> query.query(area, null));
    }

    /**
     * Queries allocate nothing in steady state, after the warm-up.
     */
    @Test
    void testAllocatesNothing()
    {
        final SideQuery query = create(cell(0, 0, TileSides.LEFT),
                                       cell(1, 0, TileSides.RIGHT),
                                       cell(2, 0, TileSides.TOP),
                                       cell(1, 1, TileSides.BOTTOM));
        final Box area = new Box(1.5, 0.75, 2.0, 1.0);
        final SidedBox[] results = buffer(4);
        final int[] found = new int[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            found[0] = 0;
            for (int i = 0; i < QUERIES; i++)
            {
                found[0] += query.query(area, results);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(4 * QUERIES, found[0]);
    }
}
