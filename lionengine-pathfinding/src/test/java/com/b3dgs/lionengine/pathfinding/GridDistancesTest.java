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
package com.b3dgs.lionengine.pathfinding;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Tests of {@link GridDistances}: the distances on open and walled grids, unreachable cells, the wrap-around on each
 * axis, the order of the array, reuse, the refused arguments and no allocation (REQ-PATH-001, ADR-0141).
 */
final class GridDistancesTest
{
    /** Shortcut for the distance of a cell that cannot be reached. */
    private static final int X = GridDistances.UNREACHABLE;

    /**
     * Creates the test.
     */
    GridDistancesTest()
    {
        super();
    }

    /**
     * Computes the distances of a grid with its own size.
     *
     * @param grid The grid.
     * @param targetX The column of the target.
     * @param targetY The row of the target.
     * @param wrapX {@code true} to wrap on X.
     * @param wrapY {@code true} to wrap on Y.
     * @return The distances.
     */
    private static int[] compute(PathGrid grid, int targetX, int targetY, boolean wrapX, boolean wrapY)
    {
        final GridDistances search = new GridDistances(grid.getWidth(), grid.getHeight());
        search.setWrap(wrapX, wrapY);
        search.compute(grid, targetX, targetY);
        return distances(search);
    }

    /**
     * Returns the distances of every cell of a search.
     *
     * @param search The search.
     * @return The distances, in {@code y * width + x} order.
     */
    private static int[] distances(GridDistances search)
    {
        final int[] distances = new int[search.getWidth() * search.getHeight()];
        for (int i = 0; i < distances.length; i++)
        {
            distances[i] = search.getDistance(i % search.getWidth(), i / search.getWidth());
        }
        return distances;
    }

    /**
     * On an open grid the distance is the number of steps in rows and columns, in {@code y * width + x} order.
     */
    @Test
    void testOpen()
    {
        final int[] distances = compute(new TextGrid(".....", ".....", "....."), 2, 1, false, false);

        assertArrayEquals(new int[]
        {
            3, 2, 1, 2, 3, 2, 1, 0, 1, 2, 3, 2, 1, 2, 3
        }, distances);
    }

    /**
     * Rows are not flipped: the target in row {@code 0} is at the first values of the array.
     */
    @Test
    void testRowOrder()
    {
        final int[] distances = compute(new TextGrid("...", "...", "..."), 0, 0, false, false);

        assertEquals(0, distances[0]);
        assertEquals(1, distances[1]);
        assertEquals(1, distances[3]);
        assertEquals(4, distances[8]);
    }

    /**
     * Walls make the path go around, and walls themselves and a closed pocket are unreachable.
     */
    @Test
    void testWalls()
    {
        final int[] distances = compute(new TextGrid("..#..", ".####", "....#", "###.."), 0, 0, false, false);

        assertArrayEquals(new int[]
        {
            0, 1, X, X, X, 1, X, X, X, X, 2, 3, 4, 5, X, X, X, X, 6, 7
        }, distances);
    }

    /**
     * A move off an edge reaches the opposite edge only on an axis that wraps.
     */
    @Test
    void testWrap()
    {
        final TextGrid row = new TextGrid(".....");
        assertArrayEquals(new int[]
        {
            0, 1, 2, 3, 4
        }, compute(row, 0, 0, false, false));
        assertArrayEquals(new int[]
        {
            0, 1, 2, 2, 1
        }, compute(row, 0, 0, true, false));
        assertArrayEquals(new int[]
        {
            0, 1, 2, 3, 4
        }, compute(row, 0, 0, false, true));

        final TextGrid column = new TextGrid(".", ".", ".", ".", ".");
        assertArrayEquals(new int[]
        {
            0, 1, 2, 3, 4
        }, compute(column, 0, 0, true, false));
        assertArrayEquals(new int[]
        {
            0, 1, 2, 2, 1
        }, compute(column, 0, 0, false, true));
    }

    /**
     * A tunnel is taken only through passable cells on both sides.
     */
    @Test
    void testWrapBlocked()
    {
        assertArrayEquals(new int[]
        {
            0, 1, 2, 3, X
        }, compute(new TextGrid("....#"), 0, 0, true, false));
    }

    /**
     * A grid of one cell, and a target on a corner of a larger grid.
     */
    @Test
    void testSmall()
    {
        assertArrayEquals(new int[]
        {
            0
        }, compute(new TextGrid("."), 0, 0, true, true));
        assertArrayEquals(new int[]
        {
            2, 1, 1, 0
        }, compute(new TextGrid("..", ".."), 1, 1, false, false));
    }

    /**
     * The same search is reused for several targets and wrap settings; a cell is unreachable before the first one.
     */
    @Test
    void testReuse()
    {
        final TextGrid grid = new TextGrid("...", "...");
        final GridDistances search = new GridDistances(3, 2);
        assertEquals(GridDistances.UNREACHABLE, search.getDistance(0, 0));
        assertEquals(3, search.getWidth());
        assertEquals(2, search.getHeight());
        assertFalse(search.isWrapX() || search.isWrapY());

        search.compute(grid, 0, 0);
        assertArrayEquals(new int[]
        {
            0, 1, 2, 1, 2, 3
        }, distances(search));

        search.setWrap(true, false);
        assertTrue(search.isWrapX());
        assertFalse(search.isWrapY());
        search.compute(grid, 2, 1);
        assertArrayEquals(new int[]
        {
            2, 2, 1, 1, 1, 0
        }, distances(search));
    }

    /**
     * The arguments are refused and the distances are unchanged; a cell out of the grid has no distance.
     */
    @Test
    void testRefusals()
    {
        assertThrows(IllegalArgumentException.class, () -> new GridDistances(0, 1));
        assertThrows(IllegalArgumentException.class, () -> new GridDistances(1, -1));
        assertThrows(IllegalArgumentException.class, () -> new GridDistances(Integer.MAX_VALUE, 2));
        final GridDistances search = new GridDistances(3, 1);
        final TextGrid grid = new TextGrid(".#.");
        final TextGrid other = new TextGrid("..", "..");
        search.compute(grid, 2, 0);

        assertThrows(IllegalArgumentException.class, () -> search.compute(null, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> search.compute(other, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> search.compute(grid, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> search.compute(grid, 3, 0));
        assertThrows(IllegalArgumentException.class, () -> search.compute(grid, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> search.compute(grid, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> search.compute(grid, 0, -1));
        assertArrayEquals(new int[]
        {
            GridDistances.UNREACHABLE, GridDistances.UNREACHABLE, 0
        }, distances(search));
        assertThrows(IndexOutOfBoundsException.class, () -> search.getDistance(3, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> search.getDistance(0, -1));
    }

    /**
     * A search allocates nothing in steady state.
     */
    @Test
    void testNoAllocation()
    {
        final TextGrid grid = new TextGrid("..#....", ".##.##.", "......#", "##.#...");
        final GridDistances search = new GridDistances(7, 4);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                search.setWrap(i % 2 == 0, i % 3 == 0);
                search.compute(grid, 0, 0);
            }
        }, 1024L);

        assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
    }
}
