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
package com.b3dgs.lionengine.graphics;

import java.util.Arrays;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The cells of a {@link SpriteSheet} over its image, one table for its two forms (ADR-0237, ADR-0461): the rectangle
 * of each cell in the texture of the image and its place in the full frame, computed once from a {@link SheetGrid} or
 * from {@link SheetFrames}, and what the grid was. Immutable.
 */
final class SheetCells
{
    /** Values per cell: left, top, width, height, offset x, offset y. */
    static final int STRIDE = 6;
    /** Index of the left edge in the values of a cell, in the texture. */
    static final int LEFT = 0;
    /** Index of the top edge in the values of a cell, in the texture. */
    static final int TOP = 1;
    /** Index of the width in the values of a cell. */
    static final int WIDTH = 2;
    /** Index of the height in the values of a cell. */
    static final int HEIGHT = 3;
    /** Index of the horizontal offset in the values of a cell. */
    static final int OFFSET_X = 4;
    /** Index of the vertical offset in the values of a cell. */
    static final int OFFSET_Y = 5;

    /** Separator of the values in the messages. */
    private static final String SEPARATOR = ", ";

    /**
     * Counts the cells along an axis.
     *
     * @param size The size of the image along the axis, in pixels.
     * @param cell The size of a cell along the axis, in pixels.
     * @param count The number of cells requested, {@link SheetGrid#DERIVED} to derive it.
     * @param margin The margin in pixels.
     * @param spacing The spacing in pixels.
     * @return The number of cells, {@code 0} if no cell fits or the requested cells do not fit in the image.
     */
    private static int count(int size, int cell, int count, int margin, int spacing)
    {
        final long result;
        if (count == SheetGrid.DERIVED)
        {
            result = ((long) size - margin + spacing) / ((long) cell + spacing);
        }
        else
        {
            result = count;
        }
        final int fitting;
        if (result <= 0 || margin + result * cell + (result - 1) * spacing > size)
        {
            fitting = 0;
        }
        else
        {
            fitting = (int) result;
        }
        return fitting;
    }

    /**
     * Counts the columns of a grid over an image.
     *
     * @param grid The grid.
     * @param width The width of the image, in pixels.
     * @return The number of columns, {@code 0} if no cell fits or the requested columns do not fit in the image.
     */
    static int countColumns(SheetGrid grid, int width)
    {
        return count(width, grid.cellWidth(), grid.columns(), grid.margin(), grid.spacing());
    }

    /**
     * Counts the rows of a grid over an image.
     *
     * @param grid The grid.
     * @param height The height of the image, in pixels.
     * @return The number of rows, {@code 0} if no cell fits or the requested rows do not fit in the image.
     */
    static int countRows(SheetGrid grid, int height)
    {
        return count(height, grid.cellHeight(), grid.rows(), grid.margin(), grid.spacing());
    }

    /**
     * Counts the cells along an axis, or fails.
     *
     * @param id The sheet id, for the messages.
     * @param size The size of the image along the axis, in pixels.
     * @param cell The size of a cell along the axis, in pixels.
     * @param count The number of cells requested, {@link SheetGrid#DERIVED} to derive it.
     * @param margin The margin in pixels.
     * @param spacing The spacing in pixels.
     * @return The number of cells.
     * @throws IllegalArgumentException If no cell fits, or the requested cells do not fit in the image.
     */
    private static int countOrFail(ResourceKey id, int size, int cell, int count, int margin, int spacing)
    {
        final int result = count(size, cell, count, margin, spacing);
        if (result == 0)
        {
            throw new IllegalArgumentException("Sheet grid outside its image: "
                                               + id
                                               + SEPARATOR
                                               + count
                                               + " cells of "
                                               + cell
                                               + " pixels in "
                                               + size);
        }
        return result;
    }

    /**
     * Returns the cells of a grid sheet, numbered row by row from the top-left one.
     *
     * @param id The sheet id, for the messages.
     * @param image The image.
     * @param grid The grid; derived numbers of columns and rows are computed from the size of the image.
     * @return The cells.
     * @throws IllegalArgumentException If no cell fits, or the requested cells do not fit in the image.
     */
    static SheetCells of(ResourceKey id, Image image, SheetGrid grid)
    {
        final int width = grid.cellWidth();
        final int height = grid.cellHeight();
        final int margin = grid.margin();
        final int spacing = grid.spacing();
        final int columns = countOrFail(id, image.getWidth(), width, grid.columns(), margin, spacing);
        final int rows = countOrFail(id, image.getHeight(), height, grid.rows(), margin, spacing);
        final int left = image.getTextureX() + margin;
        final int top = image.getTextureY() + margin;
        final int[] cells = new int[columns * rows * STRIDE];
        for (int i = 0; i < columns * rows; i++)
        {
            final int base = i * STRIDE;
            cells[base + LEFT] = left + i % columns * (width + spacing);
            cells[base + TOP] = top + i / columns * (height + spacing);
            cells[base + WIDTH] = width;
            cells[base + HEIGHT] = height;
        }
        return new SheetCells(width, height, columns, rows, margin, spacing, cells);
    }

    /**
     * Returns the cells of a frame sheet, checking that every frame lies in the image.
     *
     * @param id The sheet id, for the messages.
     * @param image The image.
     * @param frames The frames.
     * @return The cells, one per frame.
     * @throws IllegalArgumentException If a frame is outside the image.
     */
    static SheetCells of(ResourceKey id, Image image, SheetFrames frames)
    {
        final int count = frames.size();
        final int[] cells = new int[count * STRIDE];
        for (int i = 0; i < count; i++)
        {
            final SheetFrame frame = frames.frames().get(i);
            final boolean wide = (long) frame.x() + frame.width() > image.getWidth();
            final boolean high = (long) frame.y() + frame.height() > image.getHeight();
            if (wide || high)
            {
                throw new IllegalArgumentException("Sheet frame outside its image: "
                                                   + id
                                                   + ": "
                                                   + i
                                                   + SEPARATOR
                                                   + frame);
            }
            final int base = i * STRIDE;
            cells[base + LEFT] = image.getTextureX() + frame.x();
            cells[base + TOP] = image.getTextureY() + frame.y();
            cells[base + WIDTH] = frame.width();
            cells[base + HEIGHT] = frame.height();
            cells[base + OFFSET_X] = frame.offsetX();
            cells[base + OFFSET_Y] = frame.offsetY();
        }
        return new SheetCells(frames.frameWidth(), frames.frameHeight(), 0, 0, 0, 0, cells);
    }

    /** Width of a full frame, in pixels. */
    private final int cellWidth;
    /** Height of a full frame, in pixels. */
    private final int cellHeight;
    /** Number of columns, {@code 0} without grid. */
    private final int columns;
    /** Number of rows, {@code 0} without grid. */
    private final int rows;
    /** Margin of the grid, in pixels. */
    private final int margin;
    /** Spacing of the grid, in pixels. */
    private final int spacing;
    /** The values of the cells, {@link #STRIDE} per cell. */
    private final int[] cells;

    /**
     * Creates the cells.
     *
     * @param width The width of a full frame, in pixels.
     * @param height The height of a full frame, in pixels.
     * @param columns The number of columns, {@code 0} without grid.
     * @param rows The number of rows, {@code 0} without grid.
     * @param margin The margin of the grid, in pixels.
     * @param spacing The spacing of the grid, in pixels.
     * @param cells The values of the cells, kept.
     */
    private SheetCells(int width, int height, int columns, int rows, int margin, int spacing, int[] cells)
    {
        super();

        cellWidth = width;
        cellHeight = height;
        this.columns = columns;
        this.rows = rows;
        this.margin = margin;
        this.spacing = spacing;
        this.cells = cells;
    }

    /**
     * Returns the width of a full frame.
     *
     * @return The width, in pixels.
     */
    int getWidth()
    {
        return cellWidth;
    }

    /**
     * Returns the height of a full frame.
     *
     * @return The height, in pixels.
     */
    int getHeight()
    {
        return cellHeight;
    }

    /**
     * Returns the number of columns.
     *
     * @return The number of columns, {@code 0} without grid.
     */
    int getColumns()
    {
        return columns;
    }

    /**
     * Returns the number of rows.
     *
     * @return The number of rows, {@code 0} without grid.
     */
    int getRows()
    {
        return rows;
    }

    /**
     * Returns the margin of the grid.
     *
     * @return The margin, in pixels, {@code 0} without grid.
     */
    int getMargin()
    {
        return margin;
    }

    /**
     * Returns the spacing of the grid.
     *
     * @return The spacing, in pixels, {@code 0} without grid.
     */
    int getSpacing()
    {
        return spacing;
    }

    /**
     * Returns the number of cells.
     *
     * @return The number of cells.
     */
    int size()
    {
        return cells.length / STRIDE;
    }

    /**
     * Returns a value of a cell.
     *
     * @param cell The cell, in {@code [0, size())}.
     * @param field The index of the value: {@link #LEFT}, {@link #TOP}, {@link #WIDTH}, {@link #HEIGHT},
     *            {@link #OFFSET_X} or {@link #OFFSET_Y}.
     * @return The value, in pixels.
     */
    int get(int cell, int field)
    {
        return cells[cell * STRIDE + field];
    }

    /**
     * Returns the values of cells in a row, for a drawer that reads them in place.
     *
     * @param first The first cell.
     * @param count The number of cells.
     * @return A copy of the values, {@link #STRIDE} per cell.
     */
    int[] copy(int first, int count)
    {
        return Arrays.copyOfRange(cells, first * STRIDE, (first + count) * STRIDE);
    }
}
