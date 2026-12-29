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

import java.util.List;

import com.b3dgs.lionengine.ui.Widget;

/**
 * A rectangle of a page, in pixels of the logical frame from its top left corner.
 *
 * @param x The left edge.
 * @param y The top edge.
 * @param width The width, positive.
 * @param height The height, positive.
 * @since 11.0.0
 */
public record PageArea(int x, int y, int width, int height)
{
    /** Pixels between a new widget and the one over it. */
    private static final int GAP = 4;
    /** The width of the first widget of a page. */
    private static final int NEW_WIDTH = 96;
    /** The height of the first widget of a page. */
    private static final int NEW_HEIGHT = 14;

    /**
     * Returns the rectangle of a new widget: under the last one, with its size, or in the middle of the frame when
     * there is none or no room left.
     *
     * @param areas The rectangles of the widgets of the page, in its order.
     * @param frameWidth The width of the logical frame.
     * @param frameHeight The height of the logical frame.
     * @return The rectangle.
     */
    public static PageArea after(List<PageArea> areas, int frameWidth, int frameHeight)
    {
        final PageArea last = areas.isEmpty() ? new PageArea(0, frameHeight, NEW_WIDTH, NEW_HEIGHT)
                                              : areas.get(areas.size() - 1);
        final int below = last.y + last.height + GAP;
        final PageArea area;
        if (below + last.height > frameHeight)
        {
            area = new PageArea((frameWidth - last.width) / 2,
                                (frameHeight - last.height) / 2,
                                last.width,
                                last.height);
        }
        else
        {
            area = new PageArea(last.x, below, last.width, last.height);
        }
        return area;
    }

    /**
     * Returns the rectangle of a widget.
     *
     * @param widget The widget.
     * @return Its rectangle.
     */
    public static PageArea of(Widget widget)
    {
        return new PageArea(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight());
    }

    /**
     * Returns the rectangle a drag gives. The edges it holds move with the pointer and stop on the grid; an edge never
     * passes the other one, and an axis the pointer did not move along is left as it is.
     *
     * @param handle What the drag holds.
     * @param moveX The horizontal move since the press, in pixels.
     * @param moveY The vertical move since the press, in pixels.
     * @param grid The step of the grid, in pixels, {@code 1} for each pixel.
     * @return The rectangle.
     */
    public PageArea drag(PageHandle handle, double moveX, double moveY, int grid)
    {
        final boolean body = handle == PageHandle.BODY;
        final Span across = new Span(x, x + width).drag(handle.getHorizontal(), body, moveX, grid);
        final Span down = new Span(y, y + height).drag(handle.getVertical(), body, moveY, grid);
        return new PageArea(across.start(), down.start(), across.getSize(), down.getSize());
    }

    /**
     * The two edges of an axis.
     *
     * @param start The first edge.
     * @param end The second edge.
     */
    private record Span(int start, int end)
    {
        /**
         * Rounds a position to a grid.
         *
         * @param position The position.
         * @param grid The step of the grid.
         * @return The nearest position of the grid.
         */
        private static int snap(double position, int grid)
        {
            return (int) Math.round(position / grid) * grid;
        }

        /**
         * Returns the distance between the edges.
         *
         * @return The distance.
         */
        int getSize()
        {
            return end - start;
        }

        /**
         * Returns the edges a drag gives.
         *
         * @param edge The edge held: negative for the first one, positive for the second one.
         * @param body {@code true} if both are held.
         * @param move The move of the pointer.
         * @param grid The step of the grid.
         * @return The edges.
         */
        Span drag(int edge, boolean body, double move, int grid)
        {
            int first = start;
            int second = end;
            if (Math.round(move) != 0L)
            {
                if (body)
                {
                    first = snap(start + move, grid);
                    second = first + getSize();
                }
                else if (edge < 0)
                {
                    first = Math.min(snap(start + move, grid), end - 1);
                }
                else if (edge > 0)
                {
                    second = Math.max(snap(end + move, grid), start + 1);
                }
            }
            return new Span(first, second);
        }
    }
}
