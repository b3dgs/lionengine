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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Test of {@link PageArea} and {@link PageHandle}: what a drag holds and the rectangle it gives (ADR-0594).
 */
final class PageAreaTest
{
    /** A rectangle, from (20, 30) to (100, 50). */
    private static final PageArea AREA = new PageArea(20, 30, 80, 20);
    /** How far an edge is held. */
    private static final double REACH = 3.0;

    /**
     * Tests the handle under a point.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param handle The handle.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "60, 40, BODY", "20, 40, LEFT", "18, 40, LEFT", "101, 40, RIGHT", "60, 30, TOP", "60, 52, BOTTOM",
        "20, 30, TOP_LEFT", "102, 28, TOP_RIGHT", "18, 52, BOTTOM_LEFT", "100, 50, BOTTOM_RIGHT"
    })
    void testFind(double x, double y, PageHandle handle)
    {
        assertEquals(handle, PageHandle.find(AREA, x, y, REACH));
    }

    /**
     * Tests the points that hold nothing, and a small rectangle, which can still be moved by its middle.
     */
    @Test
    void testFindNone()
    {
        assertNull(PageHandle.find(AREA, 10.0, 40.0, REACH));
        assertNull(PageHandle.find(AREA, 60.0, 60.0, REACH));
        assertEquals(PageHandle.BODY, PageHandle.find(new PageArea(0, 0, 4, 4), 2.0, 2.0, REACH));
    }

    /**
     * Tests the rectangle a drag gives.
     *
     * @param handle The handle.
     * @param moveX The horizontal move.
     * @param moveY The vertical move.
     * @param grid The step of the grid.
     * @param x The left edge expected.
     * @param y The top edge expected.
     * @param width The width expected.
     * @param height The height expected.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "BODY, 7, -4, 1, 27, 26, 80, 20", "BODY, 7, 0, 8, 24, 30, 80, 20", "LEFT, 10, 9, 1, 30, 30, 70, 20",
        "LEFT, 500, 0, 1, 99, 30, 1, 20", "RIGHT, -500, 0, 1, 20, 30, 1, 20", "RIGHT, 3, 0, 8, 20, 30, 84, 20",
        "TOP, 0, -10, 1, 20, 20, 80, 30", "TOP, 0, 99, 1, 20, 49, 80, 1", "BOTTOM_RIGHT, 5, 6, 1, 20, 30, 85, 26",
        "TOP_LEFT, -20, -30, 1, 0, 0, 100, 50", "BODY, 0.2, 0.4, 16, 20, 30, 80, 20"
    })
    void testDrag(PageHandle handle, double moveX, double moveY, int grid, int x, int y, int width, int height)
    {
        assertEquals(new PageArea(x, y, width, height), AREA.drag(handle, moveX, moveY, grid));
    }

    /**
     * Tests the place of a new widget: under the last one, else in the middle.
     */
    @Test
    void testAfter()
    {
        assertEquals(new PageArea(112, 83, 96, 14), PageArea.after(List.of(), 320, 180));
        assertEquals(new PageArea(20, 54, 80, 20), PageArea.after(List.of(new PageArea(0, 0, 9, 9), AREA), 320, 180));
        assertEquals(new PageArea(120, 26, 80, 20), PageArea.after(List.of(AREA), 320, 73));
    }
}
