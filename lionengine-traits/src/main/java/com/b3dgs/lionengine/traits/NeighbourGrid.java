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
package com.b3dgs.lionengine.traits;

import java.util.Arrays;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitReader;

/**
 * A uniform grid of square cells over a rectangle of the world, holding the objects of a flock by cell, read by the
 * forms of separation, alignment and cohesion of {@link Steering} that take it in place of the reader of the flock
 * (REQ-STD-021, ADR-0272, ADR-0279).
 *
 * <p>
 * <b>Use.</b> A game system creates one grid with the rectangle its flock flies in and the largest count of objects
 * of its flock, then, each step, calls {@link #build(TraitReader)} with the reader of the positions of the flock
 * before steering any object, and gives the grid to {@link Steering#separate(NeighbourGrid, double, double)},
 * {@link Steering#align(NeighbourGrid, TraitReader, double, double)} and
 * {@link Steering#cohere(NeighbourGrid, double, double)}. Those read only the objects of the cells that overlap the box
 * of their radius around the steered object, in ascending order of their position in the query, so that each result
 * is equal ({@code ==}) to that of the same behavior over the whole query: the objects left out are farther than the
 * radius, which adds nothing.
 * </p>
 *
 * <p>
 * <b>Cells.</b> The rectangle, from its bottom-left corner {@code (x, y)}, is cut into {@code ceil(width / cellSize)}
 * columns and {@code ceil(height / cellSize)} rows. An object at {@code (px, py)} is in column
 * {@code floor((px - x) / cellSize)} and row {@code floor((py - y) / cellSize)}, each clamped to the grid: an object
 * exactly on the edge between two cells is in the cell above it or to its right, an object outside the rectangle (or
 * at a position that is not a number) in the border cell nearest to it. The cells read for a radius {@code r} around
 * {@code (px, py)} are those of the corners {@code (px - r - m, py - r - m)} and {@code (px + r + m, py + r + m)} by
 * the same rule, and all the cells between, {@code m} four ulps of {@code |px| + |py| + r}, so that no rounding leaves
 * out an object the whole query counts; a radius larger than the grid reads every cell. A cell size about the radius
 * of the behaviors reads nine cells.
 * </p>
 *
 * <p>
 * <b>Content.</b> {@link #build(TraitReader)} copies, for each object of the query, its {@link Transformable} and its
 * position, and sorts the objects by cell, each cell keeping its objects in the query order. The behaviors read those
 * copies: their results equal those over the whole query as long as no position changes between the build and the
 * reads (the steering writes the velocities only; {@link MovementSystem} moves the objects after the decisions), and
 * the query does not change (no flush between them). More objects than the capacity is refused and the grid keeps its
 * previous content.
 * </p>
 *
 * <p>
 * <b>Memory and cost.</b> Every array is allocated at construction: per cell, one {@code int}; per object of capacity,
 * one reference, two {@code double} values, two {@code int} values and one bit. A build costs the count of objects
 * plus the count of cells; a read costs the objects of the cells read plus one word per 64 objects of the query
 * between the lowest and the highest position read. Building and reading allocate nothing.
 * </p>
 *
 * <p>
 * Not thread-safe: used on the runtime thread only, with its world (ADR-0018).
 * </p>
 *
 * @since 11.0.0
 */
public final class NeighbourGrid
{
    /** No more marked object. */
    static final int NONE = -1;

    /** Bits per word of the marks. */
    private static final int WORD_SHIFT = 6;
    /** Ulps of the coordinates of the object added around the box of the radius. */
    private static final double MARGIN_ULPS = 4.0;
    /** Name of the corner in messages. */
    private static final String NAME_CORNER = "Corner";

    /** The left edge of the rectangle, in meters. */
    private final double left;
    /** The bottom edge of the rectangle, in meters. */
    private final double bottom;
    /** The size of a cell, in meters. */
    private final double cellSize;
    /** The number of columns. */
    private final int columns;
    /** The number of rows. */
    private final int rows;
    /** The first entry of each cell, then the end of the entries: {@code cells + 1} values. */
    private final int[] cellStarts;
    /** The positions in the query of the objects, by cell, each cell in the query order. */
    private final int[] entries;
    /** The cell of each object, by position in the query. */
    private final int[] objectCells;
    /** The transformable of each object, by position in the query. */
    private final Transformable[] transformables;
    /** The horizontal position of each object, by position in the query, in meters. */
    private final double[] positionsX;
    /** The vertical position of each object, by position in the query, in meters. */
    private final double[] positionsY;
    /** One bit per object marked by the last selection, by position in the query. */
    private final long[] marks;
    /** The query of the last build, {@code null} before the first. */
    private Query query;
    /** The number of objects of the last build. */
    private int count;
    /** The word of the marks read next. */
    private int word;
    /** The last word of the marks that may hold a mark. */
    private int lastWord;

    /**
     * Creates a grid, holding no object until its first build.
     *
     * @param x The left edge of the rectangle, in meters, finite.
     * @param y The bottom edge of the rectangle, in meters, finite.
     * @param width The width of the rectangle, in meters, positive and finite.
     * @param height The height of the rectangle, in meters, positive and finite.
     * @param cellSize The size of a square cell, in meters, positive and finite.
     * @param capacity The largest count of objects of a build, positive.
     * @throws IllegalArgumentException If an argument is out of its range, or the grid has more than
     *             {@code Integer.MAX_VALUE - 1} cells.
     */
    public NeighbourGrid(double x, double y, double width, double height, double cellSize, int capacity)
    {
        super();

        checkFinite(x, NAME_CORNER);
        checkFinite(y, NAME_CORNER);
        checkPositive(width, "Width");
        checkPositive(height, "Height");
        checkPositive(cellSize, "Cell size");
        if (capacity < 1)
        {
            throw new IllegalArgumentException("Capacity is not positive: " + capacity);
        }
        final double cellsX = Math.ceil(width / cellSize);
        final double cellsY = Math.ceil(height / cellSize);
        if (cellsX * cellsY > Integer.MAX_VALUE - 1)
        {
            throw new IllegalArgumentException("Too many cells: " + cellsX + " by " + cellsY);
        }
        left = x;
        bottom = y;
        this.cellSize = cellSize;
        columns = (int) cellsX;
        rows = (int) cellsY;
        cellStarts = new int[columns * rows + 1];
        entries = new int[capacity];
        objectCells = new int[capacity];
        transformables = new Transformable[capacity];
        positionsX = new double[capacity];
        positionsY = new double[capacity];
        marks = new long[((capacity - 1) >> WORD_SHIFT) + 1];
        lastWord = NONE;
    }

    /**
     * Checks that a value is finite.
     *
     * @param value The value.
     * @param name The name of the value, for the message.
     * @throws IllegalArgumentException If the value is infinite or not a number.
     */
    private static void checkFinite(double value, String name)
    {
        if (!Double.isFinite(value))
        {
            throw new IllegalArgumentException(name + " is not finite: " + value);
        }
    }

    /**
     * Checks that a size is positive and finite.
     *
     * @param value The value.
     * @param name The name of the value, for the message.
     * @throws IllegalArgumentException If the value is not positive and finite.
     */
    private static void checkPositive(double value, String name)
    {
        if (!Double.isFinite(value) || value <= 0.0)
        {
            throw new IllegalArgumentException(name + " is not positive and finite: " + value);
        }
    }

    /**
     * Returns the index of the cell along an axis of a coordinate: {@code floor((value - edge) / cellSize)} clamped
     * to {@code [0, cells - 1]}, {@code 0} for a value that is not a number. Never decreasing with the value.
     *
     * @param value The coordinate, in meters.
     * @param edge The left or bottom edge of the rectangle, in meters.
     * @param cells The number of cells along the axis.
     * @return The index of the cell.
     */
    private int getCell(double value, double edge, int cells)
    {
        final double cell = Math.floor((value - edge) / cellSize);
        int index = 0;
        if (cell > 0.0)
        {
            index = (int) Math.min(cell, cells - 1.0);
        }
        return index;
    }

    /**
     * Builds the grid from the objects of a query: copies the transformable and the position of each one and sorts
     * them by cell, each cell in the query order. Allocates nothing.
     *
     * @param flock The positions of the flock, a reader of its query, not {@code null}.
     * @throws IllegalArgumentException If the flock is {@code null}; nothing changes then.
     * @throws IllegalStateException If the query holds more objects than the capacity; nothing changes then.
     */
    public void build(TraitReader<Transformable> flock)
    {
        if (flock == null)
        {
            throw new IllegalArgumentException("Flock must not be null");
        }
        final Query read = flock.getQuery();
        final int objects = read.getCount();
        if (objects > entries.length)
        {
            throw new IllegalStateException("Flock of " + objects + " objects beyond the capacity " + entries.length);
        }
        clearMarks();
        Arrays.fill(cellStarts, 0);
        for (int i = 0; i < objects; i++)
        {
            final Transformable transformable = flock.get(i);
            final double x = transformable.getX();
            final double y = transformable.getY();
            transformables[i] = transformable;
            positionsX[i] = x;
            positionsY[i] = y;
            final int cell = getCell(y, bottom, rows) * columns + getCell(x, left, columns);
            objectCells[i] = cell;
            cellStarts[cell + 1]++;
        }
        final int cells = cellStarts.length - 1;
        for (int cell = 1; cell <= cells; cell++)
        {
            cellStarts[cell] += cellStarts[cell - 1];
        }
        for (int i = 0; i < objects; i++)
        {
            final int cell = objectCells[i];
            entries[cellStarts[cell]] = i;
            cellStarts[cell]++;
        }
        for (int cell = cells; cell > 0; cell--)
        {
            cellStarts[cell] = cellStarts[cell - 1];
        }
        cellStarts[0] = 0;
        for (int i = objects; i < count; i++)
        {
            transformables[i] = null;
        }
        query = read;
        count = objects;
    }

    /**
     * Returns the count of objects of the last build.
     *
     * @return The count, {@code 0} before the first build.
     */
    public int getCount()
    {
        return count;
    }

    /**
     * Returns the largest count of objects of a build.
     *
     * @return The capacity.
     */
    public int getCapacity()
    {
        return entries.length;
    }

    /**
     * Checks that the grid was built.
     *
     * @throws IllegalStateException If the grid was never built.
     */
    void checkBuilt()
    {
        if (query == null)
        {
            throw new IllegalStateException("Neighbour grid was never built");
        }
    }

    /**
     * Returns the query of the last build.
     *
     * @return The query, {@code null} before the first build.
     */
    Query getQuery()
    {
        return query;
    }

    /**
     * Marks the objects of the cells that overlap the box of a radius around a position, to be read by
     * {@link #next()} in ascending order of their position in the query. The marks of a previous selection not read
     * to the end are cleared first.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param radius The radius, in meters, positive or zero.
     */
    void select(double x, double y, double radius)
    {
        clearMarks();
        final double margin = Math.ulp(Math.abs(x) + Math.abs(y) + radius) * MARGIN_ULPS;
        final int firstColumn = getCell(x - radius - margin, left, columns);
        final int lastColumn = getCell(x + radius + margin, left, columns);
        final int firstRow = getCell(y - radius - margin, bottom, rows);
        final int lastRow = getCell(y + radius + margin, bottom, rows);
        int lowest = Integer.MAX_VALUE;
        int highest = NONE;
        for (int row = firstRow; row <= lastRow; row++)
        {
            final int start = cellStarts[row * columns + firstColumn];
            final int end = cellStarts[row * columns + lastColumn + 1];
            for (int entry = start; entry < end; entry++)
            {
                final int object = entries[entry];
                marks[object >>> WORD_SHIFT] |= 1L << object;
                lowest = Math.min(lowest, object);
                highest = Math.max(highest, object);
            }
        }
        if (highest == NONE)
        {
            word = 0;
            lastWord = NONE;
        }
        else
        {
            word = lowest >>> WORD_SHIFT;
            lastWord = highest >>> WORD_SHIFT;
        }
    }

    /**
     * Returns the next object marked by the last selection, in ascending order of position in the query, and clears
     * its mark.
     *
     * @return The position of the object in the query, {@link #NONE} when every marked object was read.
     */
    int next()
    {
        int object = NONE;
        while (object == NONE && word <= lastWord)
        {
            final long bits = marks[word];
            if (bits == 0L)
            {
                word++;
            }
            else
            {
                marks[word] = bits & (bits - 1L);
                object = word << WORD_SHIFT | Long.numberOfTrailingZeros(bits);
            }
        }
        return object;
    }

    /**
     * Returns the transformable of an object of the last build.
     *
     * @param object The position of the object in the query, in [0, {@link #getCount()}).
     * @return The transformable.
     */
    Transformable get(int object)
    {
        return transformables[object];
    }

    /**
     * Returns the horizontal position of an object at the last build.
     *
     * @param object The position of the object in the query, in [0, {@link #getCount()}).
     * @return The position, in meters.
     */
    double getX(int object)
    {
        return positionsX[object];
    }

    /**
     * Returns the vertical position of an object at the last build.
     *
     * @param object The position of the object in the query, in [0, {@link #getCount()}).
     * @return The position, in meters.
     */
    double getY(int object)
    {
        return positionsY[object];
    }

    /**
     * Clears the marks left by a selection not read to the end.
     */
    private void clearMarks()
    {
        for (int i = word; i <= lastWord; i++)
        {
            marks[i] = 0L;
        }
        word = 0;
        lastWord = NONE;
    }
}
