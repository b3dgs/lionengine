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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.RandomSource;

/**
 * Tests of {@link CostField}: the cost of every cell against a Dijkstra reference to any source on seeded random grids,
 * every next cell on a cheapest path, the destinations of a group in the order of a brute-force reference, the same
 * field for the same call, the sources, the edge rules, the refused arguments and no allocation (REQ-PATH-004,
 * REQ-PATH-005, ADR-0272, ADR-0278).
 */
final class CostFieldTest
{
    /** Tolerance of a cost. */
    private static final double EPSILON = 1.0E-9;
    /** Square root of two. */
    private static final double SQRT2 = Math.sqrt(2.0);
    /** Infinite cost of a cell not reached. */
    private static final double INFINITE = Double.POSITIVE_INFINITY;

    /**
     * Creates the test.
     */
    CostFieldTest()
    {
        super();
    }

    /**
     * Returns the step of a move along an axis, {@code 2} if the cells are not one step apart.
     *
     * @param a The coordinate left.
     * @param b The coordinate entered.
     * @param size The size of the axis.
     * @param wrap {@code true} if the axis wraps around.
     * @return The step, in {@code [-1, 1]}, or {@code 2}.
     */
    private static int step(int a, int b, int size, boolean wrap)
    {
        final int direct = b - a;
        if (Math.abs(direct) <= 1)
        {
            return direct;
        }
        if (wrap && Math.abs(direct) == size - 1)
        {
            return direct > 0 ? -1 : 1;
        }
        return 2;
    }

    /**
     * Returns the factor of the cost of a legal move between two cells: one straight, the square root of two diagonal.
     *
     * @param grid The grid.
     * @param field The field, for its moves and wrap-around.
     * @param from The cell left, as {@code y * width + x}.
     * @param to The cell entered.
     * @return The factor, {@link Double#NaN} if the move is not legal.
     */
    private static double factor(CostGrid grid, CostField field, int from, int to)
    {
        final int width = grid.getWidth();
        final int x = from % width;
        final int y = from / width;
        final int nx = to % width;
        final int ny = to / width;
        final int dx = step(x, nx, width, field.isWrapX());
        final int dy = step(y, ny, grid.getHeight(), field.isWrapY());
        final boolean far = Math.abs(dx) > 1 || Math.abs(dy) > 1;
        if (far || dx == 0 && dy == 0 || !grid.isPassable(nx, ny))
        {
            return Double.NaN;
        }
        if (dx != 0 && dy != 0)
        {
            final boolean corner = grid.isPassable(nx, y) && grid.isPassable(x, ny);
            return field.getMoves() == GridMoves.EIGHT && corner ? SQRT2 : Double.NaN;
        }
        return 1.0;
    }

    /**
     * Computes by brute force the cheapest cost from every cell to the nearest goal cell of the sources: a Dijkstra
     * reference from each cell, the lowest cost over the goal cells.
     *
     * @param grid The grid.
     * @param field The field, for its moves and wrap-around.
     * @param sources The sources.
     * @return The cost of each cell, {@link Double#POSITIVE_INFINITY} if no goal cell is reached.
     */
    private static double[] reference(CostGrid grid, CostField field, List<GoalArea> sources)
    {
        final int width = grid.getWidth();
        final int height = grid.getHeight();
        final boolean[] goals = goals(grid, field, sources);
        final double[] result = new double[width * height];
        Arrays.fill(result, INFINITE);
        for (int cell = 0; cell < result.length; cell++)
        {
            if (grid.isPassable(cell % width, cell / width))
            {
                final double[] costs = DijkstraReference.costs(grid,
                                                               field.getMoves(),
                                                               field.isWrapX(),
                                                               field.isWrapY(),
                                                               cell);
                for (int goal = 0; goal < goals.length; goal++)
                {
                    if (goals[goal])
                    {
                        result[cell] = Math.min(result[cell], costs[goal]);
                    }
                }
            }
        }
        return result;
    }

    /**
     * Returns the passable goal cells of the sources, by the reference of the areas.
     *
     * @param grid The grid.
     * @param field The field, for its wrap-around.
     * @param sources The sources.
     * @return {@code true} for each passable goal cell.
     */
    private static boolean[] goals(CostGrid grid, CostField field, List<GoalArea> sources)
    {
        final int width = grid.getWidth();
        final boolean[] result = new boolean[width * grid.getHeight()];
        for (final GoalArea area : sources)
        {
            final boolean[] goals = AreaReference.goals(area, width, grid.getHeight(), field.isWrapX(), field.isWrapY());
            for (int cell = 0; cell < result.length; cell++)
            {
                result[cell] |= goals[cell] && grid.isPassable(cell % width, cell / width);
            }
        }
        return result;
    }

    /**
     * Every cell of fields of one to four sources on seeded random grids has the cost Dijkstra's algorithm finds to the
     * nearest goal cell, and a next cell one legal move away on a cheapest path; the same call gives the same field;
     * the destinations of each source come in the order of a brute-force reference.
     */
    @Test
    void testRandomAgainstReference()
    {
        final RandomSource random = new RandomSource(0xF1E1DL);
        int reached = 0;
        int unreached = 0;
        for (int grids = 0; grids < 200; grids++)
        {
            final RandomCostGrid grid = new RandomCostGrid(random, 1 + random.nextInt(12), 1 + random.nextInt(12));
            final GridMoves moves = random.nextBoolean() ? GridMoves.FOUR : GridMoves.EIGHT;
            final CostField field = new CostField(grid.getWidth(), grid.getHeight(), moves, 4);
            field.setWrap(random.nextBoolean(), random.nextBoolean());
            final List<GoalArea> sources = new ArrayList<>();
            final int count = 1 + random.nextInt(4);
            for (int i = 0; i < count; i++)
            {
                final GoalArea area = GridAreaSearchTest.randomArea(random, grid.getWidth(), grid.getHeight());
                sources.add(area);
                field.addSource(area);
            }
            field.compute(grid);
            final double[] reference = reference(grid, field, sources);
            for (final double cost : reference)
            {
                if (cost < INFINITE)
                {
                    reached++;
                }
                else
                {
                    unreached++;
                }
            }
            assertField(grid, field, sources, reference);
            assertSame(grid, field);
            for (final GoalArea area : sources)
            {
                assertDestinations(grid, field, area, 1 + random.nextInt(grid.getWidth() * grid.getHeight() + 3));
            }
        }
        final int reachedCount = reached;
        final int unreachedCount = unreached;
        assertTrue(reached > 5000, () -> "Too few reached: " + reachedCount);
        assertTrue(unreached > 1000, () -> "Too few not reached: " + unreachedCount);
    }

    /**
     * Checks every cell of a computed field against the reference.
     *
     * @param grid The grid.
     * @param field The field computed.
     * @param sources The sources.
     * @param reference The cost of each cell by the reference.
     */
    private static void assertField(CostGrid grid, CostField field, List<GoalArea> sources, double[] reference)
    {
        final int width = grid.getWidth();
        final boolean[] goals = goals(grid, field, sources);
        for (int cell = 0; cell < reference.length; cell++)
        {
            final int x = cell % width;
            final int y = cell / width;
            final int next = field.getNext(x, y);
            if (goals[cell])
            {
                assertTrue(field.isReached(x, y));
                assertEquals(0.0, field.getCost(x, y), 0.0);
                assertEquals(CostField.NONE, next);
            }
            else if (reference[cell] < INFINITE)
            {
                assertTrue(field.isReached(x, y));
                assertEquals(reference[cell], field.getCost(x, y), EPSILON, () -> "Cell " + x + ", " + y);
                assertTrue(next >= 0, () -> "No next cell: " + x + ", " + y);
                final double factor = factor(grid, field, y * width + x, next);
                assertFalse(Double.isNaN(factor), () -> "Next cell not one move away: " + x + ", " + y + " to " + next);
                final double through = factor * grid.getCost(next % width, next / width) + reference[next];
                assertEquals(reference[cell], through, EPSILON, () -> "Next cell off a cheapest path: " + x + ", " + y);
            }
            else
            {
                assertFalse(field.isReached(x, y));
                assertEquals(INFINITE, field.getCost(x, y), 0.0);
                assertEquals(CostField.NONE, next);
            }
        }
    }

    /**
     * Checks that the same call on a new field and on the same field gives the same costs and next cells.
     *
     * @param grid The grid.
     * @param field The field computed.
     */
    private static void assertSame(CostGrid grid, CostField field)
    {
        final int width = grid.getWidth();
        final int height = grid.getHeight();
        final double[] costs = new double[width * height];
        final int[] nexts = new int[width * height];
        for (int cell = 0; cell < costs.length; cell++)
        {
            costs[cell] = field.getCost(cell % width, cell / width);
            nexts[cell] = field.getNext(cell % width, cell / width);
        }
        final CostField other = new CostField(width, height, field.getMoves(), field.getMaxSources());
        other.setWrap(field.isWrapX(), field.isWrapY());
        field.compute(grid);
        for (int cell = 0; cell < costs.length; cell++)
        {
            assertEquals(costs[cell], field.getCost(cell % width, cell / width), 0.0);
            assertEquals(nexts[cell], field.getNext(cell % width, cell / width));
        }
    }

    /**
     * Checks the destinations nearest a source: the cells of the whole field of that source sorted by cost then index,
     * and the reference costs in the same order within the tolerance; the field then reads the destinations only.
     *
     * @param grid The grid.
     * @param field The field.
     * @param area The source.
     * @param limit The limit.
     */
    private static void assertDestinations(CostGrid grid, CostField field, GoalArea area, int limit)
    {
        final int width = grid.getWidth();
        final int size = width * grid.getHeight();
        final CostField whole = new CostField(width, grid.getHeight(), field.getMoves(), 1);
        whole.setWrap(field.isWrapX(), field.isWrapY());
        whole.addSource(area);
        whole.compute(grid);
        final double[] reference = reference(grid, field, List.of(area));
        final List<Integer> byField = new ArrayList<>();
        final List<Integer> byReference = new ArrayList<>();
        for (int cell = 0; cell < size; cell++)
        {
            if (whole.isReached(cell % width, cell / width))
            {
                byField.add(Integer.valueOf(cell));
                byReference.add(Integer.valueOf(cell));
            }
        }
        byField.sort((a, b) -> compare(whole.getCost(a.intValue() % width, a.intValue() / width),
                                       whole.getCost(b.intValue() % width, b.intValue() / width),
                                       a.intValue(),
                                       b.intValue()));
        byReference.sort((a, b) -> compare(reference[a.intValue()], reference[b.intValue()], a.intValue(), b.intValue()));

        final int[] cells = new int[limit];
        final int count = field.computeNearest(grid, area, limit, cells);

        assertEquals(Math.min(limit, byField.size()), count);
        for (int i = 0; i < count; i++)
        {
            final int cell = cells[i];
            assertEquals(byField.get(i).intValue(), cell);
            assertEquals(reference[byReference.get(i).intValue()], reference[cell], EPSILON);
            assertEquals(whole.getCost(cell % width, cell / width), field.getCost(cell % width, cell / width), 0.0);
        }
        int read = 0;
        for (int cell = 0; cell < size; cell++)
        {
            if (field.isReached(cell % width, cell / width))
            {
                read++;
            }
        }
        assertEquals(count, read);
    }

    /**
     * Compares two cells by cost, then by index.
     *
     * @param costA The cost of the first cell.
     * @param costB The cost of the second cell.
     * @param a The first cell.
     * @param b The second cell.
     * @return The order.
     */
    private static int compare(double costA, double costB, int a, int b)
    {
        final int order = Double.compare(costA, costB);
        return order == 0 ? Integer.compare(a, b) : order;
    }

    /**
     * Two town halls reached beside: each cell goes to the nearer one along its next cells, the halls themselves not
     * reached.
     */
    @Test
    void testTwoSources()
    {
        final CostTextGrid grid = new CostTextGrid("..........", ".##....##.", ".##....##.", "..........");
        final CostField field = new CostField(10, 4, GridMoves.FOUR, 2);
        field.addSource(new GoalArea(1, 1, 2, 2, GoalReach.BESIDE));
        field.addSource(new GoalArea(7, 1, 2, 2, GoalReach.BESIDE));
        assertEquals(2, field.getSourceCount());
        field.compute(grid);

        assertFalse(field.isReached(1, 1));
        assertEquals(0.0, field.getCost(0, 0), 0.0);
        assertEquals(0.0, field.getCost(3, 2), 0.0);
        assertEquals(0.0, field.getCost(6, 1), 0.0);
        assertEquals(1.0, field.getCost(4, 1), 0.0);
        assertEquals(1.0, field.getCost(5, 1), 0.0);
        assertEquals(3 * 10 + 3, field.getNext(4, 3));
        assertEquals(1 * 10 + 6, field.getNext(5, 1));
        assertEquals(1 * 10 + 3, field.getNext(4, 1));
    }

    /**
     * The next cell on equal costs is the neighbour closed first: the lower cost, then the lower index.
     */
    @Test
    void testNextOnTie()
    {
        final CostTextGrid grid = new CostTextGrid("...", "...", "...");
        final CostField field = new CostField(3, 3, GridMoves.FOUR, 1);
        field.addSource(new GoalArea(0, 0, 1, 1, GoalReach.INSIDE));
        field.compute(grid);

        assertEquals(2.0, field.getCost(1, 1), 0.0);
        assertEquals(1, field.getNext(1, 1));
        assertEquals(4.0, field.getCost(2, 2), 0.0);
        assertEquals(5, field.getNext(2, 2));
        assertEquals(1, field.getNext(1, 2) / 3);
    }

    /**
     * The costs entered are those of the cells toward the goal: the goal cell included, the cell itself excluded, a
     * diagonal move costing the square root of two times as much, never cutting a corner.
     */
    @Test
    void testCostsEntered()
    {
        final CostTextGrid grid = new CostTextGrid("39#", "9..", "...");
        final CostField field = new CostField(3, 3, GridMoves.EIGHT, 1);
        field.addSource(new GoalArea(0, 0, 1, 1, GoalReach.INSIDE));
        field.compute(grid);

        assertEquals(3.0, field.getCost(1, 0), 0.0);
        assertEquals(0, field.getNext(1, 0));
        assertEquals(3.0 * SQRT2, field.getCost(1, 1), 0.0);
        assertEquals(0, field.getNext(1, 1));
        assertEquals(3.0, field.getCost(0, 1), 0.0);
        assertEquals(1 * 3 + 1, field.getNext(2, 1));
        assertEquals(3.0 * SQRT2 + 1.0, field.getCost(2, 1), 0.0);
    }

    /**
     * A move off an edge reaches the opposite edge only on an axis that wraps.
     */
    @Test
    void testWrap()
    {
        final CostTextGrid grid = new CostTextGrid("......");
        final CostField field = new CostField(6, 1, GridMoves.FOUR, 1);
        field.addSource(new GoalArea(0, 0, 1, 1, GoalReach.INSIDE));
        field.compute(grid);
        assertEquals(5.0, field.getCost(5, 0), 0.0);
        assertEquals(4, field.getNext(5, 0));

        field.setWrap(true, false);
        assertTrue(field.isWrapX());
        assertFalse(field.isWrapY());
        field.compute(grid);
        assertEquals(1.0, field.getCost(5, 0), 0.0);
        assertEquals(0, field.getNext(5, 0));
        assertEquals(3.0, field.getCost(3, 0), 0.0);
        assertEquals(2, field.getNext(3, 0));
    }

    /**
     * No source, a source with no passable goal cell, or a cell walled in, leaves the cells not reached; overlapping
     * sources count their cells once; a diagonal move does not cut a corner; clearing the sources keeps the field
     * until the next computation.
     */
    @Test
    void testSourcesEdges()
    {
        final CostTextGrid grid = new CostTextGrid("..#..", "###..", "#....");
        final CostField field = new CostField(5, 3, GridMoves.EIGHT, 3);
        for (int cell = 0; cell < 15; cell++)
        {
            assertFalse(field.isReached(cell % 5, cell / 5));
        }
        field.compute(grid);
        assertFalse(field.isReached(3, 0));

        field.addSource(new GoalArea(0, 1, 3, 1, GoalReach.INSIDE));
        field.compute(grid);
        assertFalse(field.isReached(4, 2));

        field.addSource(new GoalArea(3, 0, 2, 2, GoalReach.INSIDE));
        field.addSource(new GoalArea(4, 0, 1, 3, GoalReach.INSIDE));
        final GoalArea extra = new GoalArea(0, 0, 1, 1, GoalReach.INSIDE);
        assertThrows(IllegalStateException.class, () -> field.addSource(extra));
        field.compute(grid);
        assertEquals(0.0, field.getCost(4, 2), 0.0);
        assertEquals(1.0, field.getCost(3, 2), 0.0);
        assertEquals(2.0, field.getCost(2, 2), 0.0);
        assertEquals(2 * 5 + 3, field.getNext(2, 2));
        assertFalse(field.isReached(0, 0));
        assertFalse(field.isReached(2, 0));

        field.clearSources();
        assertEquals(0, field.getSourceCount());
        assertEquals(3, field.getMaxSources());
        assertEquals(1.0, field.getCost(3, 2), 0.0);
        field.compute(grid);
        assertFalse(field.isReached(3, 2));
    }

    /**
     * The destinations of a group: the target first, then by cost and index; fewer when fewer cells are reached; the
     * sources of the field are kept.
     */
    @Test
    void testNearest()
    {
        final CostTextGrid grid = new CostTextGrid(".....", ".....", "#####", "...#.");
        final CostField field = new CostField(5, 4, GridMoves.FOUR, 1);
        field.addSource(new GoalArea(4, 3, 1, 1, GoalReach.INSIDE));
        final int[] cells = new int[30];

        assertEquals(5, field.computeNearest(grid, new GoalArea(2, 0, 1, 1, GoalReach.INSIDE), 5, cells));
        assertArrayEquals(new int[]
        {
            2, 1, 3, 7, 0
        }, Arrays.copyOf(cells, 5));
        assertEquals(1, field.getSourceCount());
        assertFalse(field.isReached(4, 0));
        assertEquals(1.0, field.getCost(1, 0), 0.0);

        assertEquals(10, field.computeNearest(grid, new GoalArea(2, 0, 1, 1, GoalReach.INSIDE), 30, cells));
        assertEquals(3, field.computeNearest(grid, new GoalArea(1, 3, 1, 1, GoalReach.INSIDE), 30, cells));
        assertArrayEquals(new int[]
        {
            16, 15, 17
        }, Arrays.copyOf(cells, 3));
        assertEquals(0, field.computeNearest(grid, new GoalArea(0, 2, 2, 1, GoalReach.INSIDE), 30, cells));
        assertEquals(1, field.computeNearest(grid, new GoalArea(4, 3, 1, 1, GoalReach.INSIDE), 1, cells));
        assertEquals(19, cells[0]);
    }

    /**
     * A refused cost throws, naming the cell, and leaves every cell not reached.
     */
    @Test
    void testInvalidCost()
    {
        final RandomCostGrid grid = new RandomCostGrid(new RandomSource(1L), 4, 1);
        for (int x = 0; x < 4; x++)
        {
            grid.set(x, 0, false, 1.0);
        }
        final CostField field = new CostField(4, 1, GridMoves.FOUR, 1);
        field.addSource(new GoalArea(0, 0, 1, 1, GoalReach.INSIDE));
        field.compute(grid);
        assertTrue(field.isReached(3, 0));

        grid.set(2, 0, false, Double.NaN);
        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> field.compute(grid));
        assertTrue(error.getMessage().contains("2, 0"), error::getMessage);
        assertFalse(field.isReached(0, 0));
        assertFalse(field.isReached(1, 0));

        grid.set(2, 0, false, 0.5);
        final int[] cells = new int[4];
        final GoalArea area = new GoalArea(0, 0, 1, 1, GoalReach.INSIDE);
        assertThrows(IllegalArgumentException.class, () -> field.computeNearest(grid, area, 4, cells));
        assertFalse(field.isReached(0, 0));
        assertEquals(2, field.computeNearest(grid, area, 2, cells));
        assertEquals(3, field.computeNearest(grid, area, 3, cells));
    }

    /**
     * The counter of the computations restarts on overflow without reading an old field as reached.
     */
    @Test
    void testGenerationOverflow()
    {
        final CostTextGrid grid = new CostTextGrid("...");
        final CostField field = new CostField(3, 1, GridMoves.FOUR, 1);
        field.addSource(new GoalArea(0, 0, 1, 1, GoalReach.INSIDE));
        field.compute(grid);
        field.setGeneration(Integer.MAX_VALUE);
        final int[] cells = new int[1];
        assertEquals(1, field.computeNearest(grid, new GoalArea(2, 0, 1, 1, GoalReach.INSIDE), 1, cells));
        assertTrue(field.isReached(2, 0));
        assertFalse(field.isReached(0, 0));
        assertFalse(field.isReached(1, 0));
    }

    /**
     * The arguments a new field refuses, and the values it keeps.
     */
    @Test
    void testCreationRefusals()
    {
        assertThrows(IllegalArgumentException.class, () -> new CostField(0, 1, GridMoves.FOUR, 1));
        assertThrows(IllegalArgumentException.class, () -> new CostField(1, 0, GridMoves.FOUR, 1));
        assertThrows(IllegalArgumentException.class, () -> new CostField(65_536, 65_536, GridMoves.FOUR, 1));
        assertThrows(IllegalArgumentException.class, () -> new CostField(1, 1, null, 1));
        assertThrows(IllegalArgumentException.class, () -> new CostField(1, 1, GridMoves.FOUR, 0));

        final CostField field = new CostField(3, 2, GridMoves.EIGHT, 1);
        assertEquals(3, field.getWidth());
        assertEquals(2, field.getHeight());
        assertEquals(GridMoves.EIGHT, field.getMoves());
    }

    /**
     * The sources, the grids and the destinations a field refuses.
     */
    @Test
    void testRefusals()
    {
        final CostField field = new CostField(3, 2, GridMoves.EIGHT, 1);
        final CostTextGrid grid = new CostTextGrid("...", "...");
        final CostTextGrid other = new CostTextGrid("..", "..");
        final CostTextGrid taller = new CostTextGrid("...", "...", "...");
        final GoalArea area = new GoalArea(0, 0, 1, 1, GoalReach.INSIDE);
        final GoalArea outside = new GoalArea(2, 1, 2, 1, GoalReach.INSIDE);
        final GoalArea below = new GoalArea(0, -1, 1, 1, GoalReach.INSIDE);
        final int[] cells = new int[2];

        assertThrows(IllegalArgumentException.class, () -> field.addSource(null));
        assertThrows(IllegalArgumentException.class, () -> field.addSource(outside));
        assertThrows(IllegalArgumentException.class, () -> field.addSource(below));
        assertEquals(0, field.getSourceCount());
        assertThrows(IllegalArgumentException.class, () -> field.compute(null));
        assertThrows(IllegalArgumentException.class, () -> field.compute(other));
        assertThrows(IllegalArgumentException.class, () -> field.compute(taller));
        assertThrows(IllegalArgumentException.class, () -> field.computeNearest(null, area, 1, cells));
        assertThrows(IllegalArgumentException.class, () -> field.computeNearest(grid, null, 1, cells));
        assertThrows(IllegalArgumentException.class, () -> field.computeNearest(grid, outside, 1, cells));
        assertThrows(IllegalArgumentException.class, () -> field.computeNearest(grid, area, 0, cells));
        assertThrows(IllegalArgumentException.class, () -> field.computeNearest(grid, area, 3, cells));
        assertThrows(IllegalArgumentException.class, () -> field.computeNearest(grid, area, 1, null));
    }

    /**
     * The cells outside the field.
     */
    @Test
    void testOutsideRefused()
    {
        final CostField field = new CostField(3, 2, GridMoves.EIGHT, 1);
        final int count = field.getWidth() * field.getHeight();

        assertThrows(IndexOutOfBoundsException.class, () -> field.getCost(-1, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> field.getNext(3, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> field.getNext(CostField.NONE));
        assertThrows(IndexOutOfBoundsException.class, () -> field.getNext(count));
        assertThrows(IndexOutOfBoundsException.class, () -> field.isReached(0, -1));
        assertThrows(IndexOutOfBoundsException.class, () -> field.isReached(0, 2));
    }

    /**
     * Fields and destinations allocate nothing.
     */
    @Test
    void testNoAllocation()
    {
        final CostTextGrid grid = new CostTextGrid("..#....", ".##.#3.", "...2..#", "##.#...");
        final CostField four = new CostField(7, 4, GridMoves.FOUR, 2);
        final CostField eight = new CostField(7, 4, GridMoves.EIGHT, 2);
        final GoalArea beside = new GoalArea(4, 1, 2, 2, GoalReach.BESIDE);
        final GoalArea inside = new GoalArea(5, 0, 2, 1, GoalReach.INSIDE);
        final int[] cells = new int[28];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                four.setWrap(i % 2 == 0, i % 3 == 0);
                four.clearSources();
                four.addSource(beside);
                four.addSource(inside);
                four.compute(grid);
                eight.computeNearest(grid, beside, 1 + i % 28, cells);
            }
        }, 1024L);

        assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
    }
}
