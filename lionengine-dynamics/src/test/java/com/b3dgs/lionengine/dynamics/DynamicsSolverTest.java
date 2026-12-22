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
package com.b3dgs.lionengine.dynamics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BoxListQuery;
import com.b3dgs.lionengine.physics.OrientedBox;

/**
 * Tests of the solver scenes of the feature page: a stack at rest, a bouncing ball and a box on a ramp (REQ-DYN-002,
 * ADR-0221, ADR-0227).
 */
final class DynamicsSolverTest
{
    /** Boxes of the stack. */
    private static final int STACK = 10;
    /** Seconds of the stack scene. */
    private static final int STACK_SECONDS = 10;
    /** Tolerance of a resting box, in meters. */
    private static final double REST = 0.01;
    /** Height of the ball above the ground, in meters. */
    private static final double DROP = 4.0;
    /** Restitution of the ball. */
    private static final double BOUNCE = 0.5;
    /** Relative tolerance of the bounce height. */
    private static final double BOUNCE_TOLERANCE = 0.05;
    /** Ramp angle, in degrees. */
    private static final double RAMP = 30.0;
    /** Margin of the friction around the tangent of the ramp angle. */
    private static final double FRICTION_MARGIN = 0.05;
    /** Seconds of the ramp scene. */
    private static final int RAMP_SECONDS = 2;
    /** Steps per second of the bounce and ramp scenes. */
    private static final int RATE = 60;

    /**
     * Ten boxes stacked on a static ground stay at rest: after 10 s, each box is within 0.01 m horizontally of its
     * start, and within its contacts below it times the slop plus 0.01 m vertically (each contact rests at the slop);
     * and no box moves by more than 0.01 m between 1 s and 10 s (no drift, no topple). Sleeping is disabled: this is
     * the test of the solver at rest; with sleeping, the stack freezes once still (ADR-0233, {@link
     * DynamicsSleepTest}).
     *
     * @param rate The steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testStackAtRest(int rate)
    {
        final Scene scene = new Scene();
        scene.system.getSettings().setSleepEnabled(false);
        scene.addBox(BodyType.STATIC, 0.0, -0.5, 10.0, 0.5);
        final long[] ids = new long[STACK];
        for (int i = 0; i < STACK; i++)
        {
            ids[i] = scene.addBox(BodyType.DYNAMIC, 0.0, 0.5 + i, 0.5, 0.5);
        }
        scene.world.flush();
        final double step = 1.0 / rate;
        scene.run(rate, step);
        final double[] settledX = new double[STACK];
        final double[] settledY = new double[STACK];
        for (int i = 0; i < STACK; i++)
        {
            settledX[i] = scene.at(ids[i]).getX();
            settledY[i] = scene.at(ids[i]).getY();
        }

        scene.run((STACK_SECONDS - 1) * rate, step);

        final double slop = scene.system.getSettings().getSlop();
        for (int i = 0; i < STACK; i++)
        {
            final double x = scene.at(ids[i]).getX();
            final double y = scene.at(ids[i]).getY();
            final int index = i;
            assertEquals(0.0, x, REST, () -> "Box " + index);
            assertEquals(0.5 + i, y, (i + 1) * slop + REST, () -> "Box " + index);
            assertEquals(settledX[i], x, REST, () -> "Box " + index);
            assertEquals(settledY[i], y, REST, () -> "Box " + index);
        }
    }

    /**
     * A ball of restitution 0.5 dropped on solid tiles bounces to a quarter of its height, within 5 %.
     *
     * @param rate The steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testBounce(int rate)
    {
        final Scene scene = new Scene();
        final Box[] tiles = new Box[5];
        for (int i = 0; i < tiles.length; i++)
        {
            tiles[i] = new Box(i - 2.0, -0.5, 1.0, 1.0);
        }
        scene.system.setTiles(new BoxListQuery(tiles));
        final long ball = scene.addCircle(BodyType.DYNAMIC, 0.0, DROP + 0.5, 0.5);
        scene.world.flush();
        scene.body(ball).setRestitution(BOUNCE);

        double highest = 0.0;
        boolean rising = false;
        for (int s = 0; s < 2 * rate; s++)
        {
            scene.run(1, 1.0 / rate);
            final double velocity = scene.body(ball).getVelocityY();
            if (velocity > 0.0)
            {
                rising = true;
                highest = Math.max(highest, scene.at(ball).getY() - 0.5);
            }
            else if (rising)
            {
                break;
            }
        }

        final double expected = DROP * BOUNCE * BOUNCE;
        assertEquals(expected, highest, expected * BOUNCE_TOLERANCE);
    }

    /**
     * A box on a 30 degrees ramp slides down when the friction is below the tangent of 30 degrees.
     */
    @Test
    void testRampSlides()
    {
        final double friction = Math.tan(Math.toRadians(RAMP)) - FRICTION_MARGIN;

        final double along = ramp(friction);

        final double radians = Math.toRadians(RAMP);
        final double acceleration = -9.81 * (Math.sin(radians) - friction * Math.cos(radians));
        final double expected = acceleration * RAMP_SECONDS * RAMP_SECONDS / 2.0;
        assertEquals(expected, along, -expected * 0.1);
    }

    /**
     * A box on a 30 degrees ramp stays when the friction is above the tangent of 30 degrees.
     */
    @Test
    void testRampHolds()
    {
        final double along = ramp(Math.tan(Math.toRadians(RAMP)) + FRICTION_MARGIN);

        assertEquals(0.0, along, REST);
    }

    /**
     * A box released on a static ramp, both of the same friction.
     *
     * @param friction The friction of the box and the ramp.
     * @return The move of the box along the ramp, upward positive, in meters.
     */
    private static double ramp(double friction)
    {
        final Scene scene = new Scene();
        final double cos = Math.cos(Math.toRadians(RAMP));
        final double sin = Math.sin(Math.toRadians(RAMP));
        final long ramp = scene.add(BodyType.STATIC, 0.0, 0.0, RAMP, new OrientedBox(0.0, 0.0, 10.0, 0.5, 0.0));
        final long box = scene.add(BodyType.DYNAMIC, -sin, cos, RAMP, new OrientedBox(0.0, 0.0, 0.5, 0.5, 0.0));
        scene.world.flush();
        scene.body(ramp).setFriction(friction);
        scene.body(box).setFriction(friction);

        scene.run(RAMP_SECONDS * RATE, 1.0 / RATE);

        final double angle = scene.body(box).getAngle();
        assertTrue(Math.abs(angle - RAMP) < 1.0, () -> "Angle: " + angle);
        return scene.at(box).getX() * cos + scene.at(box).getY() * sin;
    }
}
