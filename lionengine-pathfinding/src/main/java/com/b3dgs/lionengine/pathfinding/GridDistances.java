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
 * Breadth-first distances from a target cell to every cell of a grid, in four-neighbour steps (REQ-PATH-001,
 * ADR-0141).
 *
 * <p>
 * An object is built for a grid size and owns the queue of the search, so that a call allocates nothing and the same
 * object serves every search on grids of that size. {@link #compute(PathGrid, int, int, boolean, boolean, int[])}
 * writes the distances into a caller array of at least {@code width * height} values, in {@code y * width + x} order,
 * with {@code y} as the grid defines it (no flip): the target is {@code 0}, a cell that is impassable or cannot be
 * reached is {@link #UNREACHABLE}. The moves are left, right, up and down; a move off an edge reaches the opposite
 * edge on an axis that wraps around (a tunnel), and is not a move on an axis that does not.
 * </p>
 *
 * <p>
 * Runtime thread only; the grid must not change during a call. Diagonal moves and costs are those of the cheapest path
 * of {@link GridPathFinder} (ADR-0230).
 * </p>
 *
 * @since 11.0.0
 */
public final class GridDistances
{
    /** Distance of a cell that is impassable or cannot be reached from the target. */
    public static final int UNREACHABLE = Integer.MAX_VALUE;

    /** Value of a coordinate with no cell. */
    private static final int NONE = -1;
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

    /** Number of columns. */
    private final int width;
    /** Number of rows. */
    private final int height;
    /** Queue of the cells to expand, as {@code y * width + x}. */
    private final int[] queue;

    /**
     * Creates the search for a grid size.
     *
     * @param width The number of columns, positive.
     * @param height The number of rows, positive.
     * @throws IllegalArgumentException If a size is not positive, or the grid has more cells than an {@code int}
     *             counts.
     */
    public GridDistances(int width, int height)
    {
        super();

        if (width <= 0 || height <= 0 || (long) width * height > Integer.MAX_VALUE)
        {
            throw new IllegalArgumentException("Invalid grid size: " + width + BY + height);
        }
        this.width = width;
        this.height = height;
        queue = new int[width * height];
    }

    /**
     * Computes the distance from a target cell to every cell.
     *
     * @param grid The grid, of the size of this search (never {@code null}).
     * @param targetX The column of the target.
     * @param targetY The row of the target.
     * @param wrapX {@code true} if a move off the left or right edge reaches the opposite one.
     * @param wrapY {@code true} if a move off the top or bottom edge reaches the opposite one.
     * @param distances The array receiving the distances, at least {@code width * height} long; only the first
     *            {@code width * height} values are written.
     * @throws IllegalArgumentException If an argument is {@code null}, the grid has another size, the array is too
     *             short, or the target is out of the grid or impassable; nothing is written.
     */
    public void compute(PathGrid grid, int targetX, int targetY, boolean wrapX, boolean wrapY, int[] distances)
    {
        check(grid, targetX, targetY, distances);
        final int size = width * height;
        Arrays.fill(distances, 0, size, UNREACHABLE);
        final int start = targetY * width + targetX;
        distances[start] = 0;
        queue[0] = start;
        int head = 0;
        int tail = 1;
        while (head < tail)
        {
            final int cell = queue[head];
            head++;
            final int x = cell % width;
            final int y = cell / width;
            final int next = distances[cell] + 1;
            tail = visit(grid, wrapped(x - 1, width, wrapX), y, next, distances, tail);
            tail = visit(grid, wrapped(x + 1, width, wrapX), y, next, distances, tail);
            tail = visit(grid, x, wrapped(y - 1, height, wrapY), next, distances, tail);
            tail = visit(grid, x, wrapped(y + 1, height, wrapY), next, distances, tail);
        }
    }

    /**
     * Checks the arguments of a search.
     *
     * @param grid The grid.
     * @param targetX The column of the target.
     * @param targetY The row of the target.
     * @param distances The array receiving the distances.
     * @throws IllegalArgumentException If an argument is not valid.
     */
    private void check(PathGrid grid, int targetX, int targetY, int[] distances)
    {
        if (grid == null || distances == null)
        {
            throw new IllegalArgumentException("Grid and distances must not be null");
        }
        if (grid.getWidth() != width || grid.getHeight() != height)
        {
            throw new IllegalArgumentException("Grid is " + grid.getWidth() + BY + grid.getHeight() + ", expected "
                                               + width + BY + height);
        }
        if (distances.length < width * height)
        {
            throw new IllegalArgumentException("Distances hold " + distances.length + " values, expected "
                                               + width * height);
        }
        if (isOutside(targetX, targetY) || !grid.isPassable(targetX, targetY))
        {
            throw new IllegalArgumentException("Target is out of the grid or impassable: " + targetX + ", " + targetY);
        }
    }

    /**
     * Tells whether a cell is out of the grid.
     *
     * @param x The column.
     * @param y The row.
     * @return {@code true} if the cell is not in the grid.
     */
    private boolean isOutside(int x, int y)
    {
        return x < 0 || x >= width || y < 0 || y >= height;
    }

    /**
     * Reaches a cell if it exists, is passable and was not reached yet.
     *
     * @param grid The grid.
     * @param x The column, {@link #NONE} if there is no cell.
     * @param y The row, {@link #NONE} if there is no cell.
     * @param distance The distance of the cell if it is reached.
     * @param distances The distances.
     * @param tail The end of the queue.
     * @return The end of the queue, one more if the cell was reached.
     */
    private int visit(PathGrid grid, int x, int y, int distance, int[] distances, int tail)
    {
        int end = tail;
        if (x != NONE && y != NONE)
        {
            final int cell = y * width + x;
            if (distances[cell] == UNREACHABLE && grid.isPassable(x, y))
            {
                distances[cell] = distance;
                queue[tail] = cell;
                end++;
            }
        }
        return end;
    }
}
