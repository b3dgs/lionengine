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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.ref.WeakReference;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.RandomSource;

/**
 * Tests of {@link GridPathFinder} and {@link GridPath}: cheapest paths against a Dijkstra reference on seeded random
 * grids, costs, the corner rule, the wrap-around, the order of the ties, reuse, the refused arguments and no
 * allocation (REQ-PATH-002, ADR-0230).
 */
final class GridPathFinderTest
{
    /** Tolerance of a cost. */
    private static final double EPSILON = 1.0E-9;
    /** Square root of two. */
    private static final double SQRT2 = Math.sqrt(2.0);
    /** Costs drawn for the random grids. */
    private static final double[] COSTS =
    {
        1.0, 1.0, 1.0, 1.5, 2.0, 3.0, 7.25
    };

    /**
     * Creates the test.
     */
    GridPathFinderTest()
    {
        super();
    }

    /**
     * Finds a path on a grid with its own size.
     *
     * @param grid The grid.
     * @param moves The moves.
     * @param startX The column of the start.
     * @param startY The row of the start.
     * @param goalX The column of the goal.
     * @param goalY The row of the goal.
     * @return The path, empty if none.
     */
    private static GridPath find(CostGrid grid, GridMoves moves, int startX, int startY, int goalX, int goalY)
    {
        final GridPath path = new GridPath(grid.getWidth() * grid.getHeight());
        new GridPathFinder(grid.getWidth(), grid.getHeight(), moves).find(grid, startX, startY, goalX, goalY, path);
        return path;
    }

    /**
     * Writes the cells of a path as {@code x,y} pairs separated by spaces.
     *
     * @param path The path.
     * @return The cells.
     */
    static String cells(GridPath path)
    {
        final StringBuilder text = new StringBuilder();
        for (int i = 0; i < path.getLength(); i++)
        {
            if (i > 0)
            {
                text.append(' ');
            }
            text.append(path.getX(i)).append(',').append(path.getY(i));
        }
        return text.toString();
    }

    /**
     * Returns the distance of two coordinates on an axis, the short way round if it wraps.
     *
     * @param a The first coordinate.
     * @param b The second coordinate.
     * @param size The size of the axis.
     * @param wrap {@code true} if the axis wraps.
     * @return The distance.
     */
    private static int step(int a, int b, int size, boolean wrap)
    {
        final int direct = Math.abs(a - b);
        return wrap ? Math.min(direct, size - direct) : direct;
    }

    /**
     * Checks that a path is made of legal moves from its start to its goal and that its cost is the sum of the cells
     * it enters.
     *
     * @param grid The grid.
     * @param finder The search.
     * @param path The path.
     */
    static void assertLegal(CostGrid grid, GridPathFinder finder, GridPath path)
    {
        double cost = 0.0;
        for (int i = 1; i < path.getLength(); i++)
        {
            final int x0 = path.getX(i - 1);
            final int y0 = path.getY(i - 1);
            final int x1 = path.getX(i);
            final int y1 = path.getY(i);
            final int dx = step(x0, x1, grid.getWidth(), finder.isWrapX());
            final int dy = step(y0, y1, grid.getHeight(), finder.isWrapY());
            assertTrue(grid.isPassable(x1, y1), () -> "Wall entered: " + cells(path));
            assertTrue(dx <= 1 && dy <= 1 && dx + dy > 0, () -> "Not a move: " + cells(path));
            final boolean diagonal = dx + dy == 2;
            if (diagonal)
            {
                assertEquals(GridMoves.EIGHT, finder.getMoves());
                assertTrue(grid.isPassable(x1, y0) && grid.isPassable(x0, y1), () -> "Corner cut: " + cells(path));
            }
            cost += grid.getCost(x1, y1) * (diagonal ? GridPathFinder.DIAGONAL : 1.0);
        }
        assertEquals(cost, path.getCost(), EPSILON);
    }

    /**
     * Straight moves along an open row: one cell per step, a cost of one per cell entered.
     */
    @Test
    void testStraight()
    {
        final GridPath path = find(new CostTextGrid("....."), GridMoves.FOUR, 0, 0, 4, 0);

        assertEquals("0,0 1,0 2,0 3,0 4,0", cells(path));
        assertEquals(4.0, path.getCost(), EPSILON);
    }

    /**
     * The start being the goal gives a path of one cell and no cost.
     */
    @Test
    void testStartIsGoal()
    {
        final GridPath path = find(new CostTextGrid("...", "..."), GridMoves.EIGHT, 1, 1, 1, 1);

        assertEquals("1,1", cells(path));
        assertEquals(0.0, path.getCost(), EPSILON);
    }

    /**
     * Eight moves cross an open square on its diagonal, each diagonal step costing the square root of two.
     */
    @Test
    void testDiagonal()
    {
        final GridPath path = find(new CostTextGrid("...", "...", "..."), GridMoves.EIGHT, 0, 0, 2, 2);

        assertEquals("0,0 1,1 2,2", cells(path));
        assertEquals(2.0 * SQRT2, path.getCost(), EPSILON);
        assertEquals(SQRT2, GridPathFinder.DIAGONAL, 0.0);
    }

    /**
     * A diagonal move is refused when a cell beside it is a wall: the path goes round the corner.
     */
    @Test
    void testNoCornerCut()
    {
        final CostTextGrid grid = new CostTextGrid(".#", "..");

        assertEquals("0,0 0,1 1,1", cells(find(grid, GridMoves.EIGHT, 0, 0, 1, 1)));
        assertEquals("1,1 0,1 0,0", cells(find(grid, GridMoves.EIGHT, 1, 1, 0, 0)));
        assertEquals("0,1 1,1", cells(find(new CostTextGrid("#.", ".."), GridMoves.EIGHT, 0, 1, 1, 1)));
    }

    /**
     * The path goes round expensive cells when it is cheaper, and through them when it is not.
     */
    @Test
    void testCosts()
    {
        final GridPath around = find(new CostTextGrid("1999991", "1111111"), GridMoves.FOUR, 0, 0, 6, 0);

        assertEquals("0,0 0,1 1,1 2,1 3,1 4,1 5,1 6,1 6,0", cells(around));
        assertEquals(8.0, around.getCost(), EPSILON);

        final GridPath through = find(new CostTextGrid("1131", "1#11", "1111"), GridMoves.FOUR, 0, 0, 3, 0);

        assertEquals("0,0 1,0 2,0 3,0", cells(through));
        assertEquals(5.0, through.getCost(), EPSILON);
    }

    /**
     * Ties are broken by the heuristic, then by the lower cell index: on an open square both ways keep to row 0.
     */
    @Test
    void testTies()
    {
        final CostTextGrid grid = new CostTextGrid("...", "...", "...");

        assertEquals("0,0 1,0 2,0 2,1 2,2", cells(find(grid, GridMoves.FOUR, 0, 0, 2, 2)));
        assertEquals("2,2 2,1 2,0 1,0 0,0", cells(find(grid, GridMoves.FOUR, 2, 2, 0, 0)));
    }

    /**
     * On an axis that wraps around, a move off an edge reaches the opposite one; off by default.
     */
    @Test
    void testWrap()
    {
        final CostTextGrid row = new CostTextGrid(".....");
        final GridPathFinder finder = new GridPathFinder(5, 1, GridMoves.FOUR);
        final GridPath path = new GridPath(5);

        assertFalse(finder.isWrapX());
        assertFalse(finder.isWrapY());
        assertTrue(finder.find(row, 0, 0, 4, 0, path));
        assertEquals(4.0, path.getCost(), EPSILON);

        finder.setWrap(true, false);

        assertTrue(finder.isWrapX());
        assertTrue(finder.find(row, 0, 0, 4, 0, path));
        assertEquals("0,0 4,0", cells(path));
        assertEquals(1.0, path.getCost(), EPSILON);

        final GridPathFinder column = new GridPathFinder(1, 4, GridMoves.FOUR);
        column.setWrap(false, true);
        final GridPath vertical = new GridPath(4);

        assertTrue(column.isWrapY());
        assertTrue(column.find(new CostTextGrid(".", ".", ".", "."), 0, 0, 0, 3, vertical));
        assertEquals("0,0 0,3", cells(vertical));
    }

    /**
     * A diagonal move across a wrapped edge follows the corner rule with the wrapped cells.
     */
    @Test
    void testWrapDiagonal()
    {
        final GridPathFinder finder = new GridPathFinder(3, 3, GridMoves.EIGHT);
        finder.setWrap(true, true);
        final GridPath path = new GridPath(9);

        assertTrue(finder.find(new CostTextGrid("...", "...", "..."), 0, 0, 2, 2, path));
        assertEquals("0,0 2,2", cells(path));
        assertEquals(SQRT2, path.getCost(), EPSILON);

        assertTrue(finder.find(new CostTextGrid("..#", "...", "..."), 0, 0, 2, 2, path));
        assertEquals(2.0, path.getCost(), EPSILON);
        assertLegal(new CostTextGrid("..#", "...", "..."), finder, path);
    }

    /**
     * A goal that cannot be reached gives no path and empties the path given.
     */
    @Test
    void testUnreachable()
    {
        final CostTextGrid grid = new CostTextGrid("..#.", "..#.");
        final GridPathFinder finder = new GridPathFinder(4, 2, GridMoves.EIGHT);
        final GridPath path = new GridPath(8);

        assertTrue(finder.find(grid, 0, 0, 1, 1, path));
        assertEquals(2, path.getLength());
        assertFalse(finder.find(grid, 0, 0, 3, 0, path));
        assertEquals(0, path.getLength());
        assertEquals(0.0, path.getCost(), 0.0);
    }

    /**
     * An impassable goal, such as a click on a wall, is a goal that cannot be reached, as for a search toward an area
     * on the same cell: no path, the path given emptied, no cell closed, and the finder ready for the next search
     * (ADR-0475).
     */
    @Test
    void testImpassableGoal()
    {
        final CostTextGrid grid = new CostTextGrid("...", ".#.");
        final GridPathFinder finder = new GridPathFinder(3, 2, GridMoves.FOUR);
        final GridPath path = new GridPath(6);
        assertTrue(finder.find(grid, 0, 0, 2, 0, path));

        assertFalse(finder.find(grid, 0, 0, 1, 1, path));
        assertEquals(0, path.getLength());
        assertEquals(0.0, path.getCost(), 0.0);
        assertEquals(0, finder.getClosedCount());

        final GoalArea wall = new GoalArea(1, 1, 1, 1, GoalReach.INSIDE);
        assertEquals(SearchResult.NONE, finder.search(grid, 0, 0, wall, GridPathFinder.UNLIMITED, path));

        assertTrue(finder.find(grid, 0, 0, 2, 1, path));
        assertEquals("0,0 1,0 2,0 2,1", cells(path));
    }

    /**
     * Every path found on seeded random grids costs what Dijkstra's algorithm finds, is made of legal moves and is the
     * same for the same call; the search is reused between grids of its size.
     */
    @Test
    void testRandomAgainstDijkstra()
    {
        final RandomSource random = new RandomSource(0x5EEDL);
        int found = 0;
        for (int grids = 0; grids < 200; grids++)
        {
            final RandomGrid grid = new RandomGrid(random, 1 + random.nextInt(12), 1 + random.nextInt(12));
            final GridMoves moves = random.nextBoolean() ? GridMoves.FOUR : GridMoves.EIGHT;
            final GridPathFinder finder = new GridPathFinder(grid.getWidth(), grid.getHeight(), moves);
            finder.setWrap(random.nextBoolean(), random.nextBoolean());
            final GridPath path = new GridPath(grid.getWidth() * grid.getHeight());
            final GridPath again = new GridPath(grid.getWidth() * grid.getHeight());
            for (int pairs = 0; pairs < 5; pairs++)
            {
                final int start = grid.randomPassable(random);
                final int goal = grid.randomPassable(random);
                if (start >= 0)
                {
                    found += check(grid, finder, start, goal, path, again);
                }
            }
        }
        assertTrue(found > 500, () -> "Too few paths found to be meaningful");
    }

    /**
     * Checks one search against the reference.
     *
     * @param grid The grid.
     * @param finder The search.
     * @param start The start cell.
     * @param goal The goal cell.
     * @param path The path.
     * @param again The path of the same search run again.
     * @return {@code 1} if a path was found, {@code 0} otherwise.
     */
    private static int check(RandomGrid grid,
                             GridPathFinder finder,
                             int start,
                             int goal,
                             GridPath path,
                             GridPath again)
    {
        final int width = grid.getWidth();
        final boolean result = finder.find(grid, start % width, start / width, goal % width, goal / width, path);
        final double expected = DijkstraReference.cost(grid,
                                                       finder.getMoves(),
                                                       finder.isWrapX(),
                                                       finder.isWrapY(),
                                                       start,
                                                       goal);
        assertEquals(expected < Double.POSITIVE_INFINITY, result);
        int count = 0;
        if (result)
        {
            assertEquals(expected, path.getCost(), EPSILON);
            assertEquals(start % width, path.getX(0));
            assertEquals(start / width, path.getY(0));
            assertEquals(goal % width, path.getX(path.getLength() - 1));
            assertEquals(goal / width, path.getY(path.getLength() - 1));
            assertLegal(grid, finder, path);
            finder.find(grid, start % width, start / width, goal % width, goal / width, again);
            assertEquals(cells(path), cells(again));
            count = 1;
        }
        return count;
    }

    /**
     * A grid of uniform cost only implements the methods of {@link PathGrid}: its cost is one.
     */
    @Test
    void testDefaultCost()
    {
        final CostGrid grid = new UniformGrid();

        assertEquals(GridPathFinder.MIN_COST, grid.getCost(0, 0), 0.0);
        assertEquals(1.0, GridPathFinder.MIN_COST, 0.0);
        assertEquals(3, find(grid, GridMoves.FOUR, 0, 0, 2, 0).getLength());
    }

    /**
     * The search gives its size and moves.
     */
    @Test
    void testGetters()
    {
        final GridPathFinder finder = new GridPathFinder(7, 3, GridMoves.EIGHT);

        assertEquals(7, finder.getWidth());
        assertEquals(3, finder.getHeight());
        assertEquals(GridMoves.EIGHT, finder.getMoves());
    }

    /**
     * The counter of the searches restarts when it overflows, without changing the results.
     */
    @Test
    void testGenerationOverflow()
    {
        final CostTextGrid grid = new CostTextGrid("..2.", ".#..", "....");
        final GridPathFinder finder = new GridPathFinder(4, 3, GridMoves.EIGHT);
        final GridPath path = new GridPath(12);
        finder.setGeneration(Integer.MAX_VALUE - 1);

        for (int i = 0; i < 4; i++)
        {
            assertTrue(finder.find(grid, i % 2 * 3, 0, 3 - i % 2 * 3, 2, path));
            assertEquals(cells(find(grid, GridMoves.EIGHT, i % 2 * 3, 0, 3 - i % 2 * 3, 2)), cells(path));
        }
    }

    /**
     * Invalid sizes and moves are refused at construction.
     */
    @Test
    void testConstructorRefusals()
    {
        assertThrows(IllegalArgumentException.class, () -> new GridPathFinder(0, 1, GridMoves.FOUR));
        assertThrows(IllegalArgumentException.class, () -> new GridPathFinder(1, 0, GridMoves.FOUR));
        assertThrows(IllegalArgumentException.class, () -> new GridPathFinder(-1, 1, GridMoves.FOUR));
        assertThrows(IllegalArgumentException.class,
                     () -> new GridPathFinder(Integer.MAX_VALUE, 2, GridMoves.FOUR));
        assertThrows(IllegalArgumentException.class, () -> new GridPathFinder(1, 1, null));
        assertThrows(IllegalArgumentException.class, () -> new GridPath(0));
    }

    /**
     * Invalid searches are refused and leave the path unchanged.
     */
    @Test
    void testRefusals()
    {
        final CostTextGrid grid = new CostTextGrid("...", ".#.");
        final GridPathFinder finder = new GridPathFinder(3, 2, GridMoves.FOUR);
        final GridPath path = new GridPath(6);
        assertTrue(finder.find(grid, 0, 0, 2, 0, path));
        final String before = cells(path);
        final CostTextGrid other = new CostTextGrid("..", "..");
        final GridPath small = new GridPath(5);

        assertThrows(IllegalArgumentException.class, () -> finder.find(null, 0, 0, 2, 0, path));
        assertThrows(IllegalArgumentException.class, () -> finder.find(grid, 0, 0, 2, 0, null));
        assertThrows(IllegalArgumentException.class, () -> finder.find(other, 0, 0, 1, 0, path));
        assertThrows(IllegalArgumentException.class, () -> finder.find(grid, 0, 0, 2, 0, small));
        assertThrows(IllegalArgumentException.class, () -> finder.find(grid, -1, 0, 2, 0, path));
        assertThrows(IllegalArgumentException.class, () -> finder.find(grid, 3, 0, 2, 0, path));
        assertThrows(IllegalArgumentException.class, () -> finder.find(grid, 0, -1, 2, 0, path));
        assertThrows(IllegalArgumentException.class, () -> finder.find(grid, 0, 2, 2, 0, path));
        assertThrows(IllegalArgumentException.class, () -> finder.find(grid, 1, 1, 0, 0, path));
        assertThrows(IllegalArgumentException.class, () -> finder.find(grid, 1, 1, 1, 1, path));
        assertThrows(IllegalArgumentException.class, () -> finder.find(grid, 0, 0, -1, 0, path));
        assertThrows(IllegalArgumentException.class, () -> finder.find(grid, 0, 0, 0, -1, path));
        assertThrows(IllegalArgumentException.class, () -> finder.find(grid, 0, 0, 2, 2, path));
        assertEquals(before, cells(path));
    }

    /**
     * A cost under one, not a number or infinite is refused, naming the cell, and leaves the path unchanged.
     */
    @Test
    void testInvalidCosts()
    {
        final GridPathFinder finder = new GridPathFinder(3, 1, GridMoves.FOUR);
        final GridPath path = new GridPath(3);
        assertTrue(finder.find(new UniformGrid(), 0, 0, 2, 0, path));

        for (final double cost : new double[]
        {
            0.5, 0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY
        })
        {
            final CostGrid grid = new BadCostGrid(cost);
            final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                                 () -> finder.find(grid, 0, 0, 2, 0, path));
            assertTrue(error.getMessage().contains("1, 0"), error::getMessage);
            assertEquals("0,0 1,0 2,0", cells(path));
        }
    }

    /**
     * An index outside the path is refused; a cleared path is empty.
     */
    @Test
    void testPathIndex()
    {
        final GridPath path = find(new CostTextGrid("..."), GridMoves.FOUR, 0, 0, 2, 0);

        assertEquals(3, path.getCapacity());
        assertThrows(IndexOutOfBoundsException.class, () -> path.getX(3));
        assertThrows(IndexOutOfBoundsException.class, () -> path.getY(-1));

        path.clear();

        assertEquals(0, path.getLength());
        assertEquals(0.0, path.getCost(), 0.0);
        assertThrows(IndexOutOfBoundsException.class, () -> path.getX(0));
    }

    /**
     * A search allocates nothing.
     */
    @Test
    void testNoAllocation()
    {
        final CostTextGrid grid = new CostTextGrid("..#....", ".##.#3.", "...2..#", "##.#...");
        final GridPathFinder four = new GridPathFinder(7, 4, GridMoves.FOUR);
        final GridPathFinder eight = new GridPathFinder(7, 4, GridMoves.EIGHT);
        final GridPath path = new GridPath(28);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                four.setWrap(i % 2 == 0, i % 3 == 0);
                four.find(grid, 0, 0, 6, 3, path);
                eight.find(grid, 0, 2, 5, 0, path);
            }
        }, 1024L);

        assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
    }

    /**
     * A grid of cost one everywhere, three by one, writing only the methods of {@link PathGrid}.
     */
    private static final class UniformGrid implements CostGrid
    {
        /**
         * Creates the grid.
         */
        UniformGrid()
        {
            super();
        }

        @Override
        public int getWidth()
        {
            return 3;
        }

        @Override
        public int getHeight()
        {
            return 1;
        }

        @Override
        public boolean isPassable(int x, int y)
        {
            return true;
        }
    }

    /**
     * A row of three cells whose middle one has an invalid cost.
     */
    private static final class BadCostGrid implements CostGrid
    {
        /** The cost of the middle cell. */
        private final double cost;

        /**
         * Creates the grid.
         *
         * @param cost The cost of the middle cell.
         */
        BadCostGrid(double cost)
        {
            super();

            this.cost = cost;
        }

        @Override
        public int getWidth()
        {
            return 3;
        }

        @Override
        public int getHeight()
        {
            return 1;
        }

        @Override
        public boolean isPassable(int x, int y)
        {
            return true;
        }

        @Override
        public double getCost(int x, int y)
        {
            return x == 1 ? cost : 1.0;
        }
    }

    /**
     * A grid drawn from a seeded generator: a quarter of walls, costs from {@link GridPathFinderTest#COSTS}.
     */
    private static final class RandomGrid implements CostGrid
    {
        /** Number of columns. */
        private final int width;
        /** Number of rows. */
        private final int height;
        /** Walls. */
        private final boolean[] walls;
        /** Costs. */
        private final double[] costs;

        /**
         * Draws a grid.
         *
         * @param random The generator.
         * @param width The number of columns.
         * @param height The number of rows.
         */
        RandomGrid(RandomSource random, int width, int height)
        {
            super();

            this.width = width;
            this.height = height;
            walls = new boolean[width * height];
            costs = new double[width * height];
            for (int i = 0; i < walls.length; i++)
            {
                walls[i] = random.nextInt(4) == 0;
                costs[i] = COSTS[random.nextInt(COSTS.length)];
            }
        }

        /**
         * Draws a passable cell.
         *
         * @param random The generator.
         * @return The cell as {@code y * width + x}, {@code -1} if every cell is a wall.
         */
        int randomPassable(RandomSource random)
        {
            for (int tries = 0; tries < 100; tries++)
            {
                final int cell = random.nextInt(walls.length);
                if (!walls[cell])
                {
                    return cell;
                }
            }
            return -1;
        }

        @Override
        public int getWidth()
        {
            return width;
        }

        @Override
        public int getHeight()
        {
            return height;
        }

        @Override
        public boolean isPassable(int x, int y)
        {
            return !walls[y * width + x];
        }

        @Override
        public double getCost(int x, int y)
        {
            return costs[y * width + x];
        }
    }

    /**
     * A search that ended, in one call or in several, keeps neither its grid nor its path: the
     * finder does not hold the map of a closed scene.
     */
    @Test
    void testEndedSearchKeepsNothing()
    {
        final GridPathFinder finder = new GridPathFinder(3, 1, GridMoves.FOUR);

        assertCollected(endedSearch(finder, GridPathFinder.UNLIMITED));
        assertCollected(endedSearch(finder, 1));
        assertFalse(finder.isSearching());
    }

    /**
     * Runs a search to its end on a grid of its own.
     *
     * @param finder The search.
     * @param budget The budget of each call.
     * @return A weak reference to the grid.
     */
    private static WeakReference<CostGrid> endedSearch(GridPathFinder finder, int budget)
    {
        final CostGrid grid = new CostTextGrid("...");
        final GridPath path = new GridPath(3);
        SearchResult result = finder.search(grid, 0, 0, new GoalArea(2, 0, 1, 1, GoalReach.INSIDE), budget, path);
        while (result == SearchResult.IN_PROGRESS)
        {
            result = finder.resume();
        }
        assertEquals(SearchResult.FOUND, result);
        return new WeakReference<>(grid);
    }

    /**
     * Checks that an object is garbage collected.
     *
     * @param reference The reference to the object.
     */
    private static void assertCollected(WeakReference<?> reference)
    {
        for (int i = 0; i < 50 && reference.get() != null; i++)
        {
            System.gc();
        }
        assertNull(reference.get());
    }
}
