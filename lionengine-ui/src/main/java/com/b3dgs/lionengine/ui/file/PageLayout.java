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
package com.b3dgs.lionengine.ui.file;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.ui.Page;

/**
 * How a page places its widgets, read from a file of pages: a column, a row or a grid, as the methods of a
 * {@link Page} of the same names.
 *
 * @param kind How they are placed.
 * @param x The left edge of the first widget, in pixels.
 * @param y The top edge of the first widget, in pixels.
 * @param columns The cells in a row of a grid, {@code 0} for a column or a row.
 * @param width The width of each widget, in pixels (at least {@code 1}).
 * @param height The height of each widget, in pixels (at least {@code 1}).
 * @param spacing The space between two widgets, in pixels (not negative).
 */
record PageLayout(Kind kind, int x, int y, int columns, int width, int height, int spacing)
{
    /** Index of the column among the layouts of a page. */
    private static final int COLUMN = 0;
    /** Index of the row among the layouts of a page. */
    private static final int ROW = 1;

    /**
     * Reads the layout of a page.
     *
     * @param page The page.
     * @return The layout, {@code null} for widgets with their own place.
     */
    static PageLayout read(Configuration page)
    {
        final int index = PagesSchema.LAYOUT.read(page);
        final PageLayout layout;
        if (index < 0)
        {
            layout = null;
        }
        else if (index == COLUMN)
        {
            layout = readLine(Kind.COLUMN, PagesSchema.COLUMN.read(page));
        }
        else if (index == ROW)
        {
            layout = readLine(Kind.ROW, PagesSchema.ROW.read(page));
        }
        else
        {
            layout = readGrid(PagesSchema.CELLS.read(page));
        }
        return layout;
    }

    /**
     * Reads a column or a row.
     *
     * @param kind Which one.
     * @param entry Its object.
     * @return The layout.
     */
    private static PageLayout readLine(Kind kind, Configuration entry)
    {
        return new PageLayout(kind,
                              PagesSchema.LINE_X.readInt(entry),
                              PagesSchema.LINE_Y.readInt(entry),
                              0,
                              PagesSchema.LINE_WIDTH.readInt(entry),
                              PagesSchema.LINE_HEIGHT.readInt(entry),
                              PagesSchema.LINE_SPACING.readInt(entry));
    }

    /**
     * Reads a grid.
     *
     * @param entry Its object.
     * @return The layout.
     */
    private static PageLayout readGrid(Configuration entry)
    {
        return new PageLayout(Kind.GRID,
                              PagesSchema.GRID_X.readInt(entry),
                              PagesSchema.GRID_Y.readInt(entry),
                              PagesSchema.GRID_COLUMNS.readInt(entry),
                              PagesSchema.GRID_WIDTH.readInt(entry),
                              PagesSchema.GRID_HEIGHT.readInt(entry),
                              PagesSchema.GRID_SPACING.readInt(entry));
    }

    /**
     * Places the widgets of a page.
     *
     * @param page The page, with its widgets.
     */
    void apply(Page page)
    {
        switch (kind)
        {
            case COLUMN -> page.column(x, y, width, height, spacing);
            case ROW -> page.row(x, y, width, height, spacing);
            default -> page.grid(x, y, columns, width, height, spacing);
        }
    }

    /**
     * The ways to place widgets.
     */
    enum Kind
    {
        /** One under the other. */
        COLUMN,
        /** Side by side. */
        ROW,
        /** In the cells of a grid. */
        GRID
    }
}
