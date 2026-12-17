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
package com.b3dgs.lionengine.tilemap;

/**
 * The cells of the rectangle of a {@link TileFill}: which are filled, which are kept, which are left unchanged for want
 * of a value of their class seen; the values seen in the learning, numbered from {@code 0} in increasing order of
 * value; the problem they make and the values written back through the change path of the map (ADR-0434).
 */
final class TileFillCells
{
    /** A cell of the rectangle kept. */
    private static final int KEPT = -1;
    /** A cell of the rectangle left unchanged, its class having no value seen. */
    private static final int UNFILLED = -2;

    /** The map. */
    private final TileMap map;
    /** The adjacency. */
    private final TileAdjacency adjacency;
    /** The column of the bottom-left cell of the rectangle. */
    private final int left;
    /** The row of the bottom-left cell of the rectangle. */
    private final int bottom;
    /** The width of the rectangle. */
    private final int width;
    /** The class of each cell of the rectangle. */
    private final int[] cellClasses;
    /** The index of each cell of the rectangle among the cells to fill, {@link #KEPT} or {@link #UNFILLED}. */
    private final int[] fills;
    /** The cell of the rectangle of each cell to fill. */
    private final int[] rectangle;
    /** The index of each value among the values seen, by value plus {@code 1}, {@code -1} if never seen. */
    private final int[] seenIndexes;
    /** The value of each value seen. */
    private final int[] seenValues;
    /** The number of values seen. */
    private final int seenCount;
    /** The number of cells to fill, left unchanged included. */
    private final int cells;
    /** The number of cells filled. */
    private final int filled;

    /**
     * Reads the cells of a rectangle checked inside the map.
     *
     * @param map The map, of the tileset of the adjacency.
     * @param adjacency The adjacency.
     * @param left The column of the bottom-left cell of the rectangle.
     * @param bottom The row of the bottom-left cell of the rectangle.
     * @param width The width of the rectangle.
     * @param cellClasses The class of each cell of the rectangle, checked, copied.
     */
    TileFillCells(TileMap map, TileAdjacency adjacency, int left, int bottom, int width, int[] cellClasses)
    {
        super();

        this.map = map;
        this.adjacency = adjacency;
        this.left = left;
        this.bottom = bottom;
        this.width = width;
        this.cellClasses = cellClasses.clone();
        final TileClasses classes = adjacency.getClasses();
        final int values = classes.getValueCount() + 1;
        seenIndexes = new int[values];
        seenValues = new int[values];
        final boolean[] classSeen = new boolean[classes.getCount()];
        seenCount = readSeen(classSeen);
        fills = new int[cellClasses.length];
        rectangle = new int[cellClasses.length];
        int toFill = 0;
        int count = 0;
        for (int i = 0; i < cellClasses.length; i++)
        {
            final int type = cellClasses[i];
            fills[i] = KEPT;
            if (type != TileFill.KEEP)
            {
                toFill++;
                fills[i] = UNFILLED;
                if (type == TileFill.ANY ? seenCount > 0 : classSeen[type])
                {
                    rectangle[count] = i;
                    fills[i] = count;
                    count++;
                }
            }
        }
        cells = toFill;
        filled = count;
    }

    /**
     * Numbers the values seen in the learning, in increasing order of value.
     *
     * @param classSeen Whether each class has a value seen, written.
     * @return The number of values seen.
     */
    private int readSeen(boolean[] classSeen)
    {
        final TileClasses classes = adjacency.getClasses();
        int seen = 0;
        for (int value = TileClasses.EMPTY_VALUE; value < classes.getValueCount(); value++)
        {
            seenIndexes[value + 1] = -1;
            if (adjacency.getSeen(value) > 0)
            {
                seenIndexes[value + 1] = seen;
                seenValues[seen] = value;
                classSeen[classes.classOf(value)] = true;
                seen++;
            }
        }
        return seen;
    }

    /**
     * Creates the problem of the cells to fill.
     *
     * @param seed The seed of the draws.
     * @return The problem.
     */
    TileFillProblem createProblem(long seed)
    {
        final long[] weights = new long[seenCount];
        for (int i = 0; i < seenCount; i++)
        {
            weights[i] = adjacency.getSeen(seenValues[i]);
        }
        final TileFillProblem problem = new TileFillProblem(filled, weights, seed);
        final TileClasses classes = adjacency.getClasses();
        for (int cell = 0; cell < filled; cell++)
        {
            final int type = cellClasses[rectangle[cell]];
            for (int i = 0; i < seenCount; i++)
            {
                if (type == TileFill.ANY || classes.classOf(seenValues[i]) == type)
                {
                    problem.addCandidate(cell, i);
                }
            }
            for (int direction = 0; direction < TileFillProblem.DIRECTIONS; direction++)
            {
                setNeighbor(problem, cell, direction);
            }
        }
        addPairs(problem, TileAdjacency.HORIZONTAL, TileFillProblem.RIGHT);
        addPairs(problem, TileAdjacency.VERTICAL, TileFillProblem.UP);
        return problem;
    }

    /**
     * Writes the values found through the change path of the map, rows from the bottom, each from the left.
     *
     * @param values The index among the values seen of the value of each cell filled.
     * @param result The result, receiving the cells changed.
     * @throws IllegalStateException If called from the tile-changed listener of the map, at the first cell.
     */
    void apply(int[] values, TileFillResult result)
    {
        for (int cell = 0; cell < filled; cell++)
        {
            final int x = getX(rectangle[cell]);
            final int y = getY(rectangle[cell]);
            final int value = seenValues[values[cell]];
            final int old = TileClasses.valueAt(map, x, y);
            map.set(x, y, TileClasses.tileOf(value), TileClasses.orientationOf(value));
            if (old != value)
            {
                result.addChanged(x, y);
            }
        }
    }

    /**
     * Returns the number of cells of the rectangle.
     *
     * @return The number of cells.
     */
    int getRectangleCells()
    {
        return fills.length;
    }

    /**
     * Returns the number of cells to fill, the cells left unchanged included.
     *
     * @return The number of cells.
     */
    int getCells()
    {
        return cells;
    }

    /**
     * Tells whether a cell of the rectangle is to fill.
     *
     * @param index The index of the cell in the rectangle.
     * @return {@code true} if the cell is not kept.
     */
    boolean isToFill(int index)
    {
        return fills[index] != KEPT;
    }

    /**
     * Tells whether a cell of the rectangle was left unchanged for want of a value of its class seen.
     *
     * @param index The index of the cell in the rectangle.
     * @return {@code true} if the cell was left unchanged.
     */
    boolean isUnfilled(int index)
    {
        return fills[index] == UNFILLED;
    }

    /**
     * Returns the column in the map of a cell of the rectangle.
     *
     * @param index The index of the cell in the rectangle.
     * @return The column.
     */
    int getX(int index)
    {
        return left + index % width;
    }

    /**
     * Returns the row in the map of a cell of the rectangle.
     *
     * @param index The index of the cell in the rectangle.
     * @return The row.
     */
    int getY(int index)
    {
        return bottom + index / width;
    }

    /**
     * Sets the neighbor of a cell to fill in a direction.
     *
     * @param problem The problem.
     * @param cell The cell to fill.
     * @param direction The direction.
     */
    private void setNeighbor(TileFillProblem problem, int cell, int direction)
    {
        final int index = rectangle[cell];
        final int x = getX(index) + offsetX(direction);
        final int y = getY(index) + offsetY(direction);
        final boolean inside = x >= 0 && x < map.getWidth() && y >= 0 && y < map.getHeight();
        if (!inside)
        {
            problem.setNeighbor(cell, direction, TileFillProblem.OUTSIDE, TileFillProblem.UNSEEN);
        }
        else
        {
            final int rx = x - left;
            final int ry = y - bottom;
            final boolean inRectangle = rx >= 0 && rx < width && ry >= 0 && ry < fills.length / width;
            final int fill = inRectangle ? fills[ry * width + rx] : KEPT;
            if (fill >= 0)
            {
                problem.setNeighbor(cell, direction, fill, TileFillProblem.UNSEEN);
            }
            else
            {
                final int value = TileClasses.valueAt(map, x, y);
                problem.setNeighbor(cell, direction, TileFillProblem.FIXED, seenIndexes[value + 1]);
            }
        }
    }

    /**
     * Records the pairs of a direction of the adjacency.
     *
     * @param problem The problem.
     * @param direction The direction of the adjacency.
     * @param towards The direction of the problem from the first value to the second.
     */
    private void addPairs(TileFillProblem problem, int direction, int towards)
    {
        final int pairs = adjacency.getPairs(direction);
        for (int i = 0; i < pairs; i++)
        {
            final int first = seenIndexes[adjacency.getPairFirst(direction, i) + 1];
            final int second = seenIndexes[adjacency.getPairSecond(direction, i) + 1];
            problem.addPair(towards, first, second);
        }
    }

    /**
     * Returns the horizontal offset of a direction.
     *
     * @param direction The direction.
     * @return The offset in columns.
     */
    private static int offsetX(int direction)
    {
        final int offset;
        if (direction == TileFillProblem.LEFT)
        {
            offset = -1;
        }
        else
        {
            offset = direction == TileFillProblem.RIGHT ? 1 : 0;
        }
        return offset;
    }

    /**
     * Returns the vertical offset of a direction.
     *
     * @param direction The direction.
     * @return The offset in rows.
     */
    private static int offsetY(int direction)
    {
        final int offset;
        if (direction == TileFillProblem.DOWN)
        {
            offset = -1;
        }
        else
        {
            offset = direction == TileFillProblem.UP ? 1 : 0;
        }
        return offset;
    }
}
