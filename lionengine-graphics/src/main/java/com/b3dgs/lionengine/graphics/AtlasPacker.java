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

import java.util.ArrayList;
import java.util.List;

/**
 * Layout of rectangles in the pages of an atlas (ADR-0228 decision 3).
 *
 * <p>
 * The rectangles are sorted by descending height, then descending width, then their order; each one is placed in the
 * first page with room, on the skyline of the page ({@link AtlasSkyline}), a new page being opened when none has room.
 * The same rectangles in the same order give the same layout. Each page is cut to its rectangles. Load time only.
 * </p>
 */
final class AtlasPacker
{
    /**
     * Sorts the indices of rectangles by descending height, then descending width, then ascending index.
     *
     * @param widths The widths.
     * @param heights The heights.
     * @return The indices in placement order.
     */
    static int[] order(int[] widths, int[] heights)
    {
        final int[] order = new int[widths.length];
        for (int i = 0; i < order.length; i++)
        {
            int j = i;
            while (j > 0 && before(i, order[j - 1], widths, heights))
            {
                order[j] = order[j - 1];
                j--;
            }
            order[j] = i;
        }
        return order;
    }

    /**
     * Tells whether a rectangle is placed before another one of a lower index.
     *
     * @param index The rectangle.
     * @param other The other rectangle, of a lower index.
     * @param widths The widths.
     * @param heights The heights.
     * @return {@code true} if it is higher, or as high and wider.
     */
    private static boolean before(int index, int other, int[] widths, int[] heights)
    {
        final boolean higher = heights[index] > heights[other];
        final boolean wider = heights[index] == heights[other] && widths[index] > widths[other];
        return higher || wider;
    }

    /** The page of each rectangle. */
    private final int[] pages;
    /** The left edge of each rectangle in its page. */
    private final int[] lefts;
    /** The top edge of each rectangle in its page. */
    private final int[] tops;
    /** The skylines of the pages, in their order. */
    private final List<AtlasSkyline> skylines = new ArrayList<>();

    /**
     * Lays out rectangles in pages.
     *
     * @param widths The width of each rectangle, positive and at most the size of a page.
     * @param heights The height of each rectangle, positive and at most the size of a page.
     * @param size The size of a page on each side, in pixels (positive).
     */
    AtlasPacker(int[] widths, int[] heights, int size)
    {
        super();

        final int count = widths.length;
        pages = new int[count];
        lefts = new int[count];
        tops = new int[count];
        final int capacity = 2 * count + 1;
        final int[] order = order(widths, heights);
        for (int i = 0; i < count; i++)
        {
            final int index = order[i];
            final int width = widths[index];
            final int height = heights[index];
            int page = 0;
            while (page < skylines.size() && !skylines.get(page).find(width, height))
            {
                page++;
            }
            if (page == skylines.size())
            {
                final AtlasSkyline skyline = new AtlasSkyline(size, capacity);
                skyline.find(width, height);
                skylines.add(skyline);
            }
            final AtlasSkyline skyline = skylines.get(page);
            pages[index] = page;
            lefts[index] = skyline.getFoundX();
            tops[index] = skyline.getFoundY();
            skyline.place(width, height);
        }
    }

    /**
     * Returns the number of pages.
     *
     * @return The number of pages, {@code 0} without rectangle.
     */
    int getPageCount()
    {
        return skylines.size();
    }

    /**
     * Returns the width of a page, cut to its rectangles.
     *
     * @param page The page index.
     * @return The width in pixels.
     */
    int getPageWidth(int page)
    {
        return skylines.get(page).getUsedWidth();
    }

    /**
     * Returns the height of a page, cut to its rectangles.
     *
     * @param page The page index.
     * @return The height in pixels.
     */
    int getPageHeight(int page)
    {
        return skylines.get(page).getUsedHeight();
    }

    /**
     * Returns the page of a rectangle.
     *
     * @param index The rectangle index, in the order given.
     * @return The page index.
     */
    int getPage(int index)
    {
        return pages[index];
    }

    /**
     * Returns the left edge of a rectangle in its page.
     *
     * @param index The rectangle index, in the order given.
     * @return The left edge in pixels.
     */
    int getLeft(int index)
    {
        return lefts[index];
    }

    /**
     * Returns the top edge of a rectangle in its page.
     *
     * @param index The rectangle index, in the order given.
     * @return The top edge in pixels.
     */
    int getTop(int index)
    {
        return tops[index];
    }
}
