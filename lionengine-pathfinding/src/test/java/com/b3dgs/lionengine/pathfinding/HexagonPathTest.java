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

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.RandomSource;

/**
 * Tests of the searches on hexagonal grids: {@link GridPathFinder} and {@link CostField} against a plain relaxation
 * over the neighbours computed from the centers of the hexagons, with random costs, walls, areas and wrap-around
 * (REQ-PATH-006, ADR-0611).
 */
final class HexagonPathTest
{
    /** Tolerance of the sums of costs. */
    private static final double DELTA = 1.0e-9;
    /** Bytes tolerated for the measure itself. */
    private static final long TOLERANCE = 1024L;
    /** Grids drawn by stagger. */
    private static final int GRIDS = 250;

    /**
     * Creates the test.
     */
    HexagonPathTest()
    {
        super();
    }

    /**
     * Tells whether two cells touch: their centers are one cell apart, whatever the opposite edges that meet.
     *
     * @param finder The search, for its size, its moves and its wrap-around.
     * @param a The first cell.
     * @param b The second cell.
     * @return {@code true} if they are neighbours.
     */
    private static boolean touch(GridPathFinder finder, int a, int b)
    {
        final int width = finder.getWidth();
        final int height = finder.getHeight();
        boolean found = false;
        for (int i = -1; i <= 1; i++)
        {
            for (int j = -1; j <= 1; j++)
            {
                if ((i == 0 || finder.isWrapX()) && (j == 0 || finder.isWrapY()))
                {
                    found = found || touch(finder.getMoves(),
                                           a % width,
                                           a / width,
                                           b % width + i * width,
                                           b / width + j * height);
                }
            }
        }
        return found;
    }

    /**
     * Tells whether two cells of an endless grid touch, by the distance of their centers.
     *
     * @param moves The moves.
     * @param ax The column of the first cell.
     * @param ay The row of the first cell.
     * @param bx The column of the second cell.
     * @param by The row of the second cell.
     * @return {@code true} if the centers are one unit apart.
     */
    private static boolean touch(GridMoves moves, int ax, int ay, int bx, int by)
    {
        final boolean rows = moves == GridMoves.HEXAGON_ODD_ROWS || moves == GridMoves.HEXAGON_EVEN_ROWS;
        final boolean odd = moves == GridMoves.HEXAGON_ODD_ROWS || moves == GridMoves.HEXAGON_ODD_COLUMNS;
        final int lineA = rows ? ay : ax;
        final int lineB = rows ? by : bx;
        final double acrossA = (rows ? ax : ay) + (Math.floorMod(lineA, 2) == 1 == odd ? 0.5 : 0.0);
        final double acrossB = (rows ? bx : by) + (Math.floorMod(lineB, 2) == 1 == odd ? 0.5 : 0.0);
        final double across = acrossA - acrossB;
        final double along = (lineA - lineB) * Math.sqrt(3.0) / 2.0;
        return Math.abs(Math.sqrt(across * across + along * along) - 1.0) < DELTA;
    }

    /**
     * Returns the goal cells of an area, passable or not.
     *
     * @param finder The search.
     * @param area The area.
     * @return The goals.
     */
    private static boolean[] goals(GridPathFinder finder, GoalArea area)
    {
        final int width = finder.getWidth();
        final boolean[] inside = new boolean[width * finder.getHeight()];
        for (int cell = 0; cell < inside.length; cell++)
        {
            inside[cell] = AreaReference.inRectangle(area, cell % width, cell / width);
        }
        if (area.reach() == GoalReach.INSIDE)
        {
            return inside;
        }
        final boolean[] beside = new boolean[inside.length];
        for (int a = 0; a < inside.length; a++)
        {
            for (int b = 0; b < inside.length && !inside[a]; b++)
            {
                beside[a] = beside[a] || inside[b] && touch(finder, a, b);
            }
        }
        return beside;
    }

    /**
     * Computes the cost from each cell to the nearest goal by relaxing until nothing changes.
     *
     * @param finder The search.
     * @param grid The grid.
     * @param area The area.
     * @return The costs, infinite for a cell that reaches none.
     */
    private static double[] reference(GridPathFinder finder, CostGrid grid, GoalArea area)
    {
        final int width = finder.getWidth();
        final boolean[] goals = goals(finder, area);
        final double[] costs = new double[goals.length];
        final Deque<Integer> changed = new ArrayDeque<>();
        Arrays.fill(costs, Double.POSITIVE_INFINITY);
        for (int cell = 0; cell < costs.length; cell++)
        {
            if (goals[cell] && grid.isPassable(cell % width, cell / width))
            {
                costs[cell] = 0.0;
                changed.add(cell);
            }
        }
        while (!changed.isEmpty())
        {
            final int cell = changed.remove();
            final double total = costs[cell] + grid.getCost(cell % width, cell / width);
            for (int from = 0; from < costs.length; from++)
            {
                if (total < costs[from] - DELTA
                    && grid.isPassable(from % width, from / width)
                    && touch(finder, from, cell))
                {
                    costs[from] = total;
                    changed.add(from);
                }
            }
        }
        return costs;
    }

    /**
     * The paths and the fields are cheapest ones on random grids, areas reached inside and beside, wrapping or not.
     *
     * @param moves The moves.
     */
    @ParameterizedTest
    @EnumSource(value = GridMoves.class, names = "HEXAGON_.*", mode = EnumSource.Mode.MATCH_ALL)
    void testRandomAgainstReference(GridMoves moves)
    {
        final RandomSource random = new RandomSource(611L);
        for (int i = 0; i < GRIDS; i++)
        {
            final int width = 2 + random.nextInt(7);
            final int height = 2 + random.nextInt(7);
            final RandomCostGrid grid = new RandomCostGrid(random, width, height);
            final GridPathFinder finder = new GridPathFinder(width, height, moves);
            final CostField field = new CostField(width, height, moves, 1);
            final boolean rows = moves.isRows();
            final boolean wrapX = random.nextInt(2) == 0 && (rows || (width & 1) == 0);
            final boolean wrapY = random.nextInt(2) == 0 && (!rows || (height & 1) == 0);
            finder.setWrap(wrapX, wrapY);
            field.setWrap(wrapX, wrapY);
            final int x = random.nextInt(width);
            final int y = random.nextInt(height);
            final GoalArea area = new GoalArea(x,
                                               y,
                                               1 + random.nextInt(width - x),
                                               1 + random.nextInt(height - y),
                                               random.nextInt(2) == 0 ? GoalReach.INSIDE : GoalReach.BESIDE);
            final double[] expected = reference(finder, grid, area);

            field.addSource(area);
            field.compute(grid);
            for (int cell = 0; cell < expected.length; cell++)
            {
                if (grid.isPassable(cell % width, cell / width))
                {
                    assertEquals(expected[cell], field.getCost(cell % width, cell / width), DELTA);
                }
            }
            final int start = grid.randomPassable(random);
            if (start >= 0)
            {
                checkPath(finder, grid, area, start, expected[start]);
            }
        }
    }

    /**
     * Checks the path of a search: its cost, its cells and each of its moves.
     *
     * @param finder The search.
     * @param grid The grid.
     * @param area The area.
     * @param start The start cell.
     * @param expected The cost of a cheapest path.
     */
    private static void checkPath(GridPathFinder finder, CostGrid grid, GoalArea area, int start, double expected)
    {
        final int width = finder.getWidth();
        final GridPath path = new GridPath(width * finder.getHeight());
        final SearchResult result = finder.search(grid,
                                                  start % width,
                                                  start / width,
                                                  area,
                                                  GridPathFinder.UNLIMITED,
                                                  path);
        assertEquals(Double.isInfinite(expected) ? SearchResult.NONE : SearchResult.FOUND, result);
        double total = 0.0;
        for (int i = 1; i < path.getLength(); i++)
        {
            final int from = path.getY(i - 1) * width + path.getX(i - 1);
            final int to = path.getY(i) * width + path.getX(i);
            assertTrue(touch(finder, from, to));
            assertTrue(grid.isPassable(path.getX(i), path.getY(i)));
            total += grid.getCost(path.getX(i), path.getY(i));
        }
        if (result == SearchResult.FOUND)
        {
            assertEquals(expected, path.getCost(), DELTA);
            assertEquals(expected, total, DELTA);
        }
    }

    /**
     * Six moves only and no corner: a path along a wall of hexagons, one move per cell.
     */
    @Test
    void testAroundWall()
    {
        final CostTextGrid grid = new CostTextGrid("....", ".##.", "....");
        final GridPathFinder finder = new GridPathFinder(4, 3, GridMoves.HEXAGON_ODD_ROWS);
        final GridPath path = new GridPath(12);

        assertTrue(finder.find(grid, 0, 1, 3, 1, path));

        assertEquals(4.0, path.getCost());
        assertEquals(5, path.getLength());
        assertTrue(GridMoves.HEXAGON_ODD_ROWS.isHexagonal());
        assertFalse(GridMoves.EIGHT.isHexagonal());
    }

    /**
     * An odd number of shifted rows or columns cannot wrap around, an even one and the other axis can.
     */
    @Test
    void testWrapRefused()
    {
        final GridPathFinder rows = new GridPathFinder(3, 3, GridMoves.HEXAGON_ODD_ROWS);
        final CostField columns = new CostField(3, 4, GridMoves.HEXAGON_EVEN_COLUMNS, 1);
        final GridPathFinder square = new GridPathFinder(3, 3, GridMoves.EIGHT);
        rows.setWrap(true, false);
        columns.setWrap(false, true);
        square.setWrap(true, true);
        assertAll(() -> assertThrows(IllegalArgumentException.class, () -> rows.setWrap(false, true)),
                  () -> assertThrows(IllegalArgumentException.class, () -> columns.setWrap(true, false)),
                  () -> assertTrue(rows.isWrapX()),
                  () -> assertFalse(rows.isWrapY()));
    }

    /**
     * A search allocates nothing.
     */
    @Test
    void testAllocatesNothing()
    {
        final RandomCostGrid grid = new RandomCostGrid(new RandomSource(3L), 24, 24);
        grid.set(0, 0, false, 1.0);
        final GridPathFinder finder = new GridPathFinder(24, 24, GridMoves.HEXAGON_ODD_COLUMNS);
        final GridPath path = new GridPath(24 * 24);
        final GoalArea area = new GoalArea(20, 20, 2, 2, GoalReach.BESIDE);
        final Runnable search = () -> finder.search(grid, 0, 0, area, GridPathFinder.UNLIMITED, path);
        for (int i = 0; i < 50; i++)
        {
            search.run();
        }

        final long allocated = AllocationMeasure.steadyState(search, TOLERANCE);

        assertTrue(allocated < TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
