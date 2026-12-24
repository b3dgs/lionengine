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
package com.b3dgs.lionengine.showcase.fell.app.figure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests the bounces kept for a step.
 */
final class BouncesTest
{
    /** Bounces. */
    private final Bounces bounces = new Bounces();

    /**
     * Creates the test.
     */
    BouncesTest()
    {
        super();
    }

    /**
     * The bounces are read in order, up to the room there is, and forgotten.
     */
    @Test
    void testBounces()
    {
        for (int i = 0; i < 12; i++)
        {
            bounces.add(i, i / 12.0, i == 1);
        }

        assertEquals(8, bounces.getCount());
        assertEquals(1.0, bounces.getX(1));
        assertEquals(1.0 / 12.0, bounces.getStrength(1));
        assertTrue(bounces.isHead(1));
        assertFalse(bounces.isHead(2));

        bounces.clear();
        assertEquals(0, bounces.getCount());
    }

    /**
     * A bounce that did not happen is refused.
     */
    @Test
    void testRange()
    {
        bounces.add(0.0, 1.0, false);

        assertThrows(IndexOutOfBoundsException.class, () -> bounces.getX(1));
        assertThrows(IndexOutOfBoundsException.class, () -> bounces.isHead(-1));
    }
}
