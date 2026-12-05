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
 * Tests of the pool of shots in flight: the entries filled in turn, the flight along a direction, the end of a shot at
 * the end of its range or when stopped (REQ-DOC-001, ADR-0185).
 */
final class ShotsTest
{
    /** Tolerance of the positions, in meters. */
    private static final double DELTA = 1.0e-9;

    /** The shots. */
    private final Shots shots = new Shots();

    /**
     * Creates the test.
     */
    ShotsTest()
    {
        super();
    }

    /**
     * A new pool holds no shot.
     */
    @Test
    void testEmpty()
    {
        for (int i = 0; i < Shots.COUNT; i++)
        {
            assertFalse(shots.isActive(i));
        }
    }

    /**
     * A shot is stored in the first free entry with its place, its direction, its damage and its kind.
     */
    @Test
    void testAdd()
    {
        shots.add(2.0, 3.0, 0.0, 1.0, 9, false);
        shots.add(4.0, 5.0, -1.0, 0.0, 12, true);

        assertTrue(shots.isActive(0));
        assertEquals(2.0, shots.getX(0), DELTA);
        assertEquals(3.0, shots.getY(0), DELTA);
        assertEquals(0.0, shots.getDirectionX(0), DELTA);
        assertEquals(1.0, shots.getDirectionY(0), DELTA);
        assertEquals(9, shots.getDamage(0));
        assertFalse(shots.isBolt(0));
        assertTrue(shots.isActive(1));
        assertEquals(4.0, shots.getX(1), DELTA);
        assertEquals(5.0, shots.getY(1), DELTA);
        assertEquals(-1.0, shots.getDirectionX(1), DELTA);
        assertEquals(12, shots.getDamage(1));
        assertTrue(shots.isBolt(1));
        assertFalse(shots.isActive(2));
    }

    /**
     * Once the pool is full, the next shot takes the entry of the oldest one.
     */
    @Test
    void testFull()
    {
        for (int i = 0; i < Shots.COUNT; i++)
        {
            shots.add(i, 0.0, 1.0, 0.0, i, false);
        }
        for (int i = 0; i < Shots.COUNT; i++)
        {
            assertTrue(shots.isActive(i));
            assertEquals(i, shots.getDamage(i));
        }

        shots.add(50.0, 1.0, 1.0, 0.0, 77, true);

        assertEquals(77, shots.getDamage(0));
        assertEquals(50.0, shots.getX(0), DELTA);
        assertTrue(shots.isBolt(0));
        assertEquals(1, shots.getDamage(1));
        for (int i = 0; i < Shots.COUNT; i++)
        {
            assertTrue(shots.isActive(i));
        }
    }

    /**
     * A shot moves along its direction by the distance given, and ends once the whole range is flown.
     */
    @Test
    void testAdvance()
    {
        shots.add(1.0, 1.0, 0.6, 0.8, 5, false);

        shots.advance(0, 2.0);

        assertTrue(shots.isActive(0));
        assertEquals(2.2, shots.getX(0), DELTA);
        assertEquals(2.6, shots.getY(0), DELTA);

        shots.advance(0, Tuning.SHOT_RANGE - 2.0 - 0.5);
        assertTrue(shots.isActive(0));

        shots.advance(0, 0.5);
        assertFalse(shots.isActive(0));
    }

    /**
     * A shot that is stopped ends at once and leaves the others alone.
     */
    @Test
    void testStop()
    {
        shots.add(1.0, 1.0, 1.0, 0.0, 5, false);
        shots.add(2.0, 1.0, 1.0, 0.0, 5, false);

        shots.stop(0);

        assertFalse(shots.isActive(0));
        assertTrue(shots.isActive(1));
    }

    /**
     * Clearing ends every shot and the next one is stored in the first entry again.
     */
    @Test
    void testClear()
    {
        shots.add(1.0, 1.0, 1.0, 0.0, 5, false);
        shots.add(2.0, 1.0, 1.0, 0.0, 6, false);

        shots.clear();

        assertFalse(shots.isActive(0));
        assertFalse(shots.isActive(1));
        shots.add(3.0, 1.0, 1.0, 0.0, 7, false);
        assertTrue(shots.isActive(0));
        assertEquals(7, shots.getDamage(0));
        assertFalse(shots.isActive(1));
    }
}
