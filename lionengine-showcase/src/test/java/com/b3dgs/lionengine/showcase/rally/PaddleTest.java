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
package com.b3dgs.lionengine.showcase.rally;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Test {@link Paddle}: the direct and the smooth motion, the walls, the length and its shrinking, the computer
 * steering and the input of a step.
 */
final class PaddleTest
{
    /** Step duration, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Precision of the computed values. */
    private static final double DELTA = 1.0e-9;
    /** Center of the court across. */
    private static final double CENTER = Tuning.WIDTH / 2.0;

    /** Largest overshoot of the smooth motion on a target, in court units. */
    private static final double OVERSHOOT = 1.0;

    /** The paddle. */
    private Paddle paddle;

    /**
     * Creates the paddle of each test, direct and of normal length.
     */
    @BeforeEach
    void prepare()
    {
        paddle = new Paddle(Tuning.PADDLE_INSET, 1);
        paddle.reset(Tuning.NORMAL_LENGTH, Settings.Smoothness.OFF);
    }

    /**
     * The paddle starts at the center, its face on the side of its direction.
     */
    @Test
    void testPlacement()
    {
        final Paddle other = new Paddle(Tuning.LENGTH - Tuning.PADDLE_INSET, -1);

        assertEquals(CENTER, paddle.getY(), 0.0);
        assertEquals(Tuning.PADDLE_INSET, paddle.getX(), 0.0);
        assertEquals(Tuning.PADDLE_INSET + Tuning.PADDLE_HALF_THICKNESS, paddle.getFace(), 0.0);
        assertEquals(Tuning.LENGTH - Tuning.PADDLE_INSET - Tuning.PADDLE_HALF_THICKNESS, other.getFace(), 0.0);
        assertEquals(Tuning.NORMAL_LENGTH, paddle.getLength(), 0.0);
        assertFalse(paddle.isSmooth());
    }

    /**
     * The direct motion moves at the asked speed at once.
     */
    @Test
    void testDirectPush()
    {
        paddle.push(Tuning.KEY_SPEED);
        paddle.move(STEP);

        assertEquals(CENTER + Tuning.KEY_SPEED * STEP, paddle.getY(), DELTA);
        assertEquals(Tuning.KEY_SPEED, paddle.getVelocity(), DELTA);
        assertEquals(CENTER, paddle.getY(0.0), DELTA);
        assertEquals(paddle.getY(), paddle.getY(1.0), DELTA);
        assertEquals(CENTER + Tuning.KEY_SPEED * STEP / 2.0, paddle.getY(0.5), DELTA);
    }

    /**
     * The direct motion reaches a target within the speed of the mouse in one step.
     */
    @Test
    void testDirectAim()
    {
        paddle.aim(CENTER + 10.0);
        paddle.move(STEP);

        assertEquals(CENTER + 10.0, paddle.getY(), DELTA);

        paddle.aim(CENTER + 1000.0);
        paddle.move(STEP);

        assertEquals(CENTER + 10.0 + Tuning.MOUSE_SPEED * STEP, paddle.getY(), DELTA);
    }

    /**
     * The smooth motion accelerates gradually up to the asked speed, then keeps it.
     *
     * @param smoothness The smoothness.
     */
    @ParameterizedTest
    @EnumSource(value = Settings.Smoothness.class, names = "OFF", mode = EnumSource.Mode.EXCLUDE)
    void testSmoothPush(Settings.Smoothness smoothness)
    {
        paddle.reset(Tuning.NORMAL_LENGTH, smoothness);
        assertTrue(paddle.isSmooth());
        double previous;

        paddle.push(Tuning.KEY_SPEED);
        paddle.move(STEP);

        assertEquals(smoothness.acceleration * STEP, paddle.getVelocity(), DELTA);
        assertTrue(paddle.getY() - CENTER < Tuning.KEY_SPEED * STEP);
        while (paddle.getVelocity() + smoothness.acceleration * STEP < Tuning.KEY_SPEED)
        {
            previous = paddle.getVelocity();
            paddle.move(STEP);
            assertTrue(paddle.getVelocity() > previous);
        }
        for (int i = 0; i < 10; i++)
        {
            paddle.move(STEP);
        }
        assertEquals(Tuning.KEY_SPEED, paddle.getVelocity(), DELTA);
    }

    /**
     * The smooth motion decelerates gradually when the push stops.
     *
     * @param smoothness The smoothness.
     */
    @ParameterizedTest
    @EnumSource(value = Settings.Smoothness.class, names = "OFF", mode = EnumSource.Mode.EXCLUDE)
    void testSmoothRelease(Settings.Smoothness smoothness)
    {
        paddle.reset(Tuning.NORMAL_LENGTH, smoothness);
        paddle.push(Tuning.KEY_SPEED);
        for (int i = 0; i < 10; i++)
        {
            paddle.move(STEP);
        }
        assertEquals(Tuning.KEY_SPEED, paddle.getVelocity(), DELTA);
        paddle.clear();
        paddle.move(STEP);

        assertEquals(Tuning.KEY_SPEED - smoothness.acceleration * STEP, paddle.getVelocity(), DELTA);
        assertTrue(paddle.getVelocity() > 0.0);
    }

    /**
     * A lower smoothness reaches a target sooner: each step of the first ones brings the paddle closer than a higher
     * smoothness does.
     */
    @Test
    void testSmoothnessOrder()
    {
        final double target = CENTER + 60.0;
        final Settings.Smoothness[] order =
        {
            Settings.Smoothness.OFF, Settings.Smoothness.LOW, Settings.Smoothness.MEDIUM, Settings.Smoothness.HIGH
        };
        final double[] reached = new double[order.length];
        for (int index = 0; index < order.length; index++)
        {
            paddle.reset(Tuning.NORMAL_LENGTH, order[index]);
            paddle.aim(target);
            for (int i = 0; i < 3; i++)
            {
                paddle.move(STEP);
            }
            reached[index] = paddle.getY();
        }
        for (int index = 1; index < order.length; index++)
        {
            assertTrue(reached[index] < reached[index - 1], order[index].name());
        }
    }

    /**
     * The smooth motion is later than the direct one on the way to a target, but gets there.
     *
     * @param smoothness The smoothness.
     */
    @ParameterizedTest
    @EnumSource(value = Settings.Smoothness.class, names = "OFF", mode = EnumSource.Mode.EXCLUDE)
    void testSmoothAim(Settings.Smoothness smoothness)
    {
        final Paddle direct = new Paddle(Tuning.PADDLE_INSET, 1);
        direct.reset(Tuning.NORMAL_LENGTH, Settings.Smoothness.OFF);
        paddle.reset(Tuning.NORMAL_LENGTH, smoothness);
        final double target = CENTER + 60.0;
        direct.aim(target);
        paddle.aim(target);

        for (int i = 0; i < 3; i++)
        {
            direct.move(STEP);
            paddle.move(STEP);
        }

        assertEquals(target, direct.getY(), DELTA);
        assertTrue(paddle.getY() > CENTER);
        assertTrue(paddle.getY() < target - 1.0);

        for (int i = 0; i < 300; i++)
        {
            paddle.move(STEP);
            assertTrue(paddle.getY() <= target + OVERSHOOT);
        }
        assertEquals(target, paddle.getY(), 0.01);

        final double far = CENTER - 80.0;
        paddle.aim(far);
        for (int i = 0; i < 300; i++)
        {
            paddle.move(STEP);
            assertTrue(paddle.getY() >= far - OVERSHOOT);
        }
        assertEquals(far, paddle.getY(), 0.01);
    }

    /**
     * The paddle stays within the side walls whatever the smoothness, with its current length.
     */
    @Test
    void testWalls()
    {
        for (final Settings.Smoothness smoothness : Settings.Smoothness.values())
        {
            paddle.reset(Tuning.LONG_LENGTH, smoothness);
            paddle.push(Tuning.MOUSE_SPEED);
            for (int i = 0; i < 300; i++)
            {
                paddle.move(STEP);
                assertTrue(paddle.getY() <= Tuning.WIDTH - Tuning.LONG_LENGTH / 2.0);
            }
            assertEquals(Tuning.WIDTH - Tuning.LONG_LENGTH / 2.0, paddle.getY(), 0.0);

            paddle.push(-Tuning.MOUSE_SPEED);
            for (int i = 0; i < 300; i++)
            {
                paddle.move(STEP);
                assertTrue(paddle.getY() >= Tuning.LONG_LENGTH / 2.0);
            }
            assertEquals(Tuning.LONG_LENGTH / 2.0, paddle.getY(), 0.0);
        }
    }

    /**
     * The offset of the ball is the distance to the center over the reach, which depends on the length.
     */
    @Test
    void testOffsetByLength()
    {
        final double distance = 24.0;

        paddle.reset(Tuning.SHORT_LENGTH, Settings.Smoothness.OFF);
        final double shortOffset = paddle.getOffset(CENTER + distance);
        paddle.reset(Tuning.NORMAL_LENGTH, Settings.Smoothness.OFF);
        final double normalOffset = paddle.getOffset(CENTER + distance);
        paddle.reset(Tuning.LONG_LENGTH, Settings.Smoothness.OFF);
        final double longOffset = paddle.getOffset(CENTER + distance);

        assertEquals(distance / (Tuning.SHORT_LENGTH / 2.0 + Tuning.BALL_RADIUS), shortOffset, DELTA);
        assertEquals(distance / (Tuning.NORMAL_LENGTH / 2.0 + Tuning.BALL_RADIUS), normalOffset, DELTA);
        assertEquals(distance / (Tuning.LONG_LENGTH / 2.0 + Tuning.BALL_RADIUS), longOffset, DELTA);
        assertTrue(shortOffset > 1.0);
        assertTrue(normalOffset < 1.0);
        assertTrue(longOffset < normalOffset);
        assertEquals(-1.0, paddle.getOffset(CENTER - Tuning.LONG_LENGTH / 2.0 - Tuning.BALL_RADIUS), DELTA);
    }

    /**
     * The shrinking removes one step at a time and stops at the minimum; a reset gives the length back.
     */
    @Test
    void testShrink()
    {
        paddle.reset(Tuning.SHRINK_START, Settings.Smoothness.OFF);

        paddle.shrink();
        assertEquals(Tuning.SHRINK_START - Tuning.SHRINK_STEP, paddle.getLength(), 0.0);
        for (int i = 0; i < 100; i++)
        {
            paddle.shrink();
        }
        assertEquals(Tuning.SHRINK_MIN, paddle.getLength(), 0.0);

        paddle.reset(Tuning.SHRINK_START, Settings.Smoothness.OFF);
        assertEquals(Tuning.SHRINK_START, paddle.getLength(), 0.0);
        assertEquals(CENTER, paddle.getY(), 0.0);
    }

    /**
     * Shrinking keeps a paddle against a wall inside it at its next move.
     */
    @Test
    void testShrinkNearWall()
    {
        paddle.reset(Tuning.SHRINK_START, Settings.Smoothness.OFF);
        paddle.push(Tuning.MOUSE_SPEED);
        for (int i = 0; i < 100; i++)
        {
            paddle.move(STEP);
        }
        paddle.shrink();
        paddle.move(STEP);

        assertEquals(Tuning.WIDTH - (Tuning.SHRINK_START - Tuning.SHRINK_STEP) / 2.0, paddle.getY(), 0.0);
    }

    /**
     * The computer moves toward its target at a limited speed, within the walls.
     */
    @Test
    void testSteer()
    {
        paddle.steer(CENTER + 100.0, 120.0, STEP);

        assertEquals(CENTER + 120.0 * STEP, paddle.getY(), DELTA);
        assertEquals(120.0, paddle.getVelocity(), DELTA);

        paddle.steer(CENTER + 90.0, 1.0e6, STEP);
        assertEquals(CENTER + 90.0, paddle.getY(), DELTA);

        paddle.steer(-1000.0, 1.0e6, STEP);
        assertEquals(Tuning.NORMAL_LENGTH / 2.0, paddle.getY(), 0.0);
    }

    /**
     * Staying keeps the position and stops the velocity.
     */
    @Test
    void testStay()
    {
        paddle.push(Tuning.KEY_SPEED);
        paddle.move(STEP);
        final double y = paddle.getY();

        paddle.stay();

        assertEquals(y, paddle.getY(), 0.0);
        assertEquals(y, paddle.getY(0.0), 0.0);
        assertEquals(0.0, paddle.getVelocity(), 0.0);
    }

    /**
     * The serve is asked until the input is cleared, and a push cancels an aim.
     */
    @Test
    void testInput()
    {
        assertFalse(paddle.isServing());
        paddle.serve();
        assertTrue(paddle.isServing());
        paddle.clear();
        assertFalse(paddle.isServing());

        paddle.aim(10.0);
        paddle.push(0.0);
        paddle.move(STEP);

        assertEquals(CENTER, paddle.getY(), 0.0);
    }
}
