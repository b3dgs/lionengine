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
 * ADR-0141, ADR-0462): the tool of a maze game, whole numbers without costs.
 *
 * <p>
 * An object is built for a grid size and owns its distances and the queue of the search, so that a call allocates
 * nothing and the same object serves every search on grids of that size; a game that keeps the distances to several
 * targets keeps one object for each. {@link #compute(PathGrid, int, int)} computes the distances, read by
 * {@link #getDistance(int, int)}: the target is {@code 0}, a cell that is impassable or cannot be reached is
 * {@link #UNREACHABLE}. The moves are left, right, up and down; a move off an edge reaches the opposite edge on an axis
 * that wraps around ({@link #setWrap(boolean, boolean)}, a tunnel), and is not a move on an axis that does not.
 * </p>
 *
 * <p>
 * Runtime thread only; the grid must not change during a call. Diagonal moves and costs are those of the cheapest path
 * of {@link GridPathFinder} and of the {@link CostField} (ADR-0230).
 * </p>
 *
 * @since 11.0.0
 */
public final class GridDistances
{
    /** Distance of a cell that is impassable or cannot be reached from the target. */
    public static final int UNREACHABLE = Integer.MAX_VALUE;

    /** Number of columns. */
    private final int width;
    /** Number of rows. */
    private final int height;
    /** Distance of each cell, as {@code y * width + x}. */
    private final int[] distances;
    /** Queue of the cells to expand, as {@code y * width + x}. */
    private final int[] queue;
    /** {@code true} if a move off the left or right edge reaches the opposite one, for the next computations. */
    private boolean wrapX;
    /** {@code true} if a move off the top or bottom edge reaches the opposite one, for the next computations. */
    private boolean wrapY;

    /**
     * Creates the search for a grid size, without wrap-around, every cell {@link #UNREACHABLE} until a computation.
     *
     * @param width The number of columns, positive.
     * @param height The number of rows, positive.
     * @throws IllegalArgumentException If a size is not positive, or the grid has more cells than an {@code int}
     *             counts.
     */
    public GridDistances(int width, int height)
    {
        super();

        GridCells.checkSize(width, height);
        this.width = width;
        this.height = height;
        distances = new int[width * height];
        Arrays.fill(distances, UNREACHABLE);
        queue = new int[distances.length];
    }

    /**
     * Sets the wrap-around of each axis, used by the next computations.
     *
     * @param wrapX {@code true} if a move off the left or right edge reaches the opposite one.
     * @param wrapY {@code true} if a move off the top or bottom edge reaches the opposite one.
     * @since 11.0.0
     */
    public void setWrap(boolean wrapX, boolean wrapY)
    {
        this.wrapX = wrapX;
        this.wrapY = wrapY;
    }

    /**
     * Computes the distance from a target cell to every cell, in place of those of the previous computation.
     *
     * @param grid The grid, of the size of this search (never {@code null}).
     * @param targetX The column of the target.
     * @param targetY The row of the target.
     * @throws IllegalArgumentException If the grid is {@code null} or has another size, or the target is out of the
     *             grid or impassable; the distances are unchanged.
     */
    public void compute(PathGrid grid, int targetX, int targetY)
    {
        GridCells.checkGrid(grid, width, height);
        final boolean inside = targetX >= 0 && targetX < width && targetY >= 0 && targetY < height;
        if (!inside || !grid.isPassable(targetX, targetY))
        {
            throw new IllegalArgumentException("Target is out of the grid or impassable: "
                                               + targetX
                                               + GridCells.SEPARATOR
                                               + targetY);
        }
        Arrays.fill(distances, UNREACHABLE);
        final int start = targetY * width + targetX;
        distances[start] = 0;
        queue[0] = start;
        int head = 0;
        int tail = 1;
        while (head < tail)
        {
            tail = expand(grid, queue[head], tail);
            head++;
        }
    }

    /**
     * Returns the distance of a cell to the target of the last computation.
     *
     * @param x The column, in {@code [0, width)}.
     * @param y The row, in {@code [0, height)}.
     * @return The number of steps, {@code 0} on the target, {@link #UNREACHABLE} if the cell is impassable or cannot be
     *         reached, or before any computation.
     * @throws IndexOutOfBoundsException If the cell is out of the grid.
     * @since 11.0.0
     */
    public int getDistance(int x, int y)
    {
        return distances[GridCells.index(x, y, width, height)];
    }

    /**
     * Returns the number of columns.
     *
     * @return The width in cells.
     * @since 11.0.0
     */
    public int getWidth()
    {
        return width;
    }

    /**
     * Returns the number of rows.
     *
     * @return The height in cells.
     * @since 11.0.0
     */
    public int getHeight()
    {
        return height;
    }

    /**
     * Tells whether a move off the left or right edge reaches the opposite one, in the next computations.
     *
     * @return {@code true} if the columns wrap around.
     * @since 11.0.0
     */
    public boolean isWrapX()
    {
        return wrapX;
    }

    /**
     * Tells whether a move off the top or bottom edge reaches the opposite one, in the next computations.
     *
     * @return {@code true} if the rows wrap around.
     * @since 11.0.0
     */
    public boolean isWrapY()
    {
        return wrapY;
    }

    /**
     * Reaches the neighbours of a cell by the straight moves.
     *
     * @param grid The grid.
     * @param cell The cell, reached.
     * @param tail The end of the queue.
     * @return The new end of the queue.
     */
    private int expand(PathGrid grid, int cell, int tail)
    {
        final int x = cell % width;
        final int y = cell / width;
        final int next = distances[cell] + 1;
        int end = tail;
        for (int i = 0; i < GridCells.STRAIGHT; i++)
        {
            final int nextX = GridCells.wrapped(x + GridCells.STEP_X[i], width, wrapX);
            final int nextY = GridCells.wrapped(y + GridCells.STEP_Y[i], height, wrapY);
            final int neighbor = nextY * width + nextX;
            final boolean open = nextX != GridCells.NONE && nextY != GridCells.NONE;
            if (open && distances[neighbor] == UNREACHABLE && grid.isPassable(nextX, nextY))
            {
                distances[neighbor] = next;
                queue[end] = neighbor;
                end++;
            }
        }
        return end;
    }
}
