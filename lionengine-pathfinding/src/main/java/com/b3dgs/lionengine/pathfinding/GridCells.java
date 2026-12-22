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

/**
 * What the searches of the package share about the cells of a grid: the order of the moves, the wrap-around of an axis
 * and the checks of a size and of a grid (REQ-PATH-001, REQ-PATH-002, ADR-0141, ADR-0230, ADR-0462).
 */
final class GridCells
{
    /** Value of a coordinate with no cell and of a cell with no parent. */
    static final int NONE = -1;
    /** The number of straight moves, first in the move order. */
    static final int STRAIGHT = 4;
    /** The column step of each move, in the visit order. */
    static final int[] STEP_X =
    {
        -1, 1, 0, 0, -1, 1, -1, 1
    };
    /** The row step of each move, in the visit order. */
    static final int[] STEP_Y =
    {
        0, 0, -1, 1, -1, -1, 1, 1
    };
    /** Separator of two values in a message. */
    static final String SEPARATOR = ", ";
    /** Separator of the two sizes in a message. */
    static final String BY = " by ";

    /**
     * Private constructor.
     */
    private GridCells()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns a coordinate moved off its axis, wrapped when allowed.
     *
     * @param value The coordinate, at most one cell off the axis.
     * @param size The size of the axis.
     * @param wrap {@code true} if a move off an edge reaches the opposite edge.
     * @return The coordinate on the axis, {@link #NONE} if it is off the axis and does not wrap.
     */
    static int wrapped(int value, int size, boolean wrap)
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
     * Checks the size of a grid.
     *
     * @param width The number of columns.
     * @param height The number of rows.
     * @throws IllegalArgumentException If a size is not positive, or the grid has more cells than an {@code int}
     *             counts.
     */
    static void checkSize(int width, int height)
    {
        if (width <= 0 || height <= 0 || (long) width * height > Integer.MAX_VALUE)
        {
            throw new IllegalArgumentException("Invalid grid size: " + width + BY + height);
        }
    }

    /**
     * Checks a grid given to a search.
     *
     * @param grid The grid.
     * @param width The number of columns of the search.
     * @param height The number of rows of the search.
     * @throws IllegalArgumentException If the grid is {@code null} or has another size.
     */
    static void checkGrid(PathGrid grid, int width, int height)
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
     * Returns the index of a cell read by a game.
     *
     * @param x The column.
     * @param y The row.
     * @param width The number of columns.
     * @param height The number of rows.
     * @return The index, {@code y * width + x}.
     * @throws IndexOutOfBoundsException If the cell is out of the grid.
     */
    static int index(int x, int y, int width, int height)
    {
        final boolean inside = x >= 0 && x < width && y >= 0 && y < height;
        if (!inside)
        {
            throw new IndexOutOfBoundsException("Cell is out of the grid: " + x + SEPARATOR + y);
        }
        return y * width + x;
    }
}
