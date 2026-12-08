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

import java.util.Arrays;

/**
 * The cost of a cheapest path from every cell of a grid to the nearest of one or more goal areas, and the next cell
 * along it, over the costs of a {@link CostGrid} (REQ-PATH-004, REQ-PATH-005, ADR-0272, ADR-0278).
 *
 * <p>
 * An object is built for a grid size, its {@link GridMoves} and the most sources it holds, and owns every array of the
 * computation, so that a call allocates nothing: about 24 bytes per cell, 1.5 MiB for 256 by 256 cells. On an axis that
 * wraps around ({@link #setWrap(boolean, boolean)}, off by default) a move off an edge reaches the opposite edge, as in
 * {@link GridPathFinder}; on the other axis it is not a move.
 * </p>
 *
 * <p>
 * The sources are {@link GoalArea}s ({@link #addSource(GoalArea)}): their goal cells are the passable cells of the
 * rectangle reached {@link GoalReach#INSIDE}, or of the ring around it reached {@link GoalReach#BESIDE}, as for the
 * search toward an area; an impassable cell is never a goal, so a source with no passable goal cell adds nothing.
 * {@link #compute(CostGrid)} gives each goal cell a cost of {@code 0} and every other cell the cost of a cheapest path
 * from it to a goal cell of any source, counted as {@link GridPathFinder} counts it: the sum over the cells entered,
 * the goal cell included, each costing {@link CostGrid#getCost(int, int)} by a straight move and
 * {@link GridPathFinder#DIAGONAL} times as much by a diagonal one, a diagonal move needing both cells beside it
 * passable (no corner cutting). Each reached cell also gets its next cell along that path; a cell that reaches no
 * goal cell has an infinite cost and no next cell, as every cell before the first computation.
 * </p>
 *
 * <p>
 * The computation is a search from all the goal cells at once (Dijkstra's algorithm): the cells to close are ordered
 * by their cost, then by their index {@code y * width + x}, lower first, and the neighbours of a closed cell are
 * visited left, right, down, up, then down-left, down-right, up-left, up-right, as in {@link GridPathFinder}. A cell
 * keeps the first way that gives it its final cost, only a strictly cheaper way replacing it, so its next cell is the
 * neighbour closed first among those giving that cost. The same grid and sources give the same field on every
 * platform. {@link #computeNearest(CostGrid, GoalArea, int, int[])} runs the same search from one area and stops after
 * a number of cells closed: the destinations of a group around a target, nearest first.
 * </p>
 *
 * <p>
 * Runtime thread only; the grid must not change during a call.
 * </p>
 *
 * @since 11.0.0
 */
public final class CostField
{
    /** The next cell of a goal cell or of a cell not reached. */
    public static final int NONE = -1;

    /** Separator of two values in a message. */
    private static final String SEPARATOR = GridPathFinder.SEPARATOR;
    /** Separator of the two sizes in a message. */
    private static final String BY = GridPathFinder.BY;
    /** End of the message of a count under one. */
    private static final String AT_LEAST_ONE = ", expected at least 1";

    /** Number of columns. */
    private final int width;
    /** Number of rows. */
    private final int height;
    /** The moves. */
    private final GridMoves moves;
    /** The number of moves tried from a cell. */
    private final int directions;
    /** The sources, the first {@link #sourceCount} ones set. */
    private final GoalArea[] sources;
    /** The goal cells of the source being added to the search. */
    private final GoalBounds goal;
    /** The cost to the nearest goal cell of each reached cell. */
    private final double[] costs;
    /** The next cell of each reached cell, {@link #NONE} for a goal cell. */
    private final int[] nexts;
    /** The generation of the computation that last reached each cell. */
    private final int[] seen;
    /** The open cells. */
    private final OpenCells openCells;
    /** The number of sources. */
    private int sourceCount;
    /** The generation of the last computation. */
    private int generation;
    /** {@code true} if a move off the left or right edge reaches the opposite one, for the next computations. */
    private boolean wrapX;
    /** {@code true} if a move off the top or bottom edge reaches the opposite one, for the next computations. */
    private boolean wrapY;

    /**
     * Creates the field for a grid size, without wrap-around, without source and without any cell reached.
     *
     * @param width The number of columns, positive.
     * @param height The number of rows, positive.
     * @param moves The moves (never {@code null}).
     * @param maxSources The most sources the field holds, positive.
     * @throws IllegalArgumentException If a size is not positive, the grid has more cells than an {@code int} counts,
     *             the moves are {@code null} or the most sources is not positive.
     */
    public CostField(int width, int height, GridMoves moves, int maxSources)
    {
        super();

        if (width <= 0 || height <= 0 || (long) width * height > Integer.MAX_VALUE)
        {
            throw new IllegalArgumentException("Invalid grid size: " + width + BY + height);
        }
        if (moves == null)
        {
            throw new IllegalArgumentException("Moves must not be null");
        }
        if (maxSources < 1)
        {
            throw new IllegalArgumentException("Invalid most sources: " + maxSources + AT_LEAST_ONE);
        }
        this.width = width;
        this.height = height;
        this.moves = moves;
        directions = moves == GridMoves.EIGHT ? GridPathFinder.STEP_X.length : GridPathFinder.STRAIGHT;
        sources = new GoalArea[maxSources];
        goal = new GoalBounds(width, height, moves);
        final int size = width * height;
        costs = new double[size];
        nexts = new int[size];
        seen = new int[size];
        openCells = new OpenCells(size);
        generation = 1;
    }

    /**
     * Sets the wrap-around of each axis, used by the next computations.
     *
     * @param wrapX {@code true} if a move off the left or right edge reaches the opposite one.
     * @param wrapY {@code true} if a move off the top or bottom edge reaches the opposite one.
     */
    public void setWrap(boolean wrapX, boolean wrapY)
    {
        this.wrapX = wrapX;
        this.wrapY = wrapY;
    }

    /**
     * Adds a source, used by the next computations of {@link #compute(CostGrid)}.
     *
     * @param area The goal area, inside the grid (never {@code null}); two sources may overlap.
     * @throws IllegalArgumentException If the area is {@code null} or not inside the grid.
     * @throws IllegalStateException If the field already holds {@link #getMaxSources()} sources.
     */
    public void addSource(GoalArea area)
    {
        GridPathFinder.checkArea(area, width, height);
        if (sourceCount == sources.length)
        {
            throw new IllegalStateException("The field already holds " + sources.length + " sources");
        }
        sources[sourceCount] = area;
        sourceCount++;
    }

    /**
     * Removes every source; the field computed is kept until the next computation.
     */
    public void clearSources()
    {
        Arrays.fill(sources, 0, sourceCount, null);
        sourceCount = 0;
    }

    /**
     * Computes the whole field from the sources, in one call: the cost and the next cell of every cell reached. No
     * source, or none with a passable goal cell, leaves every cell not reached.
     *
     * @param grid The grid, of the size of this field (never {@code null}).
     * @throws IllegalArgumentException If the grid is {@code null} or has another size, and nothing changed; or if a
     *             cost read is under {@link GridPathFinder#MIN_COST} or not finite (the message names the cell), every
     *             cell being then not reached.
     */
    public void compute(CostGrid grid)
    {
        checkGrid(grid);
        begin();
        for (int i = 0; i < sourceCount; i++)
        {
            addGoals(grid, sources[i]);
        }
        close(grid, Integer.MAX_VALUE, null);
    }

    /**
     * Computes the field from one area, without its sources, until {@code limit} cells are closed, and writes them in
     * the order they were closed: by their cost from the area, then by their index, the goal cells first. They are the
     * {@code limit} passable cells nearest the area, the destinations of a group of units around a target; fewer when
     * fewer are reached. The field then reads as reached the cells written only. The sources are kept.
     *
     * @param grid The grid, of the size of this field (never {@code null}).
     * @param area The goal area, inside the grid (never {@code null}).
     * @param limit The most cells closed, at least {@code 1}.
     * @param cells The array receiving the cells closed, as {@code y * width + x}, from its index {@code 0}; its length
     *            is at least {@code limit} (never {@code null}).
     * @return The number of cells written, from {@code 0} (no passable goal cell) to {@code limit}.
     * @throws IllegalArgumentException If an argument is {@code null}, the grid has another size, the area is not
     *             inside the grid, the limit is under {@code 1} or the array is shorter than the limit, and nothing
     *             changed; or if a cost read is under {@link GridPathFinder#MIN_COST} or not finite (the message names
     *             the cell), every cell being then not reached and the array written in part.
     */
    public int computeNearest(CostGrid grid, GoalArea area, int limit, int[] cells)
    {
        checkGrid(grid);
        GridPathFinder.checkArea(area, width, height);
        if (limit < 1)
        {
            throw new IllegalArgumentException("Invalid limit: " + limit + AT_LEAST_ONE);
        }
        if (cells == null || cells.length < limit)
        {
            throw new IllegalArgumentException("Cells must hold at least " + limit + " cells");
        }
        begin();
        addGoals(grid, area);
        return close(grid, limit, cells);
    }

    /**
     * Tells whether a cell was reached by the last computation.
     *
     * @param x The column, in {@code [0, width)}.
     * @param y The row, in {@code [0, height)}.
     * @return {@code true} if the cell has a finite cost.
     * @throws IllegalArgumentException If the cell is out of the grid.
     */
    public boolean isReached(int x, int y)
    {
        return isReached(index(x, y));
    }

    /**
     * Returns the cost of a cheapest path from a cell to the nearest goal cell.
     *
     * @param x The column, in {@code [0, width)}.
     * @param y The row, in {@code [0, height)}.
     * @return The cost, {@code 0} on a goal cell, {@link Double#POSITIVE_INFINITY} if the cell was not reached.
     * @throws IllegalArgumentException If the cell is out of the grid.
     */
    public double getCost(int x, int y)
    {
        final int cell = index(x, y);
        final double result;
        if (isReached(cell))
        {
            result = costs[cell];
        }
        else
        {
            result = Double.POSITIVE_INFINITY;
        }
        return result;
    }

    /**
     * Returns the next cell of a cell along its cheapest path to the nearest goal cell: one move away, passable.
     *
     * @param x The column, in {@code [0, width)}.
     * @param y The row, in {@code [0, height)}.
     * @return The next cell, as {@code y * width + x}, {@link #NONE} on a goal cell or a cell not reached.
     * @throws IllegalArgumentException If the cell is out of the grid.
     */
    public int getNext(int x, int y)
    {
        final int cell = index(x, y);
        final int result;
        if (isReached(cell))
        {
            result = nexts[cell];
        }
        else
        {
            result = NONE;
        }
        return result;
    }

    /**
     * Returns the number of sources.
     *
     * @return The number of sources, from {@code 0} to {@link #getMaxSources()}.
     */
    public int getSourceCount()
    {
        return sourceCount;
    }

    /**
     * Returns the most sources the field holds.
     *
     * @return The most sources, positive.
     */
    public int getMaxSources()
    {
        return sources.length;
    }

    /**
     * Returns the number of columns.
     *
     * @return The width in cells.
     */
    public int getWidth()
    {
        return width;
    }

    /**
     * Returns the number of rows.
     *
     * @return The height in cells.
     */
    public int getHeight()
    {
        return height;
    }

    /**
     * Returns the moves.
     *
     * @return The moves.
     */
    public GridMoves getMoves()
    {
        return moves;
    }

    /**
     * Tells whether a move off the left or right edge reaches the opposite one, in the next computations.
     *
     * @return {@code true} if the columns wrap around.
     */
    public boolean isWrapX()
    {
        return wrapX;
    }

    /**
     * Tells whether a move off the top or bottom edge reaches the opposite one, in the next computations.
     *
     * @return {@code true} if the rows wrap around.
     */
    public boolean isWrapY()
    {
        return wrapY;
    }

    /**
     * Sets the generation of the last computation, so that a test reaches the overflow of the counter.
     *
     * @param value The generation, positive.
     */
    void setGeneration(int value)
    {
        generation = value;
    }

    /**
     * Checks the grid.
     *
     * @param grid The grid.
     * @throws IllegalArgumentException If the grid is {@code null} or has another size.
     */
    private void checkGrid(CostGrid grid)
    {
        if (grid == null)
        {
            throw new IllegalArgumentException("Grid must not be null");
        }
        if (grid.getWidth() != width || grid.getHeight() != height)
        {
            throw new IllegalArgumentException("Grid is " + grid.getWidth() + BY + grid.getHeight() + ", expected "
                                               + width + BY + height);
        }
    }

    /**
     * Returns the index of a cell.
     *
     * @param x The column.
     * @param y The row.
     * @return The index, {@code y * width + x}.
     * @throws IllegalArgumentException If the cell is out of the grid.
     */
    private int index(int x, int y)
    {
        final boolean inside = x >= 0 && x < width && y >= 0 && y < height;
        if (!inside)
        {
            throw new IllegalArgumentException("Cell is out of the grid: " + x + SEPARATOR + y);
        }
        return y * width + x;
    }

    /**
     * Tells whether a cell was closed by the last computation.
     *
     * @param cell The cell.
     * @return {@code true} if the cell is reached.
     */
    private boolean isReached(int cell)
    {
        return seen[cell] == generation && openCells.isClosed(cell);
    }

    /**
     * Starts a computation: no cell reached, no cell open.
     */
    private void begin()
    {
        if (generation == Integer.MAX_VALUE)
        {
            Arrays.fill(seen, 0);
            generation = 0;
        }
        generation++;
        openCells.clear();
    }

    /**
     * Opens the goal cells of an area not opened yet, at a cost of {@code 0}.
     *
     * @param grid The grid.
     * @param area The area.
     */
    private void addGoals(CostGrid grid, GoalArea area)
    {
        goal.set(area.x(), area.y(), area.width(), area.height(), area.reach(), wrapX, wrapY);
        final int grow = area.reach() == GoalReach.BESIDE ? 1 : 0;
        final int lastX = area.x() + area.width() - 1 + grow;
        final int lastY = area.y() + area.height() - 1 + grow;
        for (int j = area.y() - grow; j <= lastY; j++)
        {
            final int y = GridPathFinder.wrapped(j, height, wrapY);
            for (int i = area.x() - grow; y != GridPathFinder.NONE && i <= lastX; i++)
            {
                final int x = GridPathFinder.wrapped(i, width, wrapX);
                if (x != GridPathFinder.NONE && goal.isGoal(x, y))
                {
                    addGoal(grid, x, y);
                }
            }
        }
    }

    /**
     * Opens a goal cell if it is passable and not opened yet.
     *
     * @param grid The grid.
     * @param x The column.
     * @param y The row.
     */
    private void addGoal(CostGrid grid, int x, int y)
    {
        final int cell = y * width + x;
        if (seen[cell] != generation && grid.isPassable(x, y))
        {
            seen[cell] = generation;
            costs[cell] = 0.0;
            nexts[cell] = NONE;
            openCells.push(cell);
        }
    }

    /**
     * Closes cells until none is left or the limit is reached, expanding each one but the last allowed.
     *
     * @param grid The grid.
     * @param limit The most cells closed.
     * @param cells The array receiving the cells closed, {@code null} if not written.
     * @return The number of cells closed.
     */
    private int close(CostGrid grid, int limit, int[] cells)
    {
        int done = 0;
        while (done < limit && openCells.size() > 0)
        {
            final int cell = openCells.pop();
            if (cells != null)
            {
                cells[done] = cell;
            }
            done++;
            if (done < limit)
            {
                expand(grid, cell);
            }
        }
        return done;
    }

    /**
     * Tries every move into a closed cell from its neighbours, reading the cost of entering it.
     *
     * @param grid The grid.
     * @param cell The closed cell.
     */
    private void expand(CostGrid grid, int cell)
    {
        final int x = cell % width;
        final int y = cell / width;
        final double weight = readCost(grid, x, y);
        final double straight = costs[cell] + weight;
        final double diagonal = costs[cell] + weight * GridPathFinder.DIAGONAL;
        for (int i = 0; i < directions; i++)
        {
            final int nextX = GridPathFinder.wrapped(x + GridPathFinder.STEP_X[i], width, wrapX);
            final int nextY = GridPathFinder.wrapped(y + GridPathFinder.STEP_Y[i], height, wrapY);
            final boolean isStraight = i < GridPathFinder.STRAIGHT;
            final boolean onGrid = nextX != GridPathFinder.NONE && nextY != GridPathFinder.NONE;
            if (onGrid && (isStraight || GridPathFinder.isOpenCorner(grid, x, y, nextX, nextY)))
            {
                relax(grid, cell, nextX, nextY, isStraight ? straight : diagonal);
            }
        }
    }

    /**
     * Reads the cost of entering a cell, leaving every cell not reached if it is refused.
     *
     * @param grid The grid.
     * @param x The column.
     * @param y The row.
     * @return The cost.
     * @throws IllegalArgumentException If the cost is under {@link GridPathFinder#MIN_COST} or not finite.
     */
    private double readCost(CostGrid grid, int x, int y)
    {
        final double cost = grid.getCost(x, y);
        final boolean valid = Double.isFinite(cost) && cost >= GridPathFinder.MIN_COST;
        if (!valid)
        {
            begin();
        }
        return GridPathFinder.checkCost(cost, x, y);
    }

    /**
     * Reaches a neighbour of a closed cell if it is passable, keeping the cheaper way from it. A cell reached for the
     * first time is read from the grid; a closed cell is final.
     *
     * @param grid The grid.
     * @param next The closed cell, the next cell of the neighbour.
     * @param x The column of the neighbour.
     * @param y The row of the neighbour.
     * @param total The cost of the neighbour through the closed cell.
     */
    private void relax(CostGrid grid, int next, int x, int y, double total)
    {
        final int cell = y * width + x;
        if (seen[cell] != generation)
        {
            if (grid.isPassable(x, y))
            {
                seen[cell] = generation;
                costs[cell] = total;
                nexts[cell] = next;
                openCells.push(cell);
            }
        }
        else if (!openCells.isClosed(cell) && total < costs[cell])
        {
            costs[cell] = total;
            nexts[cell] = next;
            openCells.improve(cell);
        }
    }

    /**
     * The open cells of the computation, ordered by their cost, then their index.
     */
    private final class OpenCells extends CellHeap
    {
        /**
         * Creates the open cells.
         *
         * @param size The number of cells.
         */
        OpenCells(int size)
        {
            super(size);
        }

        @Override
        boolean isBefore(int a, int b)
        {
            final int order = Double.compare(costs[a], costs[b]);
            return order < 0 || order == 0 && a < b;
        }
    }
}
