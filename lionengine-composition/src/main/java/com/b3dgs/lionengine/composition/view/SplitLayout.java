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
package com.b3dgs.lionengine.composition.view;

import com.b3dgs.lionengine.render.Viewport;

/**
 * Split of the logical frame into the viewports of several views: two side by side, two stacked, or four quarters
 * (REQ-MP-001, ADR-0146 decision 5, ADR-0149).
 *
 * <p>
 * The frame is cut into columns and rows of whole pixels: each column is {@code frameWidth / columns} pixels wide
 * (an integer division) and each row {@code frameHeight / rows} pixels high, and the pixels left by the division go
 * to the last column, on the right, and to the last row, at the bottom. The viewports cover the frame without gap or
 * overlap. Views are numbered row by row from the top-left: left then right, top then bottom, and for the quarters
 * top-left, top-right, bottom-left, bottom-right. The logical frame never changes with the window (ADR-0031 section
 * 4), so a layout is computed once, when the views are created.
 * </p>
 *
 * @since 11.0.0
 */
public enum SplitLayout
{
    /** Two views side by side: index {@code 0} on the left, {@code 1} on the right. */
    SIDE_BY_SIDE(2, 1),
    /** Two views stacked: index {@code 0} at the top, {@code 1} at the bottom. */
    STACKED(1, 2),
    /** Four quarters: top-left, top-right, bottom-left, bottom-right. */
    QUARTERS(2, 2);

    /** Number of columns. */
    private final int columns;
    /** Number of rows. */
    private final int rows;

    /**
     * Creates a layout.
     *
     * @param columns The number of columns.
     * @param rows The number of rows.
     */
    SplitLayout(int columns, int rows)
    {
        this.columns = columns;
        this.rows = rows;
    }

    /**
     * Returns the number of views of the layout.
     *
     * @return The number of views: {@code 2} or {@code 4}.
     */
    public int getViewCount()
    {
        return columns * rows;
    }

    /**
     * Returns the viewport of a view of the layout. Allocates the viewport.
     *
     * @param index The index of the view, in {@code [0, }{@link #getViewCount()}{@code )}.
     * @param frameWidth The width of the logical frame in pixels, at least the number of columns.
     * @param frameHeight The height of the logical frame in pixels, at least the number of rows.
     * @return The viewport, in logical-frame pixels.
     * @throws IllegalArgumentException If the index is outside the layout, or the frame is too small for a view to be
     *             at least one pixel wide and high.
     */
    public Viewport getViewport(int index, int frameWidth, int frameHeight)
    {
        if (index < 0 || index >= getViewCount())
        {
            throw new IllegalArgumentException("View index outside " + name() + ' ' + index);
        }
        if (frameWidth < columns || frameHeight < rows)
        {
            throw new IllegalArgumentException("Frame too small for " + name() + ' ' + frameWidth + 'x' + frameHeight);
        }
        final int column = index % columns;
        final int row = index / columns;
        final int width = frameWidth / columns;
        final int height = frameHeight / rows;
        final int x = column * width;
        final int y = row * height;
        return new Viewport(x, y, span(column, columns, width, frameWidth), span(row, rows, height, frameHeight));
    }

    /**
     * Returns the size of a column or a row: the integer share, or what is left of the frame for the last one.
     *
     * @param cell The column or row.
     * @param cells The number of columns or rows.
     * @param share The integer share of the frame.
     * @param frame The size of the frame.
     * @return The size, in pixels.
     */
    private static int span(int cell, int cells, int share, int frame)
    {
        final int size;
        if (cell == cells - 1)
        {
            size = frame - cell * share;
        }
        else
        {
            size = share;
        }
        return size;
    }
}
