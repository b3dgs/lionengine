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
 * Cheapest path between two cells of a grid, by an A* search over the costs of a {@link CostGrid} (REQ-PATH-002,
 * ADR-0230).
 *
 * <p>
 * An object is built for a grid size and its {@link GridMoves}, and owns every array of the search, so that a call
 * allocates nothing and the same object serves every search on grids of that size: about 32 bytes per cell, 2 MiB for
 * 256 by 256 cells. On an axis that wraps around ({@link #setWrap(boolean, boolean)}, off by default) a move off an
 * edge reaches the opposite edge, as in {@link GridDistances}; on the other axis it is not a move.
 * </p>
 *
 * <p>
 * Entering a cell costs {@link CostGrid#getCost(int, int)} by a straight move and {@link #DIAGONAL} times as much by a
 * diagonal one; a diagonal move needs both cells beside it passable (no corner cutting). The cost of a path is the sum
 * over the cells it enters, so the start costs nothing. The heuristic is the Manhattan distance for
 * {@link GridMoves#FOUR} and the octile distance for {@link GridMoves#EIGHT}, each axis distance taken the short way
 * round on an axis that wraps; every cost being at least {@link #MIN_COST}, it never overestimates and the path found
 * is a cheapest one. The cells to expand are ordered by the cost so far plus the heuristic, then by the heuristic,
 * then by the index {@code y * width + x}, lower first, and the neighbours are visited left, right, down, up, then
 * down-left, down-right, up-left, up-right, so the same call gives the same path on every platform. A cell already
 * expanded is expanded again only if a strictly cheaper way to it is found (rounding of the diagonal costs).
 * </p>
 *
 * <p>
 * Runtime thread only; the grid must not change during a call.
 * </p>
 *
 * @since 11.0.0
 */
public final class GridPathFinder
{
    /** The minimum cost of entering a cell. */
    public static final double MIN_COST = 1.0;
    /** The factor of the cost of a diagonal move: the square root of two, {@code 1.4142135623730951}. */
    public static final double DIAGONAL = Math.sqrt(2.0);

    /** What a diagonal step adds to a straight one in the octile distance. */
    private static final double DIAGONAL_EXTRA = DIAGONAL - 1.0;
    /** Value of a coordinate with no cell, of a cell with no parent, and of the heap slot of an expanded cell. */
    private static final int NONE = -1;
    /** The number of straight moves, first in the move order. */
    private static final int STRAIGHT = 4;
    /** The column step of each move, in the visit order. */
    private static final int[] STEP_X =
    {
        -1, 1, 0, 0, -1, 1, -1, 1
    };
    /** The row step of each move, in the visit order. */
    private static final int[] STEP_Y =
    {
        0, 0, -1, 1, -1, -1, 1, 1
    };
    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";
    /** Separator of the two sizes in a message. */
    private static final String BY = " by ";

    /**
     * Returns a coordinate moved off its axis, wrapped when allowed.
     *
     * @param value The coordinate, at most one cell off the axis.
     * @param size The size of the axis.
     * @param wrap {@code true} if a move off an edge reaches the opposite edge.
     * @return The coordinate on the axis, {@link #NONE} if it is off the axis and does not wrap.
     */
    private static int wrapped(int value, int size, boolean wrap)
    {
        final int result;
        if (value >= 0 && value < size)
        {
            result = value;
        }
        else if (wrap)
        {
            result = (value + size) % size;
        }
        else
        {
            result = NONE;
        }
        return result;
    }

    /**
     * Returns the distance between two coordinates on an axis, the short way round if it wraps.
     *
     * @param from The first coordinate.
     * @param to The second coordinate.
     * @param size The size of the axis.
     * @param wrap {@code true} if the axis wraps around.
     * @return The distance, in cells.
     */
    private static int distance(int from, int to, int size, boolean wrap)
    {
        final int direct = Math.abs(to - from);
        final int result;
        if (wrap)
        {
            result = Math.min(direct, size - direct);
        }
        else
        {
            result = direct;
        }
        return result;
    }

    /**
     * Checks the cost of a cell.
     *
     * @param cost The cost read.
     * @param x The column of the cell.
     * @param y The row of the cell.
     * @return The cost.
     * @throws IllegalArgumentException If the cost is under {@link #MIN_COST} or not finite.
     */
    private static double checkCost(double cost, int x, int y)
    {
        if (!Double.isFinite(cost) || cost < MIN_COST)
        {
            throw new IllegalArgumentException("Cost of cell " + x + SEPARATOR + y + " is " + cost
                                               + ", expected a finite value of at least " + MIN_COST);
        }
        return cost;
    }

    /**
     * Tells whether both cells beside a diagonal move are passable.
     *
     * @param grid The grid.
     * @param x The column left.
     * @param y The row left.
     * @param nextX The column entered.
     * @param nextY The row entered.
     * @return {@code true} if the move cuts no corner.
     */
    private static boolean isOpenCorner(CostGrid grid, int x, int y, int nextX, int nextY)
    {
        return grid.isPassable(nextX, y) && grid.isPassable(x, nextY);
    }

    /** Number of columns. */
    private final int width;
    /** Number of rows. */
    private final int height;
    /** The moves. */
    private final GridMoves moves;
    /** The number of moves tried from a cell. */
    private final int directions;
    /** The cost from the start of each reached cell. */
    private final double[] costs;
    /** The heuristic of each reached cell. */
    private final double[] guesses;
    /** The cell each reached cell is entered from, {@link #NONE} for the start. */
    private final int[] parents;
    /** The position of each open cell in the heap, {@link #NONE} once expanded. */
    private final int[] slots;
    /** The generation of the search that last reached each cell. */
    private final int[] seen;
    /** The open cells, a binary heap. */
    private final int[] heap;
    /** The number of open cells. */
    private int count;
    /** The generation of the current search. */
    private int generation;
    /** {@code true} if a move off the left or right edge reaches the opposite one. */
    private boolean wrapX;
    /** {@code true} if a move off the top or bottom edge reaches the opposite one. */
    private boolean wrapY;
    /** The column of the goal of the current search. */
    private int goalX;
    /** The row of the goal of the current search. */
    private int goalY;

    /**
     * Creates the search for a grid size, without wrap-around.
     *
     * @param width The number of columns, positive.
     * @param height The number of rows, positive.
     * @param moves The moves (never {@code null}).
     * @throws IllegalArgumentException If a size is not positive, the grid has more cells than an {@code int} counts,
     *             or the moves are {@code null}.
     */
    public GridPathFinder(int width, int height, GridMoves moves)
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
        this.width = width;
        this.height = height;
        this.moves = moves;
        directions = moves == GridMoves.EIGHT ? STEP_X.length : STRAIGHT;
        final int size = width * height;
        costs = new double[size];
        guesses = new double[size];
        parents = new int[size];
        slots = new int[size];
        seen = new int[size];
        heap = new int[size];
    }

    /**
     * Sets the wrap-around of each axis, used by the next searches.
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
     * Finds a cheapest path from a start cell to a goal cell.
     *
     * @param grid The grid, of the size of this search (never {@code null}).
     * @param startX The column of the start.
     * @param startY The row of the start.
     * @param goalX The column of the goal.
     * @param goalY The row of the goal.
     * @param path The path receiving the cells from the start to the goal, both included, with the total cost; its
     *            capacity is at least {@code width * height}. It is emptied when no path exists.
     * @return {@code true} if a path was found, {@code false} if the goal cannot be reached.
     * @throws IllegalArgumentException If an argument is {@code null}, the grid has another size, the path capacity is
     *             under {@code width * height}, the start or the goal is out of the grid or impassable, or a cost read
     *             is under {@link #MIN_COST} or not finite; the path is unchanged.
     */
    public boolean find(CostGrid grid, int startX, int startY, int goalX, int goalY, GridPath path)
    {
        check(grid, path);
        checkCell(grid, startX, startY, "Start");
        checkCell(grid, goalX, goalY, "Goal");
        this.goalX = goalX;
        this.goalY = goalY;
        final boolean found = search(grid, startY * width + startX, goalY * width + goalX);
        if (found)
        {
            write(goalY * width + goalX, path);
        }
        else
        {
            path.clear();
        }
        return found;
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
     * Tells whether a move off the left or right edge reaches the opposite one.
     *
     * @return {@code true} if the columns wrap around.
     */
    public boolean isWrapX()
    {
        return wrapX;
    }

    /**
     * Tells whether a move off the top or bottom edge reaches the opposite one.
     *
     * @return {@code true} if the rows wrap around.
     */
    public boolean isWrapY()
    {
        return wrapY;
    }

    /**
     * Sets the generation of the last search, so that a test reaches the overflow of the counter.
     *
     * @param value The generation.
     */
    void setGeneration(int value)
    {
        generation = value;
    }

    /**
     * Checks the grid and the path.
     *
     * @param grid The grid.
     * @param path The path.
     * @throws IllegalArgumentException If an argument is not valid.
     */
    private void check(CostGrid grid, GridPath path)
    {
        if (grid == null || path == null)
        {
            throw new IllegalArgumentException("Grid and path must not be null");
        }
        if (grid.getWidth() != width || grid.getHeight() != height)
        {
            throw new IllegalArgumentException("Grid is " + grid.getWidth() + BY + grid.getHeight() + ", expected "
                                               + width + BY + height);
        }
        if (path.getCapacity() < width * height)
        {
            throw new IllegalArgumentException("Path holds " + path.getCapacity() + " cells, expected "
                                               + width * height);
        }
    }

    /**
     * Checks that a cell is in the grid and passable.
     *
     * @param grid The grid.
     * @param x The column.
     * @param y The row.
     * @param name The name of the cell in the message.
     * @throws IllegalArgumentException If the cell is out of the grid or impassable.
     */
    private void checkCell(CostGrid grid, int x, int y, String name)
    {
        final boolean inside = x >= 0 && x < width && y >= 0 && y < height;
        if (!inside || !grid.isPassable(x, y))
        {
            throw new IllegalArgumentException(name + " is out of the grid or impassable: " + x + SEPARATOR + y);
        }
    }

    /**
     * Searches from the start until the goal is expanded or no cell is left.
     *
     * @param grid The grid.
     * @param start The start cell, as {@code y * width + x}.
     * @param goal The goal cell, as {@code y * width + x}.
     * @return {@code true} if the goal was reached.
     */
    private boolean search(CostGrid grid, int start, int goal)
    {
        nextGeneration();
        count = 0;
        open(start, NONE, start % width, start / width, 0.0);
        boolean found = false;
        while (!found && count > 0)
        {
            final int cell = pop();
            if (cell == goal)
            {
                found = true;
            }
            else
            {
                expand(grid, cell);
            }
        }
        return found;
    }

    /**
     * Starts a new generation, clearing the marks of the reached cells when the counter overflows.
     */
    private void nextGeneration()
    {
        if (generation == Integer.MAX_VALUE)
        {
            Arrays.fill(seen, 0);
            generation = 0;
        }
        generation++;
    }

    /**
     * Tries every move from an expanded cell.
     *
     * @param grid The grid.
     * @param cell The expanded cell.
     */
    private void expand(CostGrid grid, int cell)
    {
        final int x = cell % width;
        final int y = cell / width;
        for (int i = 0; i < directions; i++)
        {
            final int nextX = wrapped(x + STEP_X[i], width, wrapX);
            final int nextY = wrapped(y + STEP_Y[i], height, wrapY);
            final boolean straight = i < STRAIGHT;
            if (nextX != NONE && nextY != NONE && (straight || isOpenCorner(grid, x, y, nextX, nextY)))
            {
                relax(grid, cell, nextX, nextY, straight ? MIN_COST : DIAGONAL);
            }
        }
    }

    /**
     * Reaches a neighbour if it is passable, keeping the cheaper way to it. A cell already reached is passable and its
     * cost was checked; it is read again only if the move could lower its cost even at the minimum cost.
     *
     * @param grid The grid.
     * @param from The cell left.
     * @param x The column entered.
     * @param y The row entered.
     * @param factor The factor of the cost of the move.
     */
    private void relax(CostGrid grid, int from, int x, int y, double factor)
    {
        final int cell = y * width + x;
        if (seen[cell] != generation)
        {
            if (grid.isPassable(x, y))
            {
                open(cell, from, x, y, costs[from] + checkCost(grid.getCost(x, y), x, y) * factor);
            }
        }
        else if (costs[from] + factor * MIN_COST < costs[cell])
        {
            lower(cell, from, costs[from] + checkCost(grid.getCost(x, y), x, y) * factor);
        }
    }

    /**
     * Opens a cell reached for the first time.
     *
     * @param cell The cell.
     * @param from The cell left.
     * @param x The column of the cell.
     * @param y The row of the cell.
     * @param total The cost from the start through the cell left.
     */
    private void open(int cell, int from, int x, int y, double total)
    {
        seen[cell] = generation;
        guesses[cell] = guess(x, y);
        costs[cell] = total;
        parents[cell] = from;
        push(cell);
    }

    /**
     * Keeps a strictly cheaper way to a cell already reached.
     *
     * @param cell The cell.
     * @param from The cell left.
     * @param total The cost from the start through the cell left.
     */
    private void lower(int cell, int from, double total)
    {
        if (total < costs[cell])
        {
            costs[cell] = total;
            parents[cell] = from;
            improve(cell);
        }
    }

    /**
     * Moves a cell whose cost decreased up the heap, or opens it again if it was expanded.
     *
     * @param cell The cell.
     */
    private void improve(int cell)
    {
        if (slots[cell] == NONE)
        {
            push(cell);
        }
        else
        {
            up(slots[cell]);
        }
    }

    /**
     * Returns the heuristic of a cell: the cost of the cheapest path to the goal on an open grid of minimum costs.
     *
     * @param x The column.
     * @param y The row.
     * @return The heuristic.
     */
    private double guess(int x, int y)
    {
        final int dx = distance(x, goalX, width, wrapX);
        final int dy = distance(y, goalY, height, wrapY);
        final double result;
        if (moves == GridMoves.EIGHT)
        {
            result = Math.max(dx, dy) + DIAGONAL_EXTRA * Math.min(dx, dy);
        }
        else
        {
            result = (double) dx + dy;
        }
        return result;
    }

    /**
     * Writes the path from the start to a reached goal.
     *
     * @param goal The goal cell.
     * @param path The path receiving the cells.
     */
    private void write(int goal, GridPath path)
    {
        int length = 0;
        for (int cell = goal; cell != NONE; cell = parents[cell])
        {
            length++;
        }
        path.begin(length, costs[goal]);
        int index = length - 1;
        for (int cell = goal; cell != NONE; cell = parents[cell])
        {
            path.setCell(index, cell % width, cell / width);
            index--;
        }
    }

    /**
     * Tells whether a cell is expanded before another.
     *
     * @param a The first cell.
     * @param b The second cell.
     * @return {@code true} if the first cell comes first.
     */
    private boolean isBefore(int a, int b)
    {
        int order = Double.compare(costs[a] + guesses[a], costs[b] + guesses[b]);
        if (order == 0)
        {
            order = Double.compare(guesses[a], guesses[b]);
        }
        if (order == 0)
        {
            order = Integer.compare(a, b);
        }
        return order < 0;
    }

    /**
     * Adds a cell to the heap.
     *
     * @param cell The cell.
     */
    private void push(int cell)
    {
        heap[count] = cell;
        slots[cell] = count;
        count++;
        up(count - 1);
    }

    /**
     * Removes the first cell of the heap and marks it expanded.
     *
     * @return The first cell.
     */
    private int pop()
    {
        final int first = heap[0];
        count--;
        if (count > 0)
        {
            place(heap[count], 0);
            down(0);
        }
        slots[first] = NONE;
        return first;
    }

    /**
     * Moves the cell of a slot up the heap until its parent comes before it.
     *
     * @param slot The slot.
     */
    private void up(int slot)
    {
        int child = slot;
        while (child > 0 && isBefore(heap[child], heap[(child - 1) / 2]))
        {
            final int parent = (child - 1) / 2;
            swap(child, parent);
            child = parent;
        }
    }

    /**
     * Moves the cell of a slot down the heap until it comes before its children.
     *
     * @param slot The slot.
     */
    private void down(int slot)
    {
        int parent = slot;
        int first = firstOf(parent);
        while (first != parent)
        {
            swap(parent, first);
            parent = first;
            first = firstOf(parent);
        }
    }

    /**
     * Returns the slot whose cell comes first among a slot and its children.
     *
     * @param slot The slot.
     * @return The slot coming first.
     */
    private int firstOf(int slot)
    {
        final int left = 2 * slot + 1;
        final int right = left + 1;
        int first = slot;
        if (left < count && isBefore(heap[left], heap[first]))
        {
            first = left;
        }
        if (right < count && isBefore(heap[right], heap[first]))
        {
            first = right;
        }
        return first;
    }

    /**
     * Swaps the cells of two slots.
     *
     * @param a The first slot.
     * @param b The second slot.
     */
    private void swap(int a, int b)
    {
        final int cell = heap[a];
        place(heap[b], a);
        place(cell, b);
    }

    /**
     * Puts a cell in a slot.
     *
     * @param cell The cell.
     * @param slot The slot.
     */
    private void place(int cell, int slot)
    {
        heap[slot] = cell;
        slots[cell] = slot;
    }
}
