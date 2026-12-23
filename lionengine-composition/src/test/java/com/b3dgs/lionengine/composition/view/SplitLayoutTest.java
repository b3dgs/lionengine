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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.render.Viewport;

/**
 * Tests {@link SplitLayout}: the viewports of each layout with even and odd frame sizes, the odd pixel to the right or
 * bottom view, the frame covered without gap or overlap, the refusals (ADR-0146 decision 5, ADR-0149, REQ-MP-001).
 */
final class SplitLayoutTest
{
    /** Even frame width. */
    private static final int WIDTH = 320;
    /** Even frame height. */
    private static final int HEIGHT = 180;
    /** Odd frame width. */
    private static final int ODD_WIDTH = 321;
    /** Odd frame height. */
    private static final int ODD_HEIGHT = 181;
    /** Largest frame side of the coverage test. */
    private static final int COVERAGE_SIDE = 9;

    /**
     * Returns the viewports of a layout.
     *
     * @param layout The layout.
     * @param width The frame width.
     * @param height The frame height.
     * @return The viewports, in view order.
     */
    private static List<Viewport> viewports(SplitLayout layout, int width, int height)
    {
        final Viewport[] viewports = new Viewport[layout.getViewCount()];
        for (int i = 0; i < viewports.length; i++)
        {
            viewports[i] = layout.getViewport(i, width, height);
        }
        return List.of(viewports);
    }

    /**
     * Two views side by side: halves of the width, the odd pixel to the right view.
     */
    @Test
    void testSideBySide()
    {
        assertEquals(2, SplitLayout.SIDE_BY_SIDE.getViewCount());
        assertEquals(List.of(new Viewport(0, 0, 160, HEIGHT), new Viewport(160, 0, 160, HEIGHT)),
                     viewports(SplitLayout.SIDE_BY_SIDE, WIDTH, HEIGHT));
        assertEquals(List.of(new Viewport(0, 0, 160, ODD_HEIGHT), new Viewport(160, 0, 161, ODD_HEIGHT)),
                     viewports(SplitLayout.SIDE_BY_SIDE, ODD_WIDTH, ODD_HEIGHT));
    }

    /**
     * Two views stacked: halves of the height, the odd pixel to the bottom view.
     */
    @Test
    void testStacked()
    {
        assertEquals(2, SplitLayout.STACKED.getViewCount());
        assertEquals(List.of(new Viewport(0, 0, WIDTH, 90), new Viewport(0, 90, WIDTH, 90)),
                     viewports(SplitLayout.STACKED, WIDTH, HEIGHT));
        assertEquals(List.of(new Viewport(0, 0, ODD_WIDTH, 90), new Viewport(0, 90, ODD_WIDTH, 91)),
                     viewports(SplitLayout.STACKED, ODD_WIDTH, ODD_HEIGHT));
    }

    /**
     * Four quarters, row by row from the top-left, the odd pixels to the right column and the bottom row.
     */
    @Test
    void testQuarters()
    {
        assertEquals(4, SplitLayout.QUARTERS.getViewCount());
        assertEquals(List.of(new Viewport(0, 0, 160, 90),
                             new Viewport(160, 0, 160, 90),
                             new Viewport(0, 90, 160, 90),
                             new Viewport(160, 90, 160, 90)),
                     viewports(SplitLayout.QUARTERS, WIDTH, HEIGHT));
        assertEquals(List.of(new Viewport(0, 0, 160, 90),
                             new Viewport(160, 0, 161, 90),
                             new Viewport(0, 90, 160, 91),
                             new Viewport(160, 90, 161, 91)),
                     viewports(SplitLayout.QUARTERS, ODD_WIDTH, ODD_HEIGHT));
    }

    /**
     * The smallest frames give views of one pixel.
     */
    @Test
    void testSmallestFrame()
    {
        assertEquals(new Viewport(1, 0, 1, 1), SplitLayout.SIDE_BY_SIDE.getViewport(1, 2, 1));
        assertEquals(new Viewport(0, 1, 1, 1), SplitLayout.STACKED.getViewport(1, 1, 2));
        assertEquals(new Viewport(1, 1, 1, 1), SplitLayout.QUARTERS.getViewport(3, 2, 2));
    }

    /**
     * For every frame size up to {@value #COVERAGE_SIDE} pixels, the viewports cover each pixel of the frame exactly
     * once.
     *
     * @param layout The layout.
     */
    @ParameterizedTest
    @EnumSource(SplitLayout.class)
    void testCoverage(SplitLayout layout)
    {
        for (int width = 2; width <= COVERAGE_SIDE; width++)
        {
            for (int height = 2; height <= COVERAGE_SIDE; height++)
            {
                final int[] covered = new int[width * height];
                for (final Viewport viewport : viewports(layout, width, height))
                {
                    cover(covered, width, viewport);
                }
                for (final int count : covered)
                {
                    assertEquals(1, count, layout + " " + width + 'x' + height);
                }
            }
        }
    }

    /**
     * Counts the pixels of a viewport.
     *
     * @param covered The count of each pixel of the frame.
     * @param width The frame width.
     * @param viewport The viewport.
     */
    private static void cover(int[] covered, int width, Viewport viewport)
    {
        for (int y = viewport.y(); y < viewport.y() + viewport.height(); y++)
        {
            for (int x = viewport.x(); x < viewport.x() + viewport.width(); x++)
            {
                covered[y * width + x]++;
            }
        }
    }

    /**
     * An index outside the layout and a frame too small are refused.
     *
     * @param layout The layout.
     */
    @ParameterizedTest
    @EnumSource(SplitLayout.class)
    void testRefused(SplitLayout layout)
    {
        final int count = layout.getViewCount();
        assertThrows(IllegalArgumentException.class, () -> layout.getViewport(-1, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> layout.getViewport(count, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> layout.getViewport(0, 0, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> layout.getViewport(0, WIDTH, 0));
        assertTrue(count >= 2);
    }

    /**
     * A frame one pixel too narrow or too low for the layout is refused.
     */
    @Test
    void testTooSmall()
    {
        assertThrows(IllegalArgumentException.class, () -> SplitLayout.SIDE_BY_SIDE.getViewport(0, 1, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> SplitLayout.STACKED.getViewport(0, WIDTH, 1));
        assertThrows(IllegalArgumentException.class, () -> SplitLayout.QUARTERS.getViewport(0, 1, 2));
        assertThrows(IllegalArgumentException.class, () -> SplitLayout.QUARTERS.getViewport(0, 2, 1));
    }
}
