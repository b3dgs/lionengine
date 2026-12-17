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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Contract suite of {@link SlopeQuery} (REQ-MAP-014, ADR-0045, ADR-0229, ADR-0240).
 *
 * <p>
 * Published in the {@code physics} test JAR: every slope provider binds it by extending this class and creating a
 * provider holding given slopes, so that all providers honor the same contract (first {@link SlopeListQuery}, then the
 * tile map of {@code tilemap}). The slopes of the suite are tiles of 1 m on a grid whose origin is {@code (0, 0)}:
 * boxes of size {@code 1 x 1} centered on {@code (column + 0.5, row + 0.5)}, columns and rows in [0, 8), each with
 * its two heights ({@link #slope(int, int, double, double)}), so a tile map of 1 m per tile placed at the origin, one
 * slope tile per pair of heights, represents them.
 * </p>
 *
 * <p>
 * The suite checks the found slopes by the strict overlap of their box ({@link Slope#overlaps(Box)}, touching is not
 * found, and a flat slope is found wherever the area meets its box), the written slopes with their heights and their
 * surface, the count returned beyond the buffer, the slopes left unchanged after the written count, the null
 * arguments, an order that depends only on the content and the area, and that a query allocates nothing (JVM only,
 * per-thread allocation counter, 1 KiB tolerance over {@value #QUERIES} queries, measured by
 * {@link AllocationMeasure} of the core test JAR, as {@link ShapeQueryContract} measures).
 * </p>
 *
 * @since 11.0.0
 */
public abstract class SlopeQueryContract
{
    /** Queries of the allocation measure. */
    private static final int QUERIES = 10_000;
    /** Allocation tolerance, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** A marker value no slope of the suite has. */
    private static final double MARKER = 99.0;
    /** Half of a tile. */
    private static final double HALF = 0.5;

    /**
     * Creates a provider holding slopes.
     *
     * @param slopes The slopes: boxes of {@code 1 x 1} centered on {@code (column + 0.5, row + 0.5)}, columns and rows
     *            in [0, 8), each at most once, with at most eight distinct pairs of heights; not kept.
     * @return The provider.
     */
    protected abstract SlopeQuery create(Slope... slopes);

    /**
     * Returns a slope tile of the suite.
     *
     * @param column The column, in [0, 8).
     * @param row The row, in [0, 8).
     * @param left The height of the surface at the left edge, in {@code [-1, 2]}.
     * @param right The height of the surface at the right edge, in {@code [-1, 2]}.
     * @return The slope.
     */
    protected static Slope slope(int column, int row, double left, double right)
    {
        return new Slope(column + HALF, row + HALF, 1.0, 1.0, left, right);
    }

    /**
     * Returns a buffer of slopes holding the marker.
     *
     * @param length The length.
     * @return The buffer.
     */
    private static Slope[] buffer(int length)
    {
        final Slope[] slopes = new Slope[length];
        for (int i = 0; i < length; i++)
        {
            slopes[i] = new Slope(MARKER, MARKER, 1.0, 1.0, 1.0, 1.0);
        }
        return slopes;
    }

    /**
     * Tells whether two slopes have the same box and heights.
     *
     * @param a The first slope.
     * @param b The second slope.
     * @return {@code true} if every value is equal.
     */
    private static boolean same(Slope a, Slope b)
    {
        return a.getX() == b.getX()
               && a.getY() == b.getY()
               && a.getWidth() == b.getWidth()
               && a.getHeight() == b.getHeight()
               && a.getLeft() == b.getLeft()
               && a.getRight() == b.getRight();
    }

    /**
     * Checks that the written slopes are exactly the expected ones, in any order, and that the rest of the buffer is
     * unchanged.
     *
     * @param results The buffer.
     * @param count The written count.
     * @param expected The expected slopes.
     */
    private static void assertSlopes(Slope[] results, int count, Slope... expected)
    {
        assertEquals(expected.length, count);
        for (final Slope slope : expected)
        {
            boolean found = false;
            for (int i = 0; i < count; i++)
            {
                found |= same(results[i], slope);
            }
            assertTrue(found, () -> "Slope not found: " + slope);
        }
        for (int i = count; i < results.length; i++)
        {
            assertEquals(MARKER, results[i].getX());
        }
    }

    /**
     * Queries an area with a buffer of six slopes and checks the found slopes.
     *
     * @param query The query.
     * @param area The area.
     * @param expected The expected slopes.
     */
    private static void assertFound(SlopeQuery query, Box area, Slope... expected)
    {
        final Slope[] results = buffer(6);
        assertSlopes(results, query.query(area, results), expected);
    }

    /**
     * An empty provider finds nothing.
     */
    @Test
    void testEmpty()
    {
        final SlopeQuery query = create();
        final Slope[] results = buffer(2);

        assertSlopes(results, query.query(new Box(4.0, 4.0, 8.0, 8.0), results));
    }

    /**
     * The slopes whose box overlaps the area are found and written with their heights; the other ones are not.
     */
    @Test
    void testOverlapping()
    {
        final Slope rise = slope(0, 0, 0.0, 1.0);
        final Slope fall = slope(1, 0, 1.0, 0.0);
        final Slope gentle = slope(2, 0, 0.0, 0.5);
        final Slope upper = slope(1, 1, 0.5, 1.0);
        final Slope flat = slope(5, 5, 0.25, 0.25);
        final SlopeQuery query = create(rise, fall, gentle, upper, flat);

        assertFound(query, new Box(1.5, 0.5, 1.5, 0.5), rise, fall, gentle);
        assertFound(query, new Box(1.5, 1.0, 0.5, 0.5), fall, upper);
        assertFound(query, new Box(5.5, 5.5, 0.1, 0.1), flat);
        assertFound(query, new Box(4.0, 4.0, 8.0, 8.0), rise, fall, gentle, upper, flat);
    }

    /**
     * A slope is found by its box, wherever its surface is: an area over a flat slope at the bottom of its box or
     * under a flat slope at its top finds it.
     */
    @Test
    void testFoundByBox()
    {
        final Slope bottom = slope(3, 3, 0.0, 0.0);
        final Slope top = slope(5, 3, 1.0, 1.0);
        final SlopeQuery query = create(bottom, top);

        assertFound(query, new Box(3.5, 3.9, 0.2, 0.1), bottom);
        assertFound(query, new Box(5.5, 3.1, 0.2, 0.1), top);
    }

    /**
     * A slope whose box only touches the area by an edge or a corner is not found, on each side.
     */
    @Test
    void testTouching()
    {
        final Slope slope = slope(3, 3, 0.0, 1.0);
        final SlopeQuery query = create(slope);
        final Slope[] results = buffer(1);

        assertSlopes(results, query.query(new Box(3.5, 2.5, 1.0, 1.0), results));
        assertSlopes(results, query.query(new Box(3.5, 4.5, 1.0, 1.0), results));
        assertSlopes(results, query.query(new Box(2.5, 3.5, 1.0, 1.0), results));
        assertSlopes(results, query.query(new Box(4.5, 3.5, 1.0, 1.0), results));
        assertSlopes(results, query.query(new Box(2.5, 2.5, 1.0, 1.0), results));
        assertSlopes(results, query.query(new Box(4.75, 4.75, 1.5, 1.5), results));
        assertSlopes(results, query.query(new Box(3.5, 2.5, 1.0, 1.000001), results), slope);
    }

    /**
     * The surface of a found slope: 45 degrees over one tile, 22.5 degrees over two, falling to the right.
     */
    @Test
    void testSurface()
    {
        final SlopeQuery query = create(slope(2, 1, 0.0, 1.0), slope(4, 1, 0.0, 0.5), slope(5, 1, 0.5, 1.0),
                                        slope(7, 1, 1.0, 0.0));
        final Slope[] results = buffer(1);

        assertEquals(1, query.query(new Box(2.5, 1.5, 0.1, 0.1), results));
        assertEquals(1.25, results[0].getSurfaceY(2.25));
        assertEquals(1, query.query(new Box(4.5, 1.5, 0.1, 0.1), results));
        assertEquals(1.25, results[0].getSurfaceY(4.5));
        assertEquals(1, query.query(new Box(5.5, 1.5, 0.1, 0.1), results));
        assertEquals(1.75, results[0].getSurfaceY(5.5));
        assertEquals(1, query.query(new Box(7.5, 1.5, 0.1, 0.1), results));
        assertEquals(1.75, results[0].getSurfaceY(7.25));
    }

    /**
     * Steep slopes keep their heights in {@code [-1, 2]}: a rise of 2 for 1 over two cells of one column, a top inside
     * a cell and a fall stopping inside a cell, each with its clipped floor (REQ-MAP-022).
     */
    @Test
    void testSteep()
    {
        final Slope lower = slope(3, 2, 0.0, 2.0);
        final Slope upper = slope(3, 3, -1.0, 1.0);
        final Slope fall = slope(5, 2, 1.0, -1.0);
        final SlopeQuery query = create(lower, upper, fall);

        assertFound(query, new Box(3.5, 3.0, 0.5, 1.0), lower, upper);
        final Slope[] results = buffer(1);
        assertEquals(1, query.query(new Box(3.5, 3.5, 0.1, 0.1), results));
        assertEquals(3.75, results[0].getSurfaceY(3.875));
        assertTrue(results[0].hasFloor(3.75));
        assertEquals(2.0, results[0].getGradient());
        assertEquals(1, query.query(new Box(5.5, 2.5, 0.1, 0.1), results));
        assertEquals(2.5, results[0].getSurfaceY(5.25));
        assertEquals(-2.0, results[0].getGradient());
        assertFalse(results[0].hasFloor(5.75));
    }

    /**
     * The count is returned even beyond the buffer; the buffer receives that many found slopes; an empty buffer
     * receives none.
     */
    @Test
    void testCountBeyondBuffer()
    {
        final SlopeQuery query = create(slope(0, 0, 0.0, 1.0), slope(1, 0, 1.0, 0.0), slope(2, 0, 0.0, 0.5),
                                        slope(3, 0, 0.5, 1.0));
        final Box area = new Box(2.0, 0.5, 4.0, 0.5);
        final Slope[] small = buffer(2);
        final Slope[] full = buffer(4);

        assertEquals(4, query.query(area, small));
        assertEquals(4, query.query(area, full));
        assertEquals(4, query.query(area, new Slope[0]));
        for (int i = 0; i < small.length; i++)
        {
            assertTrue(same(full[i], small[i]), () -> "Slope differs: " + small[0]);
        }
    }

    /**
     * The order depends only on the content and the area: the same query twice gives the same slopes in the same
     * order.
     */
    @Test
    void testOrder()
    {
        final SlopeQuery query = create(slope(2, 1, 0.0, 1.0), slope(0, 0, 1.0, 0.0), slope(1, 1, 0.0, 1.0),
                                        slope(2, 0, 0.5, 1.0), slope(0, 1, 0.0, 0.5));
        final Box area = new Box(1.5, 1.0, 3.0, 2.0);
        final Slope[] first = buffer(5);
        final Slope[] second = buffer(5);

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
        final Slope slope = slope(1, 1, 0.0, 1.0);
        final SlopeQuery query = create(slope);
        final Box area = new Box(1.5, 1.5, 0.5, 0.5);
        final Slope[] results = buffer(1);
        assertEquals(1, query.query(area, results));

        area.set(6.5, 6.5, 0.5, 0.5);
        results[0].set(MARKER, MARKER, 1.0, 1.0, 1.0, 1.0);
        final Slope[] other = buffer(1);

        assertSlopes(other, query.query(new Box(1.5, 1.5, 0.5, 0.5), other), slope);
        assertEquals(MARKER, results[0].getX());
    }

    /**
     * A {@code null} argument is refused.
     */
    @Test
    void testNull()
    {
        final SlopeQuery query = create(slope(0, 0, 0.0, 1.0));
        final Slope[] results = buffer(1);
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
        final SlopeQuery query = create(slope(0, 0, 0.0, 1.0), slope(1, 0, 1.0, 0.0), slope(2, 0, 0.0, 0.5),
                                        slope(1, 1, 0.5, 1.0));
        final Box area = new Box(1.5, 0.75, 2.0, 1.0);
        final Slope[] results = buffer(4);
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
