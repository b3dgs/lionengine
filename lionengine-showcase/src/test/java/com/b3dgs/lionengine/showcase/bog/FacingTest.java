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
package com.b3dgs.lionengine.showcase.bog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests of the facing of a unit (real-time-strategy.md, "Files and formats"): eight sectors of 45 degrees around the
 * direction of a move, each drawn by one of the five sides of a sheet, the three sides to the left mirrored.
 */
final class FacingTest
{
    /** The rank of the side drawn of each facing, in their order: down, down-side, side, up-side, up. */
    private static final int[] DRAWN =
    {
        2, 3, 4, 3, 2, 1, 0, 1
    };

    /**
     * Each direction falls in its sector, ties at the middle of a sector included.
     */
    @Test
    void testOf()
    {
        assertSame(Facing.RIGHT, Facing.of(1.0, 0.0));
        assertSame(Facing.UP_RIGHT, Facing.of(1.0, 1.0));
        assertSame(Facing.UP, Facing.of(0.0, 1.0));
        assertSame(Facing.UP_LEFT, Facing.of(-1.0, 1.0));
        assertSame(Facing.LEFT, Facing.of(-1.0, 0.0));
        assertSame(Facing.DOWN_LEFT, Facing.of(-1.0, -1.0));
        assertSame(Facing.DOWN, Facing.of(0.0, -1.0));
        assertSame(Facing.DOWN_RIGHT, Facing.of(1.0, -1.0));
        assertSame(Facing.RIGHT, Facing.of(1.0, 0.3));
        assertSame(Facing.RIGHT, Facing.of(1.0, -0.3));
        assertSame(Facing.UP, Facing.of(0.3, 1.0));
    }

    /**
     * Each facing is drawn by the side of its row, the left ones mirrored from the right ones.
     */
    @Test
    void testDrawn()
    {
        for (final Facing facing : Facing.values())
        {
            assertEquals(DRAWN[facing.ordinal()], facing.getView(), facing::name);
            assertTrue(facing.getView() >= 0 && facing.getView() < Facing.DRAWN);
        }
        assertTrue(Facing.LEFT.isMirrored());
        assertTrue(Facing.UP_LEFT.isMirrored());
        assertTrue(Facing.DOWN_LEFT.isMirrored());
        assertFalse(Facing.RIGHT.isMirrored());
        assertFalse(Facing.UP.isMirrored());
        assertFalse(Facing.DOWN.isMirrored());
        assertEquals(Facing.RIGHT.getView(), Facing.LEFT.getView());
        assertEquals(Facing.UP_RIGHT.getView(), Facing.UP_LEFT.getView());
        assertEquals(Facing.DOWN_RIGHT.getView(), Facing.DOWN_LEFT.getView());
    }
}
