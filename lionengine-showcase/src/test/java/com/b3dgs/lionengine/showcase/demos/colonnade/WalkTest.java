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
package com.b3dgs.lionengine.showcase.demos.colonnade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests the walker of the demo: its forward walk, its sway and bob, the limits of its speed and of its steering, and
 * its place for a frame (ADR-0304).
 */
final class WalkTest
{
    /** A step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps of a second. */
    private static final int SECOND = 60;
    /** Tolerance of the comparisons. */
    private static final double DELTA = 1.0e-9;

    /** The walker. */
    private final Walk walk = new Walk();

    /**
     * Creates the test.
     */
    WalkTest()
    {
        super();
    }

    /**
     * The walker starts on the axis, at the height of its eyes, at its first speed.
     */
    @Test
    void testStart()
    {
        assertEquals(Walk.START_SPEED, walk.getSpeed(), DELTA);
        assertEquals(0.0, walk.getX(1.0), DELTA);
        assertEquals(Walk.HEIGHT, walk.getY(1.0), DELTA);
        assertEquals(0.0, walk.getZ(), DELTA);
        assertEquals(0.0, walk.getZ(0.0), DELTA);
    }

    /**
     * With no key the walker goes forward at its speed, and stays within its sway and its bob.
     */
    @Test
    void testWalksByItself()
    {
        for (int i = 0; i < 30 * SECOND; i++)
        {
            walk.update(0.0, 0.0, STEP);

            assertTrue(Math.abs(walk.getX(1.0)) <= Walk.SWAY + DELTA);
            assertTrue(Math.abs(walk.getY(1.0) - Walk.HEIGHT) <= Walk.BOB + DELTA);
        }
        assertEquals(30.0 * Walk.START_SPEED, walk.getZ(), 1.0e-6);
        assertEquals(Walk.START_SPEED, walk.getSpeed(), DELTA);
    }

    /**
     * The sway moves the walker to both sides, and the bob above and below the height of its eyes.
     */
    @Test
    void testSwayAndBobReachBothSides()
    {
        double left = 0.0;
        double right = 0.0;
        double low = Walk.HEIGHT;
        double high = Walk.HEIGHT;
        for (int i = 0; i < 20 * SECOND; i++)
        {
            walk.update(0.0, 0.0, STEP);
            left = Math.min(left, walk.getX(1.0));
            right = Math.max(right, walk.getX(1.0));
            low = Math.min(low, walk.getY(1.0));
            high = Math.max(high, walk.getY(1.0));
        }
        assertTrue(left < -Walk.SWAY / 2.0);
        assertTrue(right > Walk.SWAY / 2.0);
        assertTrue(low < Walk.HEIGHT - Walk.BOB / 2.0);
        assertTrue(high > Walk.HEIGHT + Walk.BOB / 2.0);
    }

    /**
     * The speed grows up to its limit and falls down to a stop, where the walker no longer moves forward.
     */
    @Test
    void testSpeedLimits()
    {
        for (int i = 0; i < 10 * SECOND; i++)
        {
            walk.update(0.0, 1.0, STEP);
        }
        assertEquals(Walk.MAX_SPEED, walk.getSpeed(), DELTA);

        for (int i = 0; i < 10 * SECOND; i++)
        {
            walk.update(0.0, -1.0, STEP);
        }
        assertEquals(0.0, walk.getSpeed(), DELTA);

        final double stopped = walk.getZ();
        walk.update(0.0, 0.0, STEP);

        assertEquals(stopped, walk.getZ(), DELTA);
    }

    /**
     * The keys move the walker across the walk, never beyond the steering limit and the sway.
     */
    @Test
    void testSteeringLimits()
    {
        for (int i = 0; i < 10 * SECOND; i++)
        {
            walk.update(1.0, 0.0, STEP);
        }
        assertTrue(walk.getX(1.0) > Walk.MAX_STEER - Walk.SWAY - DELTA);
        assertTrue(walk.getX(1.0) <= Walk.MAX_STEER + Walk.SWAY + DELTA);

        for (int i = 0; i < 10 * SECOND; i++)
        {
            walk.update(-1.0, 0.0, STEP);
        }
        assertTrue(walk.getX(1.0) < -Walk.MAX_STEER + Walk.SWAY + DELTA);
        assertTrue(walk.getX(1.0) >= -Walk.MAX_STEER - Walk.SWAY - DELTA);
    }

    /**
     * A frame is drawn between the place at the start of the last step and the place at its end.
     */
    @Test
    void testInterpolation()
    {
        walk.update(1.0, 0.0, STEP);
        final double startX = walk.getX(1.0);
        final double startY = walk.getY(1.0);
        final double startZ = walk.getZ();
        walk.update(1.0, 0.0, STEP);

        assertEquals(startX, walk.getX(0.0), DELTA);
        assertEquals(startY, walk.getY(0.0), DELTA);
        assertEquals(startZ, walk.getZ(0.0), DELTA);
        assertEquals((startX + walk.getX(1.0)) / 2.0, walk.getX(0.5), DELTA);
        assertEquals((startY + walk.getY(1.0)) / 2.0, walk.getY(0.5), DELTA);
        assertEquals((startZ + walk.getZ()) / 2.0, walk.getZ(0.5), DELTA);
        assertEquals(walk.getZ(), walk.getZ(1.0), DELTA);
    }
}
