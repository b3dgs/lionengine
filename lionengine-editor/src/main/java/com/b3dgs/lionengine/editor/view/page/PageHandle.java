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
package com.b3dgs.lionengine.editor.view.page;

/**
 * The part of a widget a drag holds: its body, which moves it, or an edge or a corner, which resizes it.
 *
 * @since 11.0.0
 */
public enum PageHandle
{
    /** The whole widget, moved. */
    BODY(0, 0),
    /** The left edge. */
    LEFT(-1, 0),
    /** The right edge. */
    RIGHT(1, 0),
    /** The top edge. */
    TOP(0, -1),
    /** The bottom edge. */
    BOTTOM(0, 1),
    /** The top left corner. */
    TOP_LEFT(-1, -1),
    /** The top right corner. */
    TOP_RIGHT(1, -1),
    /** The bottom left corner. */
    BOTTOM_LEFT(-1, 1),
    /** The bottom right corner. */
    BOTTOM_RIGHT(1, 1);

    /** The part of a size an edge holds at most inside the rectangle: one over this. */
    private static final double INSIDE = 4.0;
    /** The side of a position out of the rectangle. */
    private static final int OUTSIDE = 2;
    /** The handles, once. */
    private static final PageHandle[] ALL = values();

    /**
     * Finds the handle under a point.
     *
     * @param area The rectangle of the widget.
     * @param x The horizontal position, in pixels of the frame.
     * @param y The vertical position, in pixels of the frame.
     * @param reach How far from an edge, inside or outside the rectangle, the edge is still held, in pixels of the
     *            frame.
     * @return The handle, {@code null} if the point is out of all of them.
     */
    public static PageHandle find(PageArea area, double x, double y, double reach)
    {
        final int across = side(x, area.x(), area.width(), reach);
        final int down = side(y, area.y(), area.height(), reach);
        PageHandle found = null;
        for (final PageHandle handle : ALL)
        {
            if (handle.horizontal == across && handle.vertical == down)
            {
                found = handle;
            }
        }
        return found;
    }

    /**
     * Tells which edge of a side a position is near.
     *
     * @param position The position.
     * @param start The first edge.
     * @param size The distance to the second edge.
     * @param reach How far an edge is held, at most a quarter of the size inside the rectangle so that a small one can
     *            still be moved.
     * @return {@code -1} for the first edge, {@code 1} for the second, {@code 0} between them, another value outside.
     */
    private static int side(double position, int start, int size, double reach)
    {
        final double inside = Math.min(reach, size / INSIDE);
        final double at = position - start;
        final int side;
        if (at < -reach || at > size + reach)
        {
            side = OUTSIDE;
        }
        else if (at < inside)
        {
            side = -1;
        }
        else
        {
            side = at > size - inside ? 1 : 0;
        }
        return side;
    }

    /** The edge it holds: {@code -1} the left one, {@code 1} the right one, {@code 0} none. */
    private final int horizontal;
    /** The edge it holds: {@code -1} the top one, {@code 1} the bottom one, {@code 0} none. */
    private final int vertical;

    /**
     * Creates the handle.
     *
     * @param horizontal The left or right edge it holds.
     * @param vertical The top or bottom edge it holds.
     */
    PageHandle(int horizontal, int vertical)
    {
        this.horizontal = horizontal;
        this.vertical = vertical;
    }

    /**
     * Returns the edge it holds across.
     *
     * @return {@code -1} for the left one, {@code 1} for the right one, {@code 0} for none.
     */
    public int getHorizontal()
    {
        return horizontal;
    }

    /**
     * Returns the edge it holds down.
     *
     * @return {@code -1} for the top one, {@code 1} for the bottom one, {@code 0} for none.
     */
    public int getVertical()
    {
        return vertical;
    }
}
