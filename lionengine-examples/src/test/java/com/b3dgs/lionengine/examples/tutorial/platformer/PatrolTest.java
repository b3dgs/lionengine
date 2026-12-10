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
package com.b3dgs.lionengine.examples.tutorial.platformer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * Test {@link Patrol}: a hedgehog turns back at each end and keeps its direction between them, and a walk is checked.
 */
final class PatrolTest
{
    /** The speed of the tests, in meters per second. */
    private static final double SPEED = 2.0;
    /** The patrol of the tests, from 32.4 to 42.6 meters. */
    private final Patrol patrol = new Patrol(32.4, 42.6, SPEED);

    /**
     * Creates the test.
     */
    PatrolTest()
    {
        super();
    }

    /**
     * At or past the left end the hedgehog walks right; at or past the right end it walks left.
     */
    @Test
    void testTurns()
    {
        assertEquals(SPEED, patrol.getVelocity(32.4, -SPEED));
        assertEquals(SPEED, patrol.getVelocity(32.3, -SPEED));
        assertEquals(-SPEED, patrol.getVelocity(42.6, SPEED));
        assertEquals(-SPEED, patrol.getVelocity(42.7, SPEED));
    }

    /**
     * Between the ends the hedgehog keeps its direction, and starts to the left when standing still.
     */
    @Test
    void testKeeps()
    {
        assertEquals(SPEED, patrol.getVelocity(37.0, SPEED));
        assertEquals(-SPEED, patrol.getVelocity(37.0, -SPEED));
        assertEquals(-SPEED, patrol.getVelocity(37.0, 0.0));
    }

    /**
     * A walk of twelve seconds at sixty steps per second turns twice and stays between the ends, give or take a step.
     */
    @Test
    void testWalk()
    {
        final double step = 1.0 / 60.0;
        double x = patrol.getRight();
        double velocity = -SPEED;
        int turns = 0;
        for (int i = 0; i < 720; i++)
        {
            final double next = patrol.getVelocity(x, velocity);
            if (Double.compare(next, velocity) != 0)
            {
                turns++;
            }
            velocity = next;
            x += velocity * step;
        }
        assertEquals(2, turns);
        assertEquals(32.4, patrol.getLeft());
        assertEquals(SPEED, patrol.getSpeed());
    }

    /**
     * Swapped ends and a speed that is not positive are refused.
     */
    @Test
    void testInvalid()
    {
        assertThrows(IllegalArgumentException.class, () -> new Patrol(2.0, 1.0, SPEED));
        assertThrows(IllegalArgumentException.class, () -> new Patrol(1.0, 2.0, 0.0));
    }
}
