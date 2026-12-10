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
package com.b3dgs.lionengine.showcase;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Tests {@link MenuFrame}.
 */
final class MenuFrameTest
{
    /** The frame of a menu with the labels at 100 and the values at 400. */
    private static final MenuFrame FRAME = MenuFrame.create(new MenuLayout(2, 100, 20, 100, 400), 80, 340, 0, 0.5F, 3);

    /**
     * The frame spans the labels and the values with their margin, from above the heading.
     */
    @Test
    void testEdges()
    {
        assertEquals(100 - MenuFrame.SIDE, FRAME.getLeft());
        assertEquals(400 + MenuFrame.SIDE, FRAME.getRight());
        assertEquals(80 - MenuFrame.MARGIN, FRAME.getTop());
    }

    /**
     * The bottom is a margin under the rows, and never reaches the margin above the help line.
     */
    @Test
    void testBottom()
    {
        assertEquals(250 + MenuFrame.MARGIN, FRAME.getBottom(250));
        assertEquals(340 - MenuFrame.MARGIN, FRAME.getBottom(400));
    }
}
