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

/**
 * Skyline of one page of an atlas: the top edge of the free space under each column, as segments from the left edge,
 * and the placement of rectangles on it at the lowest top edge, then the leftmost (ADR-0228 decision 3).
 *
 * <p>
 * Image coordinates: {@code x} grows to the right and {@code y} downward from the top-left corner of the page; a
 * rectangle is placed on the skyline, its top edge at the lowest segment top under it, so the free space fills from
 * the top of the page. The segments cover the whole width of the page, from left to right, and two neighbors never
 * share their top edge. Load time only: never on a frame path.
 * </p>
 */
final class AtlasSkyline
{
    /** No segment found. */
    private static final int NONE = -1;

    /** Size of the page on each side, in pixels. */
    private final int size;
    /** Left edge of each segment. */
    private final int[] segmentX;
    /** Top edge of the free space of each segment. */
    private final int[] segmentY;
    /** Width of each segment. */
    private final int[] segmentWidth;
    /** Number of segments. */
    private int count;
    /** Right edge of the rectangles placed, {@code 0} for none. */
    private int usedWidth;
    /** Bottom edge of the rectangles placed, {@code 0} for none. */
    private int usedHeight;
    /** Index of the first segment under the place found, {@link #NONE} for none. */
    private int foundIndex = NONE;
    /** Left edge of the place found. */
    private int foundX;
    /** Top edge of the place found. */
    private int foundY;

    /**
     * Creates the skyline of an empty page.
     *
     * @param size The size of the page on each side, in pixels (positive).
     * @param capacity The largest number of segments, at least twice the number of rectangles plus one.
     */
    AtlasSkyline(int size, int capacity)
    {
        super();

        this.size = size;
        segmentX = new int[capacity];
        segmentY = new int[capacity];
        segmentWidth = new int[capacity];
        segmentWidth[0] = size;
        count = 1;
    }

    /**
     * Finds the place of a rectangle: the lowest top edge, then the leftmost.
     *
     * @param width The width of the rectangle, at most the size of the page.
     * @param height The height of the rectangle, at most the size of the page.
     * @return {@code true} if the rectangle fits on the page; the place is then the one {@link #place(int, int)} uses.
     */
    boolean find(int width, int height)
    {
        foundIndex = NONE;
        foundY = size;
        for (int i = 0; i < count && segmentX[i] + width <= size; i++)
        {
            final int y = top(i, width);
            if (y + height <= size && y < foundY)
            {
                foundIndex = i;
                foundX = segmentX[i];
                foundY = y;
            }
        }
        return foundIndex != NONE;
    }

    /**
     * Places a rectangle at the place found by the last {@link #find(int, int)} that returned {@code true}.
     *
     * @param width The width of the rectangle, the one given to {@link #find(int, int)}.
     * @param height The height of the rectangle, the one given to {@link #find(int, int)}.
     */
    void place(int width, int height)
    {
        final int right = foundX + width;
        int end = foundIndex;
        while (end < count && segmentX[end] + segmentWidth[end] <= right)
        {
            end++;
        }
        if (end < count && segmentX[end] < right)
        {
            segmentWidth[end] -= right - segmentX[end];
            segmentX[end] = right;
        }
        final int next = foundIndex + 1;
        System.arraycopy(segmentX, end, segmentX, next, count - end);
        System.arraycopy(segmentY, end, segmentY, next, count - end);
        System.arraycopy(segmentWidth, end, segmentWidth, next, count - end);
        count += next - end;
        segmentX[foundIndex] = foundX;
        segmentY[foundIndex] = foundY + height;
        segmentWidth[foundIndex] = width;
        merge();
        usedWidth = Math.max(usedWidth, right);
        usedHeight = Math.max(usedHeight, foundY + height);
        foundIndex = NONE;
    }

    /**
     * Returns the left edge of the place found.
     *
     * @return The left edge, in pixels from the left edge of the page.
     */
    int getFoundX()
    {
        return foundX;
    }

    /**
     * Returns the top edge of the place found.
     *
     * @return The top edge, in pixels from the top edge of the page.
     */
    int getFoundY()
    {
        return foundY;
    }

    /**
     * Returns the width of the page cut to the rectangles placed.
     *
     * @return The right edge of the rectangles, {@code 0} for none.
     */
    int getUsedWidth()
    {
        return usedWidth;
    }

    /**
     * Returns the height of the page cut to the rectangles placed.
     *
     * @return The bottom edge of the rectangles, {@code 0} for none.
     */
    int getUsedHeight()
    {
        return usedHeight;
    }

    /**
     * Returns the top edge under a rectangle whose left edge is the one of a segment: the lowest free space under all
     * its columns.
     *
     * @param index The first segment under the rectangle.
     * @param width The width of the rectangle, which ends inside the page.
     * @return The top edge of the rectangle.
     */
    private int top(int index, int width)
    {
        int y = 0;
        int remaining = width;
        int i = index;
        while (remaining > 0)
        {
            y = Math.max(y, segmentY[i]);
            remaining -= segmentWidth[i];
            i++;
        }
        return y;
    }

    /**
     * Merges the neighbor segments of the same top edge.
     */
    private void merge()
    {
        int kept = 0;
        for (int i = 1; i < count; i++)
        {
            if (segmentY[i] == segmentY[kept])
            {
                segmentWidth[kept] += segmentWidth[i];
            }
            else
            {
                kept++;
                segmentX[kept] = segmentX[i];
                segmentY[kept] = segmentY[i];
                segmentWidth[kept] = segmentWidth[i];
            }
        }
        count = kept + 1;
    }
}
