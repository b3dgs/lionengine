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
package com.b3dgs.lionengine.examples.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;

/**
 * Tests of {@link MovingPlatformExample}.
 */
final class MovingPlatformExampleTest
{
    /** Tolerance of the positions, in meters. */
    private static final double TOLERANCE = 1.0E-9;

    /**
     * The lift rider stays grounded on the lift at each step, up and down; the plank rider moves with the plank; the
     * walker goes under the plank and stops at the door, the ghost walks through it.
     */
    @Test
    void testLevel()
    {
        final MovingPlatformExample level = new MovingPlatformExample();
        final long lift = level.getLift();
        final long rider = level.getLiftRider();
        final double offset = level.getX(level.getPlankRider()) - level.getX(level.getPlank());
        double highest = 0.0;

        for (int i = 0; i < MovingPlatformExample.STEPS; i++)
        {
            level.step();

            assertTrue(level.isGrounded(rider), "Step " + i);
            assertEquals(level.getTop(lift), level.getBottom(rider), TOLERANCE, "Step " + i);
            assertEquals(offset, level.getX(level.getPlankRider()) - level.getX(level.getPlank()), TOLERANCE);
            assertTrue(level.isGrounded(level.getPlankRider()), "Step " + i);
            highest = Math.max(highest, level.getY(lift));
        }

        assertTrue(highest >= MovingPlatformExample.LIFT_HIGH);
        assertEquals(MovingPlatformExample.STEPS, level.getLiftContacts());
        assertEquals(MovingPlatformExample.DOOR_LEFT - MovingPlatformExample.SIZE / 2.0,
                     level.getX(level.getWalker()),
                     TOLERANCE);
        assertTrue(level.getDoorContacts() > 0);
        assertTrue(level.getX(level.getGhost()) > MovingPlatformExample.DOOR_LEFT + 1.0);
    }

    /**
     * The run logs the objects and ends with the walker at the door.
     */
    @Test
    void testRun()
    {
        final MovingPlatformExample level = MovingPlatformExample.run(new Log());

        assertEquals(MovingPlatformExample.DOOR_LEFT - MovingPlatformExample.SIZE / 2.0,
                     level.getX(level.getWalker()),
                     TOLERANCE);
    }
}
