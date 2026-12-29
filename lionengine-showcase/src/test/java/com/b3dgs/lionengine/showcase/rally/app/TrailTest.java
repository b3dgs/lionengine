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
package com.b3dgs.lionengine.showcase.rally.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.showcase.rally.Tuning;

/**
 * Test {@link Trail}: the positions follow the ball step by step, the length grows with the speed, the copies fade.
 */
final class TrailTest
{
    /** Precision of the computed values. */
    private static final double DELTA = 1.0e-9;

    /**
     * Records positions along a line.
     *
     * @param trail The trail.
     * @param steps The steps to record, the position of a step being its number.
     */
    private static void addSteps(Trail trail, int steps)
    {
        for (int i = 1; i <= steps; i++)
        {
            trail.add(i, i * 2.0);
        }
    }

    /**
     * The positions are the last ones, the newest first.
     */
    @Test
    void testPositions()
    {
        final Trail trail = new Trail();
        addSteps(trail, 4);

        assertEquals(4.0, trail.getX(0), DELTA);
        assertEquals(8.0, trail.getY(0), DELTA);
        assertEquals(1.0, trail.getX(3), DELTA);
        assertEquals(2.0, trail.getY(3), DELTA);
        assertThrows(IllegalArgumentException.class, () -> trail.getX(4));
        assertThrows(IllegalArgumentException.class, () -> trail.getY(-1));
    }

    /**
     * The ring forgets the oldest position once full, and the same record gives the same trail.
     */
    @Test
    void testRing()
    {
        final Trail trail = new Trail();
        final Trail same = new Trail();
        addSteps(trail, Trail.CAPACITY + 3);
        addSteps(same, Trail.CAPACITY + 3);

        assertEquals(Trail.CAPACITY + 3.0, trail.getX(0), DELTA);
        assertEquals(4.0, trail.getX(Trail.CAPACITY - 1), DELTA);
        assertThrows(IllegalArgumentException.class, () -> trail.getX(Trail.CAPACITY));
        for (int age = 0; age < Trail.CAPACITY; age++)
        {
            assertEquals(trail.getX(age), same.getX(age), DELTA);
            assertEquals(trail.getY(age), same.getY(age), DELTA);
        }
    }

    /**
     * The length is nil at rest, grows with the speed and is bounded by the positions recorded and the capacity.
     */
    @Test
    void testLength()
    {
        final Trail trail = new Trail();
        assertEquals(0, trail.getLength(Tuning.MAX_SPEED));
        addSteps(trail, Trail.CAPACITY);

        assertEquals(0, trail.getLength(0.0));
        assertTrue(trail.getLength(Tuning.SERVE_SPEED) < trail.getLength(Tuning.MAX_SPEED));
        assertEquals(Trail.CAPACITY - 1, trail.getLength(Tuning.MAX_SPEED));
        assertEquals(Trail.CAPACITY - 1, trail.getLength(Tuning.MAX_SPEED * 2.0));
        assertEquals(Trail.CAPACITY / 4, trail.getLength(Tuning.MAX_SPEED / 4.0));
    }

    /**
     * Only the positions recorded can be drawn.
     */
    @Test
    void testLengthBeforeTheRingIsFull()
    {
        final Trail trail = new Trail();
        addSteps(trail, 3);

        assertEquals(2, trail.getLength(Tuning.MAX_SPEED));
    }

    /**
     * Clearing forgets every position.
     */
    @Test
    void testClear()
    {
        final Trail trail = new Trail();
        addSteps(trail, 5);
        trail.clear();

        assertEquals(0, trail.getLength(Tuning.MAX_SPEED));
        assertThrows(IllegalArgumentException.class, () -> trail.getX(0));
    }

    /**
     * The older the position, the fainter, down to nothing at the last one.
     */
    @Test
    void testOpacity()
    {
        assertTrue(Trail.getOpacity(1, 5) > Trail.getOpacity(2, 5));
        assertEquals(Trail.OPACITY, Trail.getOpacity(0, 5));
        assertEquals(0.0, Trail.getOpacity(5, 5));
    }
}
