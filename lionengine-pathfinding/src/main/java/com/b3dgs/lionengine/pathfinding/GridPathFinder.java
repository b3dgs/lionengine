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
 * Cheapest path from a cell to a goal cell or to a goal area of a grid, by an A* search over the costs of a
 * {@link CostGrid} (REQ-PATH-002, REQ-PATH-003, ADR-0230, ADR-0272).
 *
 * <p>
 * An object is built for a grid size and its {@link GridMoves}, and owns every array of the search, so that a call
 * allocates nothing and the same object serves every search on grids of that size: about 40 bytes per cell, 2.5 MiB
 * for 256 by 256 cells (ADR-0274). On an axis that wraps around ({@link #setWrap(boolean, boolean)}, off by default) a
 * move off an edge reaches the opposite edge, as in {@link GridDistances}; on the other axis it is not a move.
 * </p>
 *
 * <p>
 * Entering a cell costs {@link CostGrid#getCost(int, int)} by a straight move and {@link #DIAGONAL} times as much by a
 * diagonal one; a diagonal move needs both cells beside it passable (no corner cutting). The cost of a path is the sum
 * over the cells it enters, so the start costs nothing. The heuristic is the Manhattan distance for
 * {@link GridMoves#FOUR} and the octile distance for {@link GridMoves#EIGHT}, to the goal cell, to the rectangle of an
 * area reached inside, or to that rectangle grown by one cell on each side for an area reached beside, each axis
 * distance taken the short way round on an axis that wraps; every cost being at least {@link #MIN_COST}, it never
 * overestimates and the path found is a cheapest one to the nearest goal cell. The cells to expand are ordered by the
 * cost so far plus the heuristic, then by the heuristic, then by the index {@code y * width + x}, lower first, and the
 * neighbours are visited left, right, down, up, then down-left, down-right, up-left, up-right, so the same call gives
 * the same path on every platform. A cell already expanded is expanded again only if a strictly cheaper way to it is
 * found (rounding of the diagonal costs). The search ends when it closes (takes out of the cells to expand) a goal
 * cell.
 * </p>
 *
 * <p>
 * {@link #find(CostGrid, int, int, int, int, GridPath)} searches to one cell in one call.
 * {@link #search(CostGrid, int, int, GoalArea, int, GridPath)} searches toward a {@link GoalArea} with a budget: the
 * most cells a call closes. A call that reaches its budget before the end keeps the search and returns
 * {@link SearchResult#IN_PROGRESS}; {@link #resume()} continues it with the same grid, path and budget, and the path of
 * a search done in parts is the path of the same search in one part, cell for cell. With the closest reachable cell on
 * ({@link #setClosest(boolean)}, off by default), a search that reaches no goal cell gives the path to the closed cell
 * nearest the area by the heuristic, ties by the lower cost so far, then by the lower cell index. One search is in
 * progress at most: starting another, or calling {@code find}, abandons it. The game may change the grid between two
 * parts: a cell reached keeps the passability and the cost it was read with, the cells beside a diagonal move are read
 * at each move, so the path is a cheapest one of the grid as read, and the game checks the next cell as it walks.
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
    /** The budget with no limit: a call closes cells until the search ends. */
    public static final int UNLIMITED = Integer.MAX_VALUE;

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
    /** Name of the start cell in a message. */
    private static final String START = "Start";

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

    /**
     * Checks a budget.
     *
     * @param budget The budget.
     * @throws IllegalArgumentException If the budget is under {@code 1}.
     */
    private static void checkBudget(int budget)
    {
        if (budget < 1)
        {
            throw new IllegalArgumentException("Invalid budget: " + budget + ", expected at least 1");
        }
    }

    /** Number of columns. */
    private final int width;
    /** Number of rows. */
    private final int height;
    /** The moves. */
    private final GridMoves moves;
    /** The number of moves tried from a cell. */
    private final int directions;
    /** The goal of the current search. */
    private final GoalBounds goal;
    /** The cost from the start of each reached cell. */
    private final double[] costs;
    /** The cost of entering each reached cell by a straight move, as read when it was reached. */
    private final double[] weights;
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
    /** {@code true} if a move off the left or right edge reaches the opposite one, for the next searches. */
    private boolean wrapX;
    /** {@code true} if a move off the top or bottom edge reaches the opposite one, for the next searches. */
    private boolean wrapY;
    /** {@code true} if the next searches toward an area give the closest reachable cell. */
    private boolean closest;
    /** The grid of the current search. */
    private CostGrid searchGrid;
    /** The path receiving the result of the current search. */
    private GridPath searchPath;
    /** The budget of each call of the current search. */
    private int searchBudget;
    /** {@code true} if the current search gives the closest reachable cell. */
    private boolean searchClosest;
    /** The closed cell nearest the goal so far, when the current search gives the closest reachable cell. */
    private int best;
    /** {@code true} while a search is in progress, to be resumed. */
    private boolean searching;
    /** The number of cells closed by the last call. */
    private int closed;

    /**
     * Creates the search for a grid size, without wrap-around and without the closest reachable cell.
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
        goal = new GoalBounds(width, height, moves);
        final int size = width * height;
        costs = new double[size];
        weights = new double[size];
        guesses = new double[size];
        parents = new int[size];
        slots = new int[size];
        seen = new int[size];
        heap = new int[size];
    }

    /**
     * Sets the wrap-around of each axis, used by the next searches; a search in progress keeps the wrap-around it
     * started with.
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
     * Sets the closest reachable cell, used by the next searches toward an area; a search in progress keeps the value
     * it started with. {@link #find(CostGrid, int, int, int, int, GridPath)} never uses it.
     *
     * @param closest {@code true} if a search that reaches no goal cell gives the path to the closed cell nearest the
     *            area ({@link SearchResult#PARTIAL}), {@code false} if it gives none ({@link SearchResult#NONE}).
     */
    public void setClosest(boolean closest)
    {
        this.closest = closest;
    }

    /**
     * Finds a cheapest path from a start cell to a goal cell, in one call. A search toward an area in progress is
     * abandoned, unless the call is refused.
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
        checkCell(grid, startX, startY, START);
        checkCell(grid, goalX, goalY, "Goal");
        goal.set(goalX, goalY, 1, 1, GoalReach.INSIDE, wrapX, wrapY);
        begin(grid, path, startY * width + startX, UNLIMITED, false);
        return proceed() == SearchResult.FOUND;
    }

    /**
     * Starts a search of a cheapest path from a start cell toward the nearest goal cell of an area, and runs it until
     * it ends or closes {@code budget} cells. A search in progress is abandoned, unless the call is refused.
     *
     * @param grid The grid, of the size of this search (never {@code null}); kept until the search ends.
     * @param startX The column of the start.
     * @param startY The row of the start.
     * @param area The goal area, inside the grid (never {@code null}).
     * @param budget The most cells each call of the search closes, at least {@code 1}, or {@link #UNLIMITED}.
     * @param path The path receiving, at the end of the search, the cells from the start to the goal cell or to the
     *            closest reachable cell, both included, with the total cost; its capacity is at least
     *            {@code width * height}. Kept until the search ends; unchanged while the search is in progress.
     * @return {@link SearchResult#FOUND}, {@link SearchResult#PARTIAL}, {@link SearchResult#NONE} (the path
     *         emptied), or {@link SearchResult#IN_PROGRESS} when the budget is reached before the end. A start that is
     *         a goal cell gives {@link SearchResult#FOUND}, a path of one cell and a cost of {@code 0}.
     * @throws IllegalArgumentException If an argument is {@code null}, the grid has another size, the path capacity is
     *             under {@code width * height}, the start is out of the grid or impassable, the area is not inside the
     *             grid or the budget is under {@code 1}, and nothing changed; or if a cost read is under
     *             {@link #MIN_COST} or not finite, the search being abandoned and the path unchanged.
     */
    public SearchResult search(CostGrid grid, int startX, int startY, GoalArea area, int budget, GridPath path)
    {
        check(grid, path);
        checkCell(grid, startX, startY, START);
        checkArea(area);
        checkBudget(budget);
        goal.set(area.x(), area.y(), area.width(), area.height(), area.reach(), wrapX, wrapY);
        begin(grid, path, startY * width + startX, budget, closest);
        return proceed();
    }

    /**
     * Continues the search in progress with its grid, path and budget, until it ends or closes the budget again. The
     * cells it reached keep the passability and the costs they were read with.
     *
     * @return The result, as for {@link #search(CostGrid, int, int, GoalArea, int, GridPath)}.
     * @throws IllegalStateException If no search is in progress.
     * @throws IllegalArgumentException If a cost read is under {@link #MIN_COST} or not finite; the search is
     *             abandoned and the path unchanged.
     */
    public SearchResult resume()
    {
        if (!searching)
        {
            throw new IllegalStateException("No search in progress");
        }
        return proceed();
    }

    /**
     * Tells whether a search toward an area is in progress, to be continued by {@link #resume()}.
     *
     * @return {@code true} after a call returned {@link SearchResult#IN_PROGRESS}, until the search ends or is
     *         abandoned.
     */
    public boolean isSearching()
    {
        return searching;
    }

    /**
     * Returns the number of cells closed by the last call of
     * {@link #find(CostGrid, int, int, int, int, GridPath)},
     * {@link #search(CostGrid, int, int, GoalArea, int, GridPath)} or {@link #resume()}, so that a game shares a budget
     * of cells among several searches in a step.
     *
     * @return The number of cells closed, at most the budget of the call; {@code 0} before the first call.
     */
    public int getClosedCount()
    {
        return closed;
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
     * Tells whether a move off the left or right edge reaches the opposite one, in the next searches.
     *
     * @return {@code true} if the columns wrap around.
     */
    public boolean isWrapX()
    {
        return wrapX;
    }

    /**
     * Tells whether a move off the top or bottom edge reaches the opposite one, in the next searches.
     *
     * @return {@code true} if the rows wrap around.
     */
    public boolean isWrapY()
    {
        return wrapY;
    }

    /**
     * Tells whether the next searches toward an area give the closest reachable cell.
     *
     * @return {@code true} if a search that reaches no goal cell gives the path to the closed cell nearest the area.
     */
    public boolean isClosest()
    {
        return closest;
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
     * Checks that an area is inside the grid.
     *
     * @param area The area.
     * @throws IllegalArgumentException If the area is {@code null} or not inside the grid.
     */
    private void checkArea(GoalArea area)
    {
        if (area == null)
        {
            throw new IllegalArgumentException("Area must not be null");
        }
        final boolean corner = area.x() >= 0 && area.y() >= 0;
        if (!corner || area.x() > width - area.width() || area.y() > height - area.height())
        {
            throw new IllegalArgumentException("Area is not inside the grid of " + width + BY + height + ": " + area);
        }
    }

    /**
     * Starts a search from a start cell toward the goal already set, with the wrap-around the goal was set with.
     *
     * @param grid The grid.
     * @param path The path receiving the result.
     * @param start The start cell, as {@code y * width + x}.
     * @param budget The most cells each call closes.
     * @param closest {@code true} to give the closest reachable cell.
     */
    private void begin(CostGrid grid, GridPath path, int start, int budget, boolean closest)
    {
        searchGrid = grid;
        searchPath = path;
        searchBudget = budget;
        searchClosest = closest;
        nextGeneration();
        count = 0;
        best = start;
        open(start, NONE, start % width, start / width, 0.0);
        searching = true;
    }

    /**
     * Closes cells until a goal cell is closed, no cell is left or the budget of the call is reached, then writes the
     * result. The search is abandoned if a cost read is refused.
     *
     * @return The result.
     */
    private SearchResult proceed()
    {
        searching = false;
        closed = 0;
        int found = NONE;
        while (found == NONE && count > 0 && (searchBudget == UNLIMITED || closed < searchBudget))
        {
            final int cell = pop();
            closed++;
            final int x = cell % width;
            final int y = cell / width;
            if (goal.isGoal(x, y))
            {
                found = cell;
            }
            else
            {
                if (searchClosest && isCloser(cell, best))
                {
                    best = cell;
                }
                expand(cell, x, y);
            }
        }
        return end(found);
    }

    /**
     * Ends a call: writes the path when the search ended, or keeps the search when it is in progress.
     *
     * @param found The goal cell closed, {@link #NONE} if none.
     * @return The result.
     */
    private SearchResult end(int found)
    {
        final SearchResult result;
        if (found != NONE)
        {
            write(found);
            result = SearchResult.FOUND;
        }
        else if (count > 0)
        {
            searching = true;
            result = SearchResult.IN_PROGRESS;
        }
        else if (searchClosest)
        {
            write(best);
            result = SearchResult.PARTIAL;
        }
        else
        {
            searchPath.clear();
            result = SearchResult.NONE;
        }
        return result;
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
     * Tells whether a closed cell is nearer the goal than another: by the heuristic, then the cost so far, then the
     * cell index.
     *
     * @param a The first cell.
     * @param b The second cell.
     * @return {@code true} if the first cell is nearer.
     */
    private boolean isCloser(int a, int b)
    {
        int order = Double.compare(guesses[a], guesses[b]);
        if (order == 0)
        {
            order = Double.compare(costs[a], costs[b]);
        }
        if (order == 0)
        {
            order = Integer.compare(a, b);
        }
        return order < 0;
    }

    /**
     * Tries every move from an expanded cell.
     *
     * @param cell The expanded cell.
     * @param x The column of the cell.
     * @param y The row of the cell.
     */
    private void expand(int cell, int x, int y)
    {
        final boolean acrossX = goal.isWrapX();
        final boolean acrossY = goal.isWrapY();
        for (int i = 0; i < directions; i++)
        {
            final int nextX = wrapped(x + STEP_X[i], width, acrossX);
            final int nextY = wrapped(y + STEP_Y[i], height, acrossY);
            final boolean straight = i < STRAIGHT;
            if (nextX != NONE && nextY != NONE && (straight || isOpenCorner(searchGrid, x, y, nextX, nextY)))
            {
                relax(cell, nextX, nextY, straight ? MIN_COST : DIAGONAL);
            }
        }
    }

    /**
     * Reaches a neighbour if it is passable, keeping the cheaper way to it. A cell reached for the first time is read
     * from the grid, its cost checked and kept; a cell already reached is passable and is not read again.
     *
     * @param from The cell left.
     * @param x The column entered.
     * @param y The row entered.
     * @param factor The factor of the cost of the move.
     */
    private void relax(int from, int x, int y, double factor)
    {
        final int cell = y * width + x;
        if (seen[cell] != generation)
        {
            if (searchGrid.isPassable(x, y))
            {
                final double weight = checkCost(searchGrid.getCost(x, y), x, y);
                weights[cell] = weight;
                open(cell, from, x, y, costs[from] + weight * factor);
            }
        }
        else
        {
            lower(cell, from, costs[from] + weights[cell] * factor);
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
        guesses[cell] = goal.guess(x, y);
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
     * Writes the path from the start to a closed cell into the path of the search.
     *
     * @param last The last cell of the path.
     */
    private void write(int last)
    {
        int length = 0;
        for (int cell = last; cell != NONE; cell = parents[cell])
        {
            length++;
        }
        searchPath.begin(length, costs[last]);
        int index = length - 1;
        for (int cell = last; cell != NONE; cell = parents[cell])
        {
            searchPath.setCell(index, cell % width, cell / width);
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
