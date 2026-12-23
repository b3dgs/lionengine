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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.RandomSource;

/**
 * Tests of the searches of {@link GridPathFinder} toward a {@link GoalArea}: the cheapest path to the nearest goal cell
 * against a Dijkstra reference on seeded random grids, the same path in parts with any budget, the closest reachable
 * cell against a brute-force reference, a single cell equal to {@code find}, the cells beside an area, the grid read
 * once per cell, the refused arguments and calls, and no allocation (REQ-PATH-003, ADR-0272, ADR-0274).
 */
final class GridAreaSearchTest
{
    /** Tolerance of a cost. */
    private static final double EPSILON = 1.0E-9;
    /** Square root of two. */
    private static final double SQRT2 = Math.sqrt(2.0);
    /** The budgets of a search done in parts. */
    private static final int[] BUDGETS =
    {
        1, 7, 100
    };

    /**
     * Creates the test.
     */
    GridAreaSearchTest()
    {
        super();
    }

    /**
     * Draws an area of 1 by 1 to 4 by 4 cells inside a grid, reached inside or beside.
     *
     * @param random The generator.
     * @param width The number of columns of the grid.
     * @param height The number of rows of the grid.
     * @return The area.
     */
    static GoalArea randomArea(RandomSource random, int width, int height)
    {
        final int columns = 1 + random.nextInt(Math.min(4, width));
        final int rows = 1 + random.nextInt(Math.min(4, height));
        final GoalReach reach = random.nextBoolean() ? GoalReach.INSIDE : GoalReach.BESIDE;
        return new GoalArea(random.nextInt(width - columns + 1), random.nextInt(height - rows + 1), columns, rows, reach);
    }

    /**
     * Runs a search in parts until it ends, checking each call.
     *
     * @param grid The grid.
     * @param finder The search.
     * @param start The start, as {@code y * width + x}.
     * @param area The area.
     * @param budget The budget of a call.
     * @param path The path, empty.
     * @return The result and the number of cells closed in all, as {@code {result ordinal, closed}}.
     */
    private static int[] inParts(CostGrid grid, GridPathFinder finder, int start, GoalArea area, int budget, GridPath path)
    {
        final int width = grid.getWidth();
        SearchResult result = finder.search(grid, start % width, start / width, area, budget, path);
        int closed = finder.getClosedCount();
        assertTrue(closed >= 1 && closed <= budget, () -> "Closed: " + finder.getClosedCount());
        while (result == SearchResult.IN_PROGRESS)
        {
            assertTrue(finder.isSearching());
            assertEquals(budget, finder.getClosedCount());
            assertEquals(0, path.getLength());
            result = finder.resume();
            closed += finder.getClosedCount();
            assertTrue(finder.getClosedCount() >= 1 && finder.getClosedCount() <= budget);
        }
        assertFalse(finder.isSearching());
        return new int[]
        {
            result.ordinal(), closed
        };
    }

    /**
     * Every search toward an area on seeded random grids reaches the nearest goal cell at the cost Dijkstra's algorithm
     * finds, or the closest reachable cell of a brute-force reference, or nothing; in parts of 1, 7 and 100 cells it
     * gives the same path, cell for cell, closing the same cells in all.
     */
    @Test
    void testRandomAgainstReference()
    {
        final RandomSource random = new RandomSource(0xA4EA5L);
        final int[] results = new int[SearchResult.values().length];
        for (int grids = 0; grids < 200; grids++)
        {
            final RandomCostGrid grid = new RandomCostGrid(random, 1 + random.nextInt(12), 1 + random.nextInt(12));
            final GridMoves moves = random.nextBoolean() ? GridMoves.FOUR : GridMoves.EIGHT;
            final GridPathFinder finder = new GridPathFinder(grid.getWidth(), grid.getHeight(), moves);
            finder.setWrap(random.nextBoolean(), random.nextBoolean());
            for (int pairs = 0; pairs < 5; pairs++)
            {
                final int start = grid.randomPassable(random);
                final GoalArea area = randomArea(random, grid.getWidth(), grid.getHeight());
                finder.setClosest(random.nextBoolean());
                if (start >= 0)
                {
                    results[check(grid, finder, start, area).ordinal()]++;
                }
            }
        }
        assertTrue(results[SearchResult.FOUND.ordinal()] > 400, () -> "Too few found: " + results[0]);
        assertTrue(results[SearchResult.PARTIAL.ordinal()] > 20, () -> "Too few partial: " + results[1]);
        assertTrue(results[SearchResult.NONE.ordinal()] > 20, () -> "Too few none: " + results[2]);
    }

    /**
     * Checks one search toward an area against the references, then the same search in parts.
     *
     * @param grid The grid.
     * @param finder The search.
     * @param start The start cell.
     * @param area The area.
     * @return The result.
     */
    private static SearchResult check(RandomCostGrid grid, GridPathFinder finder, int start, GoalArea area)
    {
        final int width = grid.getWidth();
        final GridPath path = new GridPath(width * grid.getHeight());
        final SearchResult result = finder.search(grid, start % width, start / width, area, GridPathFinder.UNLIMITED, path);
        final int closed = finder.getClosedCount();
        final double[] reference = DijkstraReference.costs(grid,
                                                           finder.getMoves(),
                                                           finder.isWrapX(),
                                                           finder.isWrapY(),
                                                           start);
        final boolean[] goals = AreaReference.goals(area, width, grid.getHeight(), finder.isWrapX(), finder.isWrapY());
        double nearest = Double.POSITIVE_INFINITY;
        for (int cell = 0; cell < goals.length; cell++)
        {
            if (goals[cell])
            {
                nearest = Math.min(nearest, reference[cell]);
            }
        }
        if (nearest < Double.POSITIVE_INFINITY)
        {
            assertEquals(SearchResult.FOUND, result);
            assertEquals(nearest, path.getCost(), EPSILON);
            assertTrue(goals[last(path, width)], () -> "Not a goal: " + GridPathFinderTest.cells(path));
        }
        else if (finder.isClosest())
        {
            assertEquals(SearchResult.PARTIAL, result);
            assertClosest(finder, area, reference, path);
        }
        else
        {
            assertEquals(SearchResult.NONE, result);
            assertEquals(0, path.getLength());
        }
        if (path.getLength() > 0)
        {
            assertEquals(start, path.getY(0) * width + path.getX(0));
            GridPathFinderTest.assertLegal(grid, finder, path);
        }
        for (final int budget : BUDGETS)
        {
            final GridPath parts = new GridPath(width * grid.getHeight());
            final int[] done = inParts(grid, finder, start, area, budget, parts);

            assertEquals(result.ordinal(), done[0]);
            assertEquals(closed, done[1]);
            assertEquals(GridPathFinderTest.cells(path), GridPathFinderTest.cells(parts));
            assertEquals(path.getCost(), parts.getCost(), 0.0);
        }
        return result;
    }

    /**
     * Returns the last cell of a path.
     *
     * @param path The path, not empty.
     * @param width The number of columns.
     * @return The cell, as {@code y * width + x}.
     */
    private static int last(GridPath path, int width)
    {
        return path.getY(path.getLength() - 1) * width + path.getX(path.getLength() - 1);
    }

    /**
     * Checks that a path ends at the reachable cell nearest the area by the heuristic, then the lower cost, then the
     * lower index: exactly when the lower cost is unique within the tolerance or the costs are exact (four moves),
     * among the cells of equal cost within the tolerance otherwise (the sums of diagonal costs may differ in their
     * last bit).
     *
     * @param finder The search.
     * @param area The area.
     * @param reference The cheapest cost of each cell.
     * @param path The path.
     */
    private static void assertClosest(GridPathFinder finder, GoalArea area, double[] reference, GridPath path)
    {
        final int width = finder.getWidth();
        double guess = Double.POSITIVE_INFINITY;
        double cost = Double.POSITIVE_INFINITY;
        int best = -1;
        for (int cell = 0; cell < reference.length; cell++)
        {
            if (reference[cell] < Double.POSITIVE_INFINITY)
            {
                final double h = AreaReference.heuristic(area, finder, cell % width, cell / width);
                if (h < guess || h == guess && reference[cell] < cost)
                {
                    guess = h;
                    cost = reference[cell];
                    best = cell;
                }
            }
        }
        int candidates = 0;
        for (int cell = 0; cell < reference.length; cell++)
        {
            if (reference[cell] <= cost + EPSILON
                && AreaReference.heuristic(area, finder, cell % width, cell / width) == guess)
            {
                candidates++;
            }
        }
        final int end = last(path, width);
        assertEquals(guess, AreaReference.heuristic(area, finder, end % width, end / width), 0.0);
        assertEquals(cost, path.getCost(), EPSILON);
        assertEquals(reference[end], path.getCost(), EPSILON);
        if (candidates == 1 || finder.getMoves() == GridMoves.FOUR)
        {
            assertEquals(best, end);
        }
    }

    /**
     * A single cell reached inside gives the path of {@code find}, cell for cell, in one call or in parts, on seeded
     * random grids, the closest reachable cell being off.
     */
    @Test
    void testSingleCellIsFind()
    {
        final RandomSource random = new RandomSource(0xF1DL);
        int found = 0;
        for (int grids = 0; grids < 200; grids++)
        {
            final RandomCostGrid grid = new RandomCostGrid(random, 1 + random.nextInt(12), 1 + random.nextInt(12));
            final int width = grid.getWidth();
            final GridMoves moves = random.nextBoolean() ? GridMoves.FOUR : GridMoves.EIGHT;
            final GridPathFinder finder = new GridPathFinder(width, grid.getHeight(), moves);
            finder.setWrap(random.nextBoolean(), random.nextBoolean());
            final GridPath expected = new GridPath(width * grid.getHeight());
            final GridPath path = new GridPath(width * grid.getHeight());
            for (int pairs = 0; pairs < 5; pairs++)
            {
                final int start = grid.randomPassable(random);
                final int goal = grid.randomPassable(random);
                if (start >= 0 && goal >= 0)
                {
                    final boolean result = finder.find(grid, start % width, start / width, goal % width, goal / width, expected);
                    final int closed = finder.getClosedCount();
                    final GoalArea cell = new GoalArea(goal % width, goal / width, 1, 1, GoalReach.INSIDE);
                    found += result ? 1 : 0;
                    final int expectedResult = result ? SearchResult.FOUND.ordinal() : SearchResult.NONE.ordinal();
                    for (final int budget : new int[]
                    {
                        3, GridPathFinder.UNLIMITED
                    })
                    {
                        path.clear();
                        final int[] done = inParts(grid, finder, start, cell, budget, path);

                        assertEquals(expectedResult, done[0]);
                        assertEquals(closed, done[1]);
                        assertEquals(GridPathFinderTest.cells(expected), GridPathFinderTest.cells(path));
                        assertEquals(expected.getCost(), path.getCost(), 0.0);
                    }
                }
            }
        }
        final int count = found;
        assertTrue(count > 400, () -> "Too few paths found: " + count);
    }

    /**
     * The cells of a rectangle reached inside: the path ends on the nearest one.
     */
    @Test
    void testInside()
    {
        final CostTextGrid grid = new CostTextGrid(".......", ".......");
        final GridPathFinder finder = new GridPathFinder(7, 2, GridMoves.FOUR);
        final GridPath path = new GridPath(14);

        assertEquals(SearchResult.FOUND,
                     finder.search(grid, 0, 1, new GoalArea(3, 0, 2, 2, GoalReach.INSIDE), 100, path));
        assertEquals("0,1 1,1 2,1 3,1", GridPathFinderTest.cells(path));
        assertEquals(3.0, path.getCost(), EPSILON);
        assertEquals(4, finder.getClosedCount());
    }

    /**
     * The cells beside a building of walls, its corner cells included: the path ends on the nearest one by a diagonal.
     */
    @Test
    void testBeside()
    {
        final CostTextGrid grid = new CostTextGrid("......", "......", "..##..", "..##..", "......", "......");
        final GridPathFinder finder = new GridPathFinder(6, 6, GridMoves.EIGHT);
        final GridPath path = new GridPath(36);
        final GoalArea building = new GoalArea(2, 2, 2, 2, GoalReach.BESIDE);

        assertEquals(SearchResult.FOUND, finder.search(grid, 0, 0, building, GridPathFinder.UNLIMITED, path));
        assertEquals("0,0 1,1", GridPathFinderTest.cells(path));
        assertEquals(SQRT2, path.getCost(), EPSILON);

        assertEquals(SearchResult.FOUND, finder.search(grid, 5, 3, building, GridPathFinder.UNLIMITED, path));
        assertEquals("5,3 4,3", GridPathFinderTest.cells(path));
    }

    /**
     * The ring of an area at the edge leaves out the cells off the grid, and takes them across the edge on an axis
     * that wraps, the corner cell across both edges included.
     */
    @Test
    void testBesideEdge()
    {
        final CostTextGrid grid = new CostTextGrid("...", "...", "...");
        final GridPathFinder finder = new GridPathFinder(3, 3, GridMoves.FOUR);
        final GridPath path = new GridPath(9);
        final GoalArea corner = new GoalArea(0, 0, 1, 1, GoalReach.BESIDE);

        assertEquals(SearchResult.FOUND, finder.search(grid, 2, 2, corner, GridPathFinder.UNLIMITED, path));
        assertEquals(2.0, path.getCost(), EPSILON);
        assertEquals(1, path.getX(2));
        assertEquals(1, path.getY(2));

        finder.setWrap(true, false);

        assertEquals(SearchResult.FOUND, finder.search(grid, 2, 2, corner, GridPathFinder.UNLIMITED, path));
        assertEquals("2,2 2,1", GridPathFinderTest.cells(path));

        finder.setWrap(true, true);

        assertEquals(SearchResult.FOUND, finder.search(grid, 2, 2, corner, GridPathFinder.UNLIMITED, path));
        assertEquals("2,2", GridPathFinderTest.cells(path));
        assertEquals(0.0, path.getCost(), 0.0);
    }

    /**
     * An area spanning a whole axis that wraps: its own cells are never beside it, only the rows next to it.
     */
    @Test
    void testBesideWholeWrappedAxis()
    {
        final CostTextGrid grid = new CostTextGrid("....", "....", "....");
        final GridPathFinder finder = new GridPathFinder(4, 3, GridMoves.FOUR);
        finder.setWrap(true, false);
        final GridPath path = new GridPath(12);

        assertEquals(SearchResult.FOUND,
                     finder.search(grid, 3, 1, new GoalArea(0, 1, 4, 1, GoalReach.BESIDE), 100, path));
        assertEquals("3,1 3,0", GridPathFinderTest.cells(path));
    }

    /**
     * A start that is a goal cell gives a path of one cell and no cost, whether the closest reachable cell is on or
     * not.
     */
    @Test
    void testStartIsGoal()
    {
        final CostTextGrid grid = new CostTextGrid("...", "...");
        final GridPathFinder finder = new GridPathFinder(3, 2, GridMoves.EIGHT);
        final GridPath path = new GridPath(6);
        finder.setClosest(true);

        assertEquals(SearchResult.FOUND, finder.search(grid, 1, 1, new GoalArea(0, 0, 2, 2, GoalReach.INSIDE), 1, path));
        assertEquals("1,1", GridPathFinderTest.cells(path));
        assertEquals(0.0, path.getCost(), 0.0);
        assertEquals(1, finder.getClosedCount());
        assertFalse(finder.isSearching());

        assertEquals(SearchResult.FOUND, finder.search(grid, 2, 0, new GoalArea(0, 0, 2, 1, GoalReach.BESIDE), 1, path));
        assertEquals("2,0", GridPathFinderTest.cells(path));
    }

    /**
     * A closed pen: without the option nothing is found and the path is emptied; with it the path goes to the reached
     * cell nearest the pen, the lower cost first among the nearest by the heuristic.
     */
    @Test
    void testClosest()
    {
        final CostTextGrid grid = new CostTextGrid(".......", "..###..", "..#.#..", "..###..", ".......");
        final GridPathFinder finder = new GridPathFinder(7, 5, GridMoves.EIGHT);
        final GridPath path = new GridPath(35);
        final GoalArea pen = new GoalArea(3, 2, 1, 1, GoalReach.INSIDE);
        assertTrue(finder.find(grid, 0, 0, 6, 4, path));

        assertFalse(finder.isClosest());
        assertEquals(SearchResult.NONE, finder.search(grid, 0, 0, pen, GridPathFinder.UNLIMITED, path));
        assertEquals(0, path.getLength());

        finder.setClosest(true);

        assertTrue(finder.isClosest());
        assertEquals(SearchResult.PARTIAL, finder.search(grid, 0, 0, pen, GridPathFinder.UNLIMITED, path));
        assertEquals(1, path.getX(path.getLength() - 1));
        assertEquals(2, path.getY(path.getLength() - 1));
        assertEquals(1.0 + SQRT2, path.getCost(), EPSILON);

        assertEquals(SearchResult.PARTIAL, finder.search(grid, 6, 0, pen, GridPathFinder.UNLIMITED, path));
        assertEquals(5, path.getX(path.getLength() - 1));
        assertEquals(2, path.getY(path.getLength() - 1));
    }

    /**
     * A start shut in by walls is the closest reachable cell: a path of one cell.
     */
    @Test
    void testClosestStartAlone()
    {
        final CostTextGrid grid = new CostTextGrid("###", "#.#", "###");
        final GridPathFinder finder = new GridPathFinder(3, 3, GridMoves.EIGHT);
        finder.setClosest(true);
        final GridPath path = new GridPath(9);

        assertEquals(SearchResult.PARTIAL,
                     finder.search(grid, 1, 1, new GoalArea(0, 0, 1, 1, GoalReach.INSIDE), 1, path));
        assertEquals("1,1", GridPathFinderTest.cells(path));
        assertEquals(0.0, path.getCost(), 0.0);
    }

    /**
     * The budget: each call closes at most its budget, the path is written at the end only, and the closed count of
     * each call adds up to the cells closed by one call.
     */
    @Test
    void testBudget()
    {
        final CostTextGrid grid = new CostTextGrid("..........");
        final GridPathFinder finder = new GridPathFinder(10, 1, GridMoves.FOUR);
        final GridPath path = new GridPath(10);
        final GoalArea end = new GoalArea(9, 0, 1, 1, GoalReach.INSIDE);

        assertEquals(0, finder.getClosedCount());
        assertFalse(finder.isSearching());
        assertEquals(SearchResult.IN_PROGRESS, finder.search(grid, 0, 0, end, 3, path));
        assertTrue(finder.isSearching());
        assertEquals(3, finder.getClosedCount());
        assertEquals(SearchResult.IN_PROGRESS, finder.resume());
        assertEquals(SearchResult.IN_PROGRESS, finder.resume());
        assertEquals(0, path.getLength());
        assertEquals(SearchResult.FOUND, finder.resume());
        assertEquals(1, finder.getClosedCount());
        assertFalse(finder.isSearching());
        assertEquals(10, path.getLength());
        assertEquals(9.0, path.getCost(), 0.0);
        assertEquals(Integer.MAX_VALUE, GridPathFinder.UNLIMITED);
    }

    /**
     * A search ends in the call whose last expansion leaves no cell to expand, even at its budget.
     */
    @Test
    void testEndAtBudget()
    {
        final CostTextGrid grid = new CostTextGrid("..#.");
        final GridPathFinder finder = new GridPathFinder(4, 1, GridMoves.FOUR);
        final GridPath path = new GridPath(4);
        final GoalArea beyond = new GoalArea(3, 0, 1, 1, GoalReach.INSIDE);

        assertEquals(SearchResult.IN_PROGRESS, finder.search(grid, 0, 0, beyond, 1, path));
        assertEquals(SearchResult.NONE, finder.resume());
        assertEquals(1, finder.getClosedCount());
        assertFalse(finder.isSearching());
    }

    /**
     * {@code find} and a new search abandon the search in progress; a refused call keeps it.
     */
    @Test
    void testAbandon()
    {
        final CostTextGrid grid = new CostTextGrid("......", "......");
        final GridPathFinder finder = new GridPathFinder(6, 2, GridMoves.EIGHT);
        final GridPath path = new GridPath(12);
        final GridPath other = new GridPath(12);
        final GoalArea area = new GoalArea(5, 1, 1, 1, GoalReach.INSIDE);
        final GoalArea outside = new GoalArea(5, 1, 2, 1, GoalReach.INSIDE);

        assertEquals(SearchResult.IN_PROGRESS, finder.search(grid, 0, 0, area, 1, path));
        assertThrows(IllegalArgumentException.class, () -> finder.search(grid, 0, 0, outside, 1, other));
        assertThrows(IllegalArgumentException.class, () -> finder.find(grid, 0, 0, 6, 0, other));
        assertTrue(finder.isSearching());
        assertEquals(SearchResult.IN_PROGRESS, finder.resume());

        assertTrue(finder.find(grid, 0, 0, 1, 0, other));
        assertFalse(finder.isSearching());
        assertThrows(IllegalStateException.class, finder::resume);
        assertEquals(0, path.getLength());

        assertEquals(SearchResult.IN_PROGRESS, finder.search(grid, 0, 0, area, 1, path));
        assertEquals(SearchResult.FOUND, finder.search(grid, 0, 1, area, GridPathFinder.UNLIMITED, other));
        assertFalse(finder.isSearching());
        assertEquals(0, path.getLength());
    }

    /**
     * {@code find} toward an impassable goal is an answer, not a refusal: it abandons the search in progress, whose
     * path stays as it was (ADR-0475).
     */
    @Test
    void testImpassableGoalAbandons()
    {
        final CostTextGrid grid = new CostTextGrid("......", ".....#");
        final GridPathFinder finder = new GridPathFinder(6, 2, GridMoves.FOUR);
        final GridPath path = new GridPath(12);
        final GridPath other = new GridPath(12);
        assertTrue(finder.find(grid, 0, 0, 1, 0, path));

        assertEquals(SearchResult.IN_PROGRESS,
                     finder.search(grid, 0, 0, new GoalArea(5, 0, 1, 1, GoalReach.INSIDE), 1, path));
        assertFalse(finder.find(grid, 0, 0, 5, 1, other));
        assertFalse(finder.isSearching());
        assertThrows(IllegalStateException.class, finder::resume);
        assertEquals(2, path.getLength());
    }

    /**
     * The wrap-around and the closest reachable cell set during a search apply to the next one: the search keeps the
     * values it started with.
     */
    @Test
    void testSettingsKept()
    {
        final CostTextGrid grid = new CostTextGrid(".......", "..###..", "..#.#..", "..###..", ".......");
        final GridPathFinder finder = new GridPathFinder(7, 5, GridMoves.EIGHT);
        final GridPath expected = new GridPath(35);
        final GridPath path = new GridPath(35);
        final GoalArea pen = new GoalArea(3, 2, 1, 1, GoalReach.INSIDE);
        finder.setClosest(true);
        assertEquals(SearchResult.PARTIAL, finder.search(grid, 0, 0, pen, GridPathFinder.UNLIMITED, expected));

        assertEquals(SearchResult.IN_PROGRESS, finder.search(grid, 0, 0, pen, 1, path));
        finder.setClosest(false);
        finder.setWrap(true, true);
        SearchResult result = SearchResult.IN_PROGRESS;
        while (result == SearchResult.IN_PROGRESS)
        {
            result = finder.resume();
        }

        assertEquals(SearchResult.PARTIAL, result);
        assertEquals(GridPathFinderTest.cells(expected), GridPathFinderTest.cells(path));
        assertFalse(finder.isClosest());
        assertTrue(finder.isWrapX());
        assertEquals(SearchResult.NONE, finder.search(grid, 0, 0, pen, GridPathFinder.UNLIMITED, path));
    }

    /**
     * The grid changed between two parts: a cell reached keeps the passability and the cost it was read with, a cell
     * not reached yet is read as it is then.
     */
    @Test
    void testGridChangedBetweenParts()
    {
        final RandomCostGrid grid = new RandomCostGrid(new RandomSource(1L), 5, 1);
        for (int x = 0; x < 5; x++)
        {
            grid.set(x, 0, false, 1.0);
        }
        final GridPathFinder finder = new GridPathFinder(5, 1, GridMoves.FOUR);
        final GridPath path = new GridPath(5);

        assertEquals(SearchResult.IN_PROGRESS,
                     finder.search(grid, 0, 0, new GoalArea(4, 0, 1, 1, GoalReach.INSIDE), 1, path));
        grid.set(1, 0, true, 9.0);
        grid.set(3, 0, false, 2.0);
        SearchResult result = SearchResult.IN_PROGRESS;
        while (result == SearchResult.IN_PROGRESS)
        {
            result = finder.resume();
        }

        assertEquals(SearchResult.FOUND, result);
        assertEquals("0,0 1,0 2,0 3,0 4,0", GridPathFinderTest.cells(path));
        assertEquals(5.0, path.getCost(), 0.0);
    }

    /**
     * A cell reached by a diagonal move, then by a cheaper straight one after the grid changed, keeps the cost it was
     * read with: the path through it costs what the grid cost when the cell was reached.
     */
    @Test
    void testLoweredCellKeepsCost()
    {
        final RandomCostGrid grid = new RandomCostGrid(new RandomSource(3L), 3, 2);
        for (int i = 0; i < 6; i++)
        {
            grid.set(i % 3, i / 3, false, 1.0);
        }
        grid.set(2, 0, true, 1.0);
        grid.set(1, 1, false, 4.0);
        final GridPathFinder finder = new GridPathFinder(3, 2, GridMoves.EIGHT);
        final GridPath path = new GridPath(6);

        assertEquals(SearchResult.IN_PROGRESS,
                     finder.search(grid, 0, 0, new GoalArea(2, 1, 1, 1, GoalReach.INSIDE), 1, path));
        grid.set(1, 1, false, 1.0);
        SearchResult result = SearchResult.IN_PROGRESS;
        while (result == SearchResult.IN_PROGRESS)
        {
            result = finder.resume();
        }

        assertEquals(SearchResult.FOUND, result);
        assertEquals("0,0 1,0 1,1 2,1", GridPathFinderTest.cells(path));
        assertEquals(6.0, path.getCost(), 0.0);
    }

    /**
     * A cost refused during a part abandons the search and leaves the path unchanged.
     */
    @Test
    void testInvalidCostAbandons()
    {
        final RandomCostGrid grid = new RandomCostGrid(new RandomSource(2L), 4, 1);
        for (int x = 0; x < 4; x++)
        {
            grid.set(x, 0, false, 1.0);
        }
        final GridPathFinder finder = new GridPathFinder(4, 1, GridMoves.FOUR);
        final GridPath path = new GridPath(4);
        assertTrue(finder.find(grid, 0, 0, 1, 0, path));
        final GoalArea area = new GoalArea(3, 0, 1, 1, GoalReach.BESIDE);

        assertEquals(SearchResult.IN_PROGRESS, finder.search(grid, 0, 0, area, 1, path));
        grid.set(2, 0, false, Double.NaN);
        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class, finder::resume);

        assertTrue(error.getMessage().contains("2, 0"), error::getMessage);
        assertFalse(finder.isSearching());
        assertEquals("0,0 1,0", GridPathFinderTest.cells(path));
        assertThrows(IllegalStateException.class, finder::resume);
    }

    /**
     * Invalid searches are refused and change nothing; a call that continues no search is refused.
     */
    @Test
    void testRefusals()
    {
        final CostTextGrid grid = new CostTextGrid("...", ".#.");
        final GridPathFinder finder = new GridPathFinder(3, 2, GridMoves.FOUR);
        final GridPath path = new GridPath(6);
        final GoalArea area = new GoalArea(2, 0, 1, 1, GoalReach.INSIDE);
        assertThrows(IllegalStateException.class, finder::resume);
        assertEquals(SearchResult.FOUND, finder.search(grid, 0, 0, area, GridPathFinder.UNLIMITED, path));
        assertThrows(IllegalStateException.class, finder::resume);
        final String before = GridPathFinderTest.cells(path);
        final CostTextGrid other = new CostTextGrid("..", "..");
        final GridPath small = new GridPath(5);
        final int unlimited = GridPathFinder.UNLIMITED;

        assertThrows(IllegalArgumentException.class, () -> finder.search(null, 0, 0, area, unlimited, path));
        assertThrows(IllegalArgumentException.class, () -> finder.search(grid, 0, 0, area, unlimited, null));
        assertThrows(IllegalArgumentException.class, () -> finder.search(grid, 0, 0, null, unlimited, path));
        assertThrows(IllegalArgumentException.class, () -> finder.search(other, 0, 0, area, unlimited, path));
        assertThrows(IllegalArgumentException.class, () -> finder.search(grid, 0, 0, area, unlimited, small));
        assertThrows(IllegalArgumentException.class, () -> finder.search(grid, -1, 0, area, unlimited, path));
        assertThrows(IllegalArgumentException.class, () -> finder.search(grid, 0, 2, area, unlimited, path));
        assertThrows(IllegalArgumentException.class, () -> finder.search(grid, 1, 1, area, unlimited, path));
        assertThrows(IllegalArgumentException.class, () -> finder.search(grid, 0, 0, area, 0, path));
        assertThrows(IllegalArgumentException.class, () -> finder.search(grid, 0, 0, area, -1, path));
        assertEquals(before, GridPathFinderTest.cells(path));
        assertFalse(finder.isSearching());
    }

    /**
     * An area not inside the grid is refused by the search.
     */
    @Test
    void testAreaOutsideRefused()
    {
        final CostTextGrid grid = new CostTextGrid("...", "...");
        final GridPathFinder finder = new GridPathFinder(3, 2, GridMoves.FOUR);
        final GridPath path = new GridPath(6);
        final int unlimited = GridPathFinder.UNLIMITED;
        final GoalArea left = new GoalArea(-1, 0, 1, 1, GoalReach.BESIDE);
        final GoalArea bottom = new GoalArea(0, -1, 1, 1, GoalReach.BESIDE);
        final GoalArea right = new GoalArea(1, 0, 3, 1, GoalReach.INSIDE);
        final GoalArea top = new GoalArea(0, 1, 1, 2, GoalReach.INSIDE);
        final GoalArea whole = new GoalArea(0, 0, 3, 2, GoalReach.INSIDE);

        assertThrows(IllegalArgumentException.class, () -> finder.search(grid, 0, 0, left, unlimited, path));
        assertThrows(IllegalArgumentException.class, () -> finder.search(grid, 0, 0, bottom, unlimited, path));
        assertThrows(IllegalArgumentException.class, () -> finder.search(grid, 0, 0, right, unlimited, path));
        assertThrows(IllegalArgumentException.class, () -> finder.search(grid, 0, 0, top, unlimited, path));
        assertEquals(SearchResult.FOUND, finder.search(grid, 2, 1, whole, unlimited, path));
    }

    /**
     * A goal area holds its values, compares by them, and refuses a size under one or no reach.
     */
    @Test
    void testGoalArea()
    {
        final GoalArea area = new GoalArea(-2, 3, 4, 5, GoalReach.BESIDE);

        assertEquals(-2, area.x());
        assertEquals(3, area.y());
        assertEquals(4, area.width());
        assertEquals(5, area.height());
        assertEquals(GoalReach.BESIDE, area.reach());
        assertEquals(new GoalArea(-2, 3, 4, 5, GoalReach.BESIDE), area);
        assertNotEquals(new GoalArea(-2, 3, 4, 5, GoalReach.INSIDE), area);
        assertThrows(IllegalArgumentException.class, () -> new GoalArea(0, 0, 0, 1, GoalReach.INSIDE));
        assertThrows(IllegalArgumentException.class, () -> new GoalArea(0, 0, 1, 0, GoalReach.INSIDE));
        assertThrows(IllegalArgumentException.class, () -> new GoalArea(0, 0, 1, 1, null));
    }

    /**
     * Searches toward areas, in one call and in parts, allocate nothing.
     */
    @Test
    void testNoAllocation()
    {
        final CostTextGrid grid = new CostTextGrid("..#....", ".##.#3.", "...2..#", "##.#...");
        final GridPathFinder four = new GridPathFinder(7, 4, GridMoves.FOUR);
        final GridPathFinder eight = new GridPathFinder(7, 4, GridMoves.EIGHT);
        final GridPath path = new GridPath(28);
        final GoalArea beside = new GoalArea(4, 1, 2, 2, GoalReach.BESIDE);
        final GoalArea inside = new GoalArea(5, 0, 2, 1, GoalReach.INSIDE);
        final GoalArea shut = new GoalArea(0, 3, 1, 1, GoalReach.INSIDE);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                four.setWrap(i % 2 == 0, i % 3 == 0);
                four.setClosest(i % 5 == 0);
                SearchResult result = four.search(grid, 0, 0, beside, 1 + i % 4, path);
                while (result == SearchResult.IN_PROGRESS)
                {
                    result = four.resume();
                }
                eight.search(grid, 0, 2, inside, GridPathFinder.UNLIMITED, path);
                eight.setClosest(i % 2 == 0);
                eight.search(grid, 6, 0, shut, GridPathFinder.UNLIMITED, path);
            }
        }, 1024L);

        assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
    }
}
