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
package com.b3dgs.lionengine.showcase.hollow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests of the sides a fighter faces: the side of a direction and the mirrored left (REQ-DOC-001, ADR-0183).
 */
final class FacingTest
{
    /**
     * Creates the test.
     */
    FacingTest()
    {
        super();
    }

    /**
     * Each side covers 45 degrees. A zero direction faces right.
     */
    @Test
    void testOf()
    {
        assertEquals(Facing.RIGHT, Facing.of(1.0, 0.0));
        assertEquals(Facing.LEFT, Facing.of(-1.0, 0.0));
        assertEquals(Facing.UP, Facing.of(0.0, 1.0));
        assertEquals(Facing.DOWN, Facing.of(0.0, -1.0));
        assertEquals(Facing.RIGHT, Facing.of(1.0, 0.41));
        assertEquals(Facing.UP_RIGHT, Facing.of(1.0, 0.42));
        assertEquals(Facing.UP_RIGHT, Facing.of(0.42, 1.0));
        assertEquals(Facing.UP, Facing.of(0.41, 1.0));
        assertEquals(Facing.UP_RIGHT, Facing.of(1.0, 1.0));
        assertEquals(Facing.UP_LEFT, Facing.of(-1.0, 1.0));
        assertEquals(Facing.DOWN_RIGHT, Facing.of(1.0, -1.0));
        assertEquals(Facing.DOWN_LEFT, Facing.of(-1.0, -1.0));
        assertEquals(Facing.RIGHT, Facing.of(0.0, 0.0));
    }

    /**
     * The sheets draw five views and mirror the three rightward views.
     */
    @Test
    void testLabels()
    {
        assertEquals("down", Facing.DOWN.getLabel());
        assertEquals("side", Facing.RIGHT.getLabel());
        assertEquals("up", Facing.UP.getLabel());
        assertEquals(Facing.RIGHT.getLabel(), Facing.LEFT.getLabel());
        assertEquals(Facing.UP_RIGHT.getLabel(), Facing.UP_LEFT.getLabel());
        assertEquals(Facing.DOWN_RIGHT.getLabel(), Facing.DOWN_LEFT.getLabel());
        assertTrue(Facing.UP_LEFT.isMirrored());
        assertTrue(Facing.DOWN_LEFT.isMirrored());
        assertFalse(Facing.UP_RIGHT.isMirrored());
        assertFalse(Facing.DOWN_RIGHT.isMirrored());
        assertTrue(Facing.LEFT.isMirrored());
        assertFalse(Facing.RIGHT.isMirrored());
        assertFalse(Facing.UP.isMirrored());
        assertFalse(Facing.DOWN.isMirrored());
    }
}
