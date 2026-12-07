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
package com.b3dgs.lionengine.examples.dynamics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.dynamics.DynamicsSettings;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of {@link BoxStackExample}: the stack at rest, the bounce of the ball, the crate on the ramp
 * (REQ-DYN-001, REQ-DYN-002, REQ-DOC-001, ADR-0221, ADR-0225).
 */
final class BoxStackExampleTest
{
    /** Steps per second. */
    private static final int RATE = 60;
    /** Tolerance of a resting box, in meters. */
    private static final double REST = 0.01;

    /**
     * Creates the test.
     */
    BoxStackExampleTest()
    {
        super();
    }

    /**
     * After 10 s, each box of the stack is within 0.01 m horizontally of its start, and vertically within its
     * contacts below it times the slop plus 0.01 m.
     */
    @Test
    void testStackAtRest()
    {
        final BoxStackExample example = new BoxStackExample(0.6);

        for (int s = 0; s < 10 * RATE; s++)
        {
            example.step();
        }

        for (int i = 0; i < BoxStackExample.BOXES; i++)
        {
            final Transformable box = example.getBox(i);
            final double slop = DynamicsSettings.DEFAULT_SLOP;
            assertEquals(BoxStackExample.STACK_X, box.getX(), REST);
            assertEquals(0.5 + i, box.getY(), (i + 1) * slop + REST);
        }
    }

    /**
     * The ball bounces to a quarter of its drop height, within 5 %.
     */
    @Test
    void testBounce()
    {
        final BoxStackExample example = new BoxStackExample(0.6);
        double highest = 0.0;
        boolean rising = false;

        for (int s = 0; s < 2 * RATE && !(rising && example.getBallVelocity() <= 0.0); s++)
        {
            example.step();
            if (example.getBallVelocity() > 0.0)
            {
                rising = true;
                highest = Math.max(highest, example.getBallHeight());
            }
        }

        final double expected = BoxStackExample.BALL_HEIGHT * BoxStackExample.BALL_RESTITUTION
                                * BoxStackExample.BALL_RESTITUTION;
        assertEquals(expected, highest, expected * 0.05);
    }

    /**
     * The crate slides down the ramp when the friction is under the tangent of the ramp angle and stays otherwise.
     */
    @Test
    void testRamp()
    {
        final double tangent = Math.tan(Math.toRadians(BoxStackExample.RAMP_ANGLE));
        final BoxStackExample sliding = new BoxStackExample(tangent - 0.05);
        final BoxStackExample holding = new BoxStackExample(tangent + 0.05);

        for (int s = 0; s < RATE; s++)
        {
            sliding.step();
            holding.step();
        }

        assertTrue(sliding.getCrateMove() < -0.1, () -> "Sliding: " + sliding.getCrateMove());
        assertEquals(0.0, holding.getCrateMove(), REST);
        assertEquals(BoxStackExample.RAMP_ANGLE, holding.getCrateAngle(), 0.1);
    }
}
