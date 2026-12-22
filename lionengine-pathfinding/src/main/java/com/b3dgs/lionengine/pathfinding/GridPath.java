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
 * A path of cells found by {@link GridPathFinder}, from the start to the goal, or to the closest reachable cell of a
 * search toward an area, both included, with its total cost (REQ-PATH-002, REQ-PATH-003, ADR-0230, ADR-0274).
 *
 * <p>
 * The caller creates a path once for a capacity in cells and reuses it for every search: a search needs a capacity of
 * at least {@code width * height}, the longest path of a grid. A path is empty (length {@code 0}, cost {@code 0}) when
 * created, cleared, or after a search that found no path. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class GridPath
{
    /** The columns of the cells, start first. */
    private final int[] columns;
    /** The rows of the cells, start first. */
    private final int[] rows;
    /** The number of cells. */
    private int length;
    /** The total cost. */
    private double cost;

    /**
     * Creates an empty path.
     *
     * @param capacity The maximum number of cells, positive.
     * @throws IllegalArgumentException If the capacity is not positive.
     */
    public GridPath(int capacity)
    {
        super();

        if (capacity <= 0)
        {
            throw new IllegalArgumentException("Invalid capacity: " + capacity);
        }
        columns = new int[capacity];
        rows = new int[capacity];
    }

    /**
     * Returns the maximum number of cells.
     *
     * @return The capacity, positive.
     */
    public int getCapacity()
    {
        return columns.length;
    }

    /**
     * Returns the number of cells, the start and the goal included.
     *
     * @return The length, {@code 0} for no path, {@code 1} when the start is the goal.
     */
    public int getLength()
    {
        return length;
    }

    /**
     * Returns the column of a cell.
     *
     * @param index The index of the cell, {@code 0} for the start, {@code getLength() - 1} for the goal.
     * @return The column.
     * @throws IndexOutOfBoundsException If the index is out of {@code [0, getLength())}.
     */
    public int getX(int index)
    {
        check(index);
        return columns[index];
    }

    /**
     * Returns the row of a cell.
     *
     * @param index The index of the cell, {@code 0} for the start, {@code getLength() - 1} for the goal.
     * @return The row.
     * @throws IndexOutOfBoundsException If the index is out of {@code [0, getLength())}.
     */
    public int getY(int index)
    {
        check(index);
        return rows[index];
    }

    /**
     * Returns the total cost: the sum of the costs of the cells entered after the start.
     *
     * @return The cost, {@code 0} for an empty path or a path of one cell.
     */
    public double getCost()
    {
        return cost;
    }

    /**
     * Empties the path.
     */
    public void clear()
    {
        length = 0;
        cost = 0.0;
    }

    /**
     * Starts writing a path of a length; its cells are then written by {@link #setCell(int, int, int)}.
     *
     * @param count The number of cells, at most the capacity.
     * @param total The total cost.
     */
    void begin(int count, double total)
    {
        length = count;
        cost = total;
    }

    /**
     * Writes a cell.
     *
     * @param index The index of the cell, in {@code [0, getLength())}.
     * @param x The column.
     * @param y The row.
     */
    void setCell(int index, int x, int y)
    {
        columns[index] = x;
        rows[index] = y;
    }

    /**
     * Checks an index.
     *
     * @param index The index.
     * @throws IndexOutOfBoundsException If the index is out of {@code [0, getLength())}.
     */
    private void check(int index)
    {
        if (index < 0 || index >= length)
        {
            throw new IndexOutOfBoundsException("Index outside [0, " + length + "): " + index);
        }
    }
}
