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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Test {@link AtlasPacker} and {@link AtlasSkyline}: the order of the rectangles, the skyline placement, the pages and
 * their sizes (ADR-0228 decision 3, REQ-ATLAS-001).
 */
final class AtlasPackerTest
{
    /**
     * Tells whether two rectangles of a layout overlap.
     *
     * @param packer The layout.
     * @param first The first rectangle.
     * @param second The second rectangle.
     * @param widths The widths.
     * @param heights The heights.
     * @return {@code true} if they are on the same page and share a pixel.
     */
    private static boolean overlap(AtlasPacker packer, int first, int second, int[] widths, int[] heights)
    {
        final boolean samePage = packer.getPage(first) == packer.getPage(second);
        final boolean apartX = packer.getLeft(first) + widths[first] <= packer.getLeft(second)
                               || packer.getLeft(second) + widths[second] <= packer.getLeft(first);
        final boolean apartY = packer.getTop(first) + heights[first] <= packer.getTop(second)
                               || packer.getTop(second) + heights[second] <= packer.getTop(first);
        return samePage && !apartX && !apartY;
    }

    /**
     * The rectangles are placed by descending height, then descending width, then their order.
     */
    @Test
    void testOrder()
    {
        final int[] widths =
        {
            2, 5, 3, 5, 1
        };
        final int[] heights =
        {
            2, 4, 4, 4, 7
        };

        assertArrayEquals(new int[]
        {
            4, 1, 3, 2, 0
        }, AtlasPacker.order(widths, heights));
    }

    /**
     * No rectangle gives no page.
     */
    @Test
    void testEmpty()
    {
        final AtlasPacker packer = new AtlasPacker(new int[0], new int[0], 8);

        assertEquals(0, packer.getPageCount());
    }

    /**
     * Each rectangle goes to the lowest top edge of the skyline, then the leftmost, and the page is cut to them.
     */
    @Test
    void testSkyline()
    {
        final AtlasPacker packer = new AtlasPacker(new int[]
        {
            4, 4, 4
        }, new int[]
        {
            4, 4, 2
        }, 10);

        assertEquals(1, packer.getPageCount());
        assertEquals(0, packer.getLeft(0));
        assertEquals(0, packer.getTop(0));
        assertEquals(4, packer.getLeft(1));
        assertEquals(0, packer.getTop(1));
        assertEquals(0, packer.getLeft(2));
        assertEquals(4, packer.getTop(2));
        assertEquals(8, packer.getPageWidth(0));
        assertEquals(6, packer.getPageHeight(0));
    }

    /**
     * A lower rectangle fills the gap at the right of a higher one, on the lowest segment.
     */
    @Test
    void testLowestSegment()
    {
        final AtlasPacker packer = new AtlasPacker(new int[]
        {
            6, 4, 3
        }, new int[]
        {
            5, 2, 2
        }, 10);

        assertEquals(0, packer.getLeft(0));
        assertEquals(0, packer.getTop(0));
        assertEquals(6, packer.getLeft(1));
        assertEquals(0, packer.getTop(1));
        assertEquals(6, packer.getLeft(2));
        assertEquals(2, packer.getTop(2));
        assertEquals(10, packer.getPageWidth(0));
        assertEquals(5, packer.getPageHeight(0));
    }

    /**
     * A rectangle without room opens a new page; a later one goes to the first page with room.
     */
    @Test
    void testPages()
    {
        final AtlasPacker packer = new AtlasPacker(new int[]
        {
            3, 3, 1
        }, new int[]
        {
            3, 3, 1
        }, 4);

        assertEquals(2, packer.getPageCount());
        assertEquals(0, packer.getPage(0));
        assertEquals(1, packer.getPage(1));
        assertEquals(0, packer.getLeft(1));
        assertEquals(0, packer.getTop(1));
        assertEquals(0, packer.getPage(2));
        assertEquals(3, packer.getLeft(2));
        assertEquals(0, packer.getTop(2));
        assertEquals(4, packer.getPageWidth(0));
        assertEquals(3, packer.getPageHeight(0));
        assertEquals(3, packer.getPageWidth(1));
    }

    /**
     * A rectangle of the size of the page fills it.
     */
    @Test
    void testFullPage()
    {
        final AtlasPacker packer = new AtlasPacker(new int[]
        {
            4, 1
        }, new int[]
        {
            4, 1
        }, 4);

        assertEquals(2, packer.getPageCount());
        assertEquals(4, packer.getPageWidth(0));
        assertEquals(4, packer.getPageHeight(0));
        assertEquals(1, packer.getPage(1));
    }

    /**
     * Many rectangles of various sizes stay inside their pages, never overlap, and give the same layout twice.
     */
    @Test
    void testManyRectangles()
    {
        final int count = 60;
        final int size = 64;
        final int[] widths = new int[count];
        final int[] heights = new int[count];
        for (int i = 0; i < count; i++)
        {
            widths[i] = 1 + i * 7 % 23;
            heights[i] = 1 + i * 11 % 19;
        }
        final AtlasPacker packer = new AtlasPacker(widths, heights, size);
        final AtlasPacker again = new AtlasPacker(widths, heights, size);

        assertTrue(packer.getPageCount() > 1);
        for (int i = 0; i < count; i++)
        {
            final int page = packer.getPage(i);
            assertTrue(packer.getLeft(i) + widths[i] <= packer.getPageWidth(page));
            assertTrue(packer.getTop(i) + heights[i] <= packer.getPageHeight(page));
            assertTrue(packer.getPageWidth(page) <= size);
            assertTrue(packer.getPageHeight(page) <= size);
            assertEquals(page, again.getPage(i));
            assertEquals(packer.getLeft(i), again.getLeft(i));
            assertEquals(packer.getTop(i), again.getTop(i));
            for (int j = i + 1; j < count; j++)
            {
                assertFalse(overlap(packer, i, j, widths, heights), i + " and " + j);
            }
        }
    }
}
