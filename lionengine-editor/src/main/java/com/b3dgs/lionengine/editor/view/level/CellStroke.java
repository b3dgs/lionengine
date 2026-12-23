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
package com.b3dgs.lionengine.editor.view.level;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The cells of a drag over a level (REQ-EDIT-015, ADR-0436): the cells the pointer crosses, a straight line between
 * two positions, or the rectangle from the press to the release; only the cells inside the level are kept. Thread: the
 * thread of the view.
 */
final class CellStroke
{
    /** The shift of the column in the key of a cell. */
    private static final int KEY_SHIFT = 32;

    /** The width of the level, in cells. */
    private int width;
    /** The height of the level, in cells. */
    private int height;
    /** The cell pressed, {@code null} without a drag. */
    private TileCell start;
    /** The last cell, {@code null} without a drag. */
    private TileCell end;
    /** {@code true} for a rectangle. */
    private boolean rectangle;
    /** The keys of the cells crossed, in order: the column in the high word, the row in the low word. */
    private final Set<Long> cells = new LinkedHashSet<>();

    /**
     * Creates an empty stroke.
     */
    CellStroke()
    {
        super();
    }

    /**
     * Starts a drag at a cell.
     *
     * @param levelWidth The width of the level, in cells.
     * @param levelHeight The height of the level, in cells.
     * @param tx The column pressed.
     * @param ty The row pressed.
     * @param area {@code true} for a rectangle, {@code false} for the cells crossed.
     */
    void begin(int levelWidth, int levelHeight, int tx, int ty, boolean area)
    {
        width = levelWidth;
        height = levelHeight;
        start = new TileCell(tx, ty);
        end = start;
        rectangle = area;
        cells.clear();
        add(tx, ty);
    }

    /**
     * Continues the drag to a cell: the cells of the line from the last one, or the corner of the rectangle.
     *
     * @param tx The column, any value.
     * @param ty The row, any value.
     */
    void drag(int tx, int ty)
    {
        if (start != null)
        {
            if (!rectangle)
            {
                line(tx, ty);
            }
            end = new TileCell(tx, ty);
        }
    }

    /**
     * Drops the drag.
     */
    void cancel()
    {
        start = null;
        end = null;
        cells.clear();
    }

    /**
     * Tells whether a drag is in progress.
     *
     * @return {@code true} from its start to its cancel.
     */
    boolean isActive()
    {
        return start != null;
    }

    /**
     * Returns the rectangle of the drag.
     *
     * @return The rectangle of cells from the press to the last cell, clipped to the level, from its bottom-left cell;
     *         {@code null} for a drag of the cells crossed, without a drag, or outside the level.
     */
    TileArea getRectangle()
    {
        TileArea area = null;
        if (rectangle && start != null)
        {
            area = TileArea.between(start, end, width, height);
        }
        return area;
    }

    /**
     * Returns the cells of the drag.
     *
     * @return The cells crossed in order, or the cells of the rectangle row by row from the bottom; a new list.
     */
    List<TileCell> getCells()
    {
        final List<TileCell> found = new ArrayList<>();
        final TileArea area = getRectangle();
        if (area != null)
        {
            for (int ty = area.ty(); ty < area.ty() + area.height(); ty++)
            {
                for (int tx = area.tx(); tx < area.tx() + area.width(); tx++)
                {
                    found.add(new TileCell(tx, ty));
                }
            }
        }
        else if (!rectangle)
        {
            for (final Long cell : cells)
            {
                found.add(new TileCell((int) (cell.longValue() >> KEY_SHIFT), (int) cell.longValue()));
            }
        }
        return found;
    }

    /**
     * Adds the cells of the line from the last cell to a cell.
     *
     * @param toX The column of the end of the line.
     * @param toY The row of the end of the line.
     */
    private void line(int toX, int toY)
    {
        int x = end.tx();
        int y = end.ty();
        final int dx = Math.abs(toX - x);
        final int dy = -Math.abs(toY - y);
        final int stepX = x < toX ? 1 : -1;
        final int stepY = y < toY ? 1 : -1;
        int error = dx + dy;
        while (x != toX || y != toY)
        {
            final int doubled = 2 * error;
            if (doubled >= dy)
            {
                error += dy;
                x += stepX;
            }
            if (doubled <= dx)
            {
                error += dx;
                y += stepY;
            }
            add(x, y);
        }
    }

    /**
     * Adds a cell inside the level.
     *
     * @param tx The column.
     * @param ty The row.
     */
    private void add(int tx, int ty)
    {
        if (tx >= 0 && ty >= 0 && tx < width && ty < height)
        {
            cells.add(Long.valueOf((long) tx << KEY_SHIFT | ty));
        }
    }
}
