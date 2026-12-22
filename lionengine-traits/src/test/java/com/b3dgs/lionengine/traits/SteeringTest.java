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
package com.b3dgs.lionengine.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.RandomSource;

/**
 * Test {@link Steering}: each behavior against hand-computed values, the zero lengths, the weighted sum, the
 * acceleration limit, the wander from a seed, the path index, the arrival at rest at several step rates, and the
 * refusals (REQ-STD-019, ADR-0230, ADR-0255).
 */
final class SteeringTest
{
    /** Tolerance of the checks of a {@code double}. */
    private static final double EPSILON = 1.0E-12;
    /** The step, in seconds, exact in binary. */
    private static final double STEP = 0.5;
    /** The maximum speed of the object, in meters per second. */
    private static final double SPEED = 2.0;
    /** A seed of the wander. */
    private static final long SEED = 42L;

    /** The transformable of the object. */
    private Transformable transformable;
    /** The movable of the object. */
    private Movable movable;
    /** The steerer of the object. */
    private Steerer steerer;
    /** The steering under test. */
    private Steering steering;

    /** The velocity of an object pursued or evaded. */
    private final Movable targetMovable = new Movable();

    /**
     * Creates an object at the origin, at rest, with a maximum speed of {@link #SPEED} and no acceleration limit.
     */
    @BeforeEach
    void prepare()
    {
        transformable = new Transformable();
        movable = new Movable();
        movable.setMaxSpeed(SPEED);
        steerer = new Steerer();
        steering = new Steering();
    }

    /**
     * Starts the steering of the object with {@link #STEP}.
     */
    private void start()
    {
        steering.start(transformable, movable, steerer, STEP);
    }

    /**
     * Creates the position of an object pursued or evaded and sets {@link #targetMovable} to its velocity.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param velocityX The horizontal velocity.
     * @param velocityY The vertical velocity.
     * @return The position.
     */
    private Transformable target(double x, double y, double velocityX, double velocityY)
    {
        final Transformable target = new Transformable();
        target.place(x, y);
        targetMovable.setVelocity(velocityX, velocityY);
        return target;
    }

    /**
     * Applies the steering and checks the velocity written.
     *
     * @param velocityX The horizontal velocity expected.
     * @param velocityY The vertical velocity expected.
     */
    private void assertApplied(double velocityX, double velocityY)
    {
        steering.apply();
        assertEquals(velocityX, movable.getVelocityX(), EPSILON);
        assertEquals(velocityY, movable.getVelocityY(), EPSILON);
    }

    /**
     * Seek: {@code Δv = s * u - v}; the velocity reaches the wanted one in one step without acceleration limit.
     */
    @Test
    void testSeek()
    {
        movable.setVelocity(1.0, 0.0);
        start();
        steering.seek(3.0, 4.0, 1.0);

        assertEquals(1.0, movable.getVelocityX(), EPSILON);
        assertApplied(1.2, 1.6);
    }

    /**
     * Seek at the point: {@code Δv = -v}, the object stops.
     */
    @Test
    void testSeekAtPoint()
    {
        transformable.setPosition(3.0, 4.0);
        movable.setVelocity(1.0, -1.0);
        start();
        steering.seek(3.0, 4.0, 1.0);

        assertApplied(0.0, 0.0);
    }

    /**
     * Flee: {@code Δv = -s * u - v} under the radius; nothing at or beyond it, nor at the point.
     */
    @Test
    void testFlee()
    {
        movable.setVelocity(0.5, 0.0);
        start();
        steering.flee(3.0, 4.0, 10.0, 1.0);
        assertApplied(-1.2, -1.6);

        start();
        steering.flee(3.0, 4.0, 5.0, 1.0);
        assertApplied(-1.2, -1.6);

        transformable.setPosition(3.0, 4.0);
        start();
        steering.flee(3.0, 4.0, 10.0, 1.0);
        assertApplied(-1.2, -1.6);
    }

    /**
     * Arrive: the wanted speed is scaled by {@code d / radius} within the radius, full beyond it; {@code -v} at the
     * point; a radius of {@code 0} seeks.
     */
    @Test
    void testArrive()
    {
        start();
        steering.arrive(3.0, 4.0, 10.0, 1.0);
        assertApplied(0.6, 0.8);

        start();
        steering.arrive(3.0, 4.0, 2.0, 1.0);
        assertApplied(1.2, 1.6);

        start();
        steering.arrive(3.0, 4.0, 0.0, 1.0);
        assertApplied(1.2, 1.6);

        transformable.setPosition(3.0, 4.0);
        start();
        steering.arrive(3.0, 4.0, 2.0, 1.0);
        assertApplied(0.0, 0.0);
    }

    /**
     * Pursue: seeks the point moved by its velocity times {@code min(d / s, T)}.
     */
    @Test
    void testPursue()
    {
        start();
        steering.pursue(target(4.0, 0.0, 0.0, 1.5), targetMovable, 10.0, 1.0);
        assertApplied(1.6, 1.2);

        movable.setVelocity(0.0, 0.0);
        start();
        steering.pursue(target(4.0, 0.0, 0.0, 3.0), targetMovable, 1.0, 1.0);
        assertApplied(1.6, 1.2);
    }

    /**
     * Pursue at the point predicts nothing: the object stops; a maximum speed of {@code 0} predicts {@code T}
     * without a division by zero.
     */
    @Test
    void testPursueZeroLengths()
    {
        movable.setVelocity(1.0, 1.0);
        start();
        steering.pursue(target(0.0, 0.0, 5.0, 0.0), targetMovable, 10.0, 1.0);
        assertApplied(0.0, 0.0);

        movable.setMaxSpeed(0.0);
        movable.setVelocity(1.0, 1.0);
        start();
        steering.pursue(target(4.0, 0.0, 0.0, 3.0), targetMovable, 1.0, 1.0);
        assertApplied(0.0, 0.0);
    }

    /**
     * Evade: flees, within the radius, the point moved by its velocity times {@code min(d / s, T)}.
     */
    @Test
    void testEvade()
    {
        start();
        steering.evade(target(4.0, 0.0, 0.0, 1.5), targetMovable, 10.0, 10.0, 1.0);
        assertApplied(-1.6, -1.2);

        movable.setVelocity(0.0, 0.0);
        start();
        steering.evade(target(4.0, 0.0, 0.0, 1.5), targetMovable, 10.0, 5.0, 1.0);
        assertApplied(0.0, 0.0);
    }

    /**
     * Wander without jitter, at rest: the heading is {@code +X} and the angle turns from it.
     */
    @Test
    void testWanderAtRest()
    {
        steerer.setWanderAngle(90.0);
        start();
        steering.wander(2.0, 1.0, 0.0, new RandomSource(SEED), 1.0);

        assertEquals(90.0, steerer.getWanderAngle(), EPSILON);
        final double length = Math.sqrt(5.0);
        assertApplied(SPEED * 2.0 / length, SPEED / length);
    }

    /**
     * Wander without jitter, moving: the heading is along the velocity.
     */
    @Test
    void testWanderAlongVelocity()
    {
        movable.setVelocity(0.0, 1.0);
        start();
        steering.wander(2.0, 1.0, 0.0, new RandomSource(SEED), 1.0);

        assertApplied(0.0, SPEED);
    }

    /**
     * Wander moves the angle by {@code (2r - 1) * jitter * step}, normalized to {@code [0, 360)}; the same seed and
     * calls give the same angles and velocities.
     */
    @Test
    void testWanderSeed()
    {
        final RandomSource random = new RandomSource(SEED);
        final RandomSource reference = new RandomSource(SEED);
        final Steerer twin = new Steerer();
        final Movable twinMovable = new Movable();
        twinMovable.setMaxSpeed(SPEED);
        final RandomSource twinRandom = new RandomSource(SEED);
        final double jitter = 1000.0;
        double expected = 0.0;
        boolean wrapped = false;
        for (int i = 0; i < 100; i++)
        {
            start();
            steering.wander(2.0, 1.0, jitter, random, 1.0);
            steering.apply();
            steering.start(transformable, twinMovable, twin, STEP);
            steering.wander(2.0, 1.0, jitter, twinRandom, 1.0);
            steering.apply();

            final double moved = expected + (2.0 * reference.nextDouble() - 1.0) * jitter * STEP;
            wrapped |= moved < 0.0 || moved >= 360.0;
            expected = (moved % 360.0 + 360.0) % 360.0;
            assertEquals(expected, steerer.getWanderAngle(), EPSILON);
            assertTrue(steerer.getWanderAngle() >= 0.0 && steerer.getWanderAngle() < 360.0);
            assertEquals(steerer.getWanderAngle(), twin.getWanderAngle());
            assertEquals(movable.getVelocityX(), twinMovable.getVelocityX());
            assertEquals(movable.getVelocityY(), twinMovable.getVelocityY());
        }
        assertTrue(wrapped);
    }

    /**
     * A change that leaves the angle a hair under {@code 0} normalizes it to {@code 0}, never to {@code 360}.
     */
    @Test
    void testWanderNormalizesToZero()
    {
        long seed = 1L;
        while (new RandomSource(seed).nextDouble() >= 0.5)
        {
            seed++;
        }
        start();
        steering.wander(2.0, 1.0, 1.0E-14, new RandomSource(seed), 1.0);

        assertEquals(0.0, steerer.getWanderAngle());
    }

    /**
     * Follow: the index moves on past the points within the reach radius but never past the last; the object seeks
     * the next point and arrives at the last one; the end is told within the reach radius of the last point.
     */
    @Test
    void testFollow()
    {
        final double[] points =
        {
            1.0, 0.0, 2.0, 0.0, 2.0, 2.0, 99.0, 99.0
        };

        transformable.setPosition(0.8, 0.0);
        start();
        assertFalse(steering.follow(points, 3, 0.5, 1.0, 1.0));
        assertEquals(1, steerer.getPathIndex());
        assertApplied(SPEED, 0.0);

        transformable.setPosition(2.0, 0.2);
        movable.setVelocity(0.0, 0.0);
        start();
        assertFalse(steering.follow(points, 3, 0.5, 1.0, 1.0));
        assertEquals(2, steerer.getPathIndex());
        assertApplied(0.0, SPEED);

        transformable.setPosition(2.0, 1.6);
        movable.setVelocity(0.0, 0.0);
        start();
        assertTrue(steering.follow(points, 3, 0.5, 1.0, 1.0));
        assertEquals(2, steerer.getPathIndex());
        assertApplied(0.0, 0.8);
    }

    /**
     * Follow passes every point within the reach radius in one call, and a path of one point is an arrival.
     */
    @Test
    void testFollowSkipsAndSinglePoint()
    {
        final double[] points =
        {
            0.1, 0.0, 0.2, 0.0, 0.3, 0.0, 4.0, 0.0
        };
        start();
        assertFalse(steering.follow(points, 4, 0.5, 1.0, 1.0));
        assertEquals(3, steerer.getPathIndex());
        assertApplied(SPEED, 0.0);

        steerer.setPathIndex(0);
        movable.setVelocity(0.0, 0.0);
        start();
        assertTrue(steering.follow(points, 1, 0.5, 1.0, 1.0));
        assertEquals(0, steerer.getPathIndex());
        assertApplied(SPEED * 0.1, 0.0);
    }

    /**
     * The changes are summed with their weights, in the order of the calls.
     */
    @Test
    void testWeightedSum()
    {
        movable.setMaxSpeed(5.0);
        start();
        steering.seek(3.0, 4.0, 1.0);
        steering.seek(-3.0, 4.0, 2.0);
        steering.flee(30.0, 40.0, 1.0, 3.0);

        assertEquals(0.0, movable.getVelocityX(), EPSILON);
        assertApplied(-3.0, 12.0);
    }

    /**
     * The length of the acceleration is limited to the maximum acceleration of the steerer, its direction kept.
     */
    @Test
    void testAccelerationLimit()
    {
        movable.setMaxSpeed(5.0);
        steerer.setMaxAcceleration(2.0);
        start();
        steering.seek(3.0, 4.0, 1.0);
        assertApplied(0.6, 0.8);

        movable.setVelocity(0.0, 0.0);
        steerer.setMaxAcceleration(20.0);
        start();
        steering.seek(3.0, 4.0, 1.0);
        assertApplied(3.0, 4.0);
    }

    /**
     * An arrival with an acceleration limit comes to rest within 0.01 m of the point at 30, 60 and 120 steps per
     * second, the speed never above the maximum.
     */
    @Test
    void testArrivalAtRest()
    {
        for (final int rate : new int[]
        {
            30, 60, 120
        })
        {
            final double step = 1.0 / rate;
            transformable.setPosition(0.0, 0.0);
            movable.setVelocity(0.0, 0.0);
            steerer.setMaxAcceleration(4.0);
            for (int i = 0; i < rate * 10; i++)
            {
                steering.start(transformable, movable, steerer, step);
                steering.arrive(5.0, 3.0, 2.0, 1.0);
                steering.apply();
                movable.clamp();
                assertTrue(Math.hypot(movable.getVelocityX(), movable.getVelocityY()) <= SPEED + EPSILON);
                transformable.setPosition(transformable.getX() + movable.getVelocityX() * step,
                                          transformable.getY() + movable.getVelocityY() * step);
            }
            final double distance = Math.hypot(5.0 - transformable.getX(), 3.0 - transformable.getY());
            assertTrue(distance < 0.01, () -> "At " + rate + " steps per second: " + distance);
            assertTrue(Math.hypot(movable.getVelocityX(), movable.getVelocityY()) < 0.01);
        }
    }

    /**
     * Apply ends the steering of the object: a behavior or an apply after it is refused until the next start.
     */
    @Test
    void testApplyEnds()
    {
        start();
        steering.apply();

        assertThrows(IllegalStateException.class, () -> steering.seek(1.0, 1.0, 1.0));
        assertThrows(IllegalStateException.class, steering::apply);
        start();
        steering.apply();
        assertEquals(0.0, movable.getVelocityX());
    }

    /**
     * The start refuses a {@code null} trait and a step that is not positive and finite.
     */
    @Test
    void testStartRefusals()
    {
        assertThrows(IllegalArgumentException.class, () -> steering.start(null, movable, steerer, STEP));
        assertThrows(IllegalArgumentException.class, () -> steering.start(transformable, null, steerer, STEP));
        assertThrows(IllegalArgumentException.class, () -> steering.start(transformable, movable, null, STEP));
        assertThrows(IllegalArgumentException.class, () -> steering.start(transformable, movable, steerer, 0.0));
        assertThrows(IllegalArgumentException.class, () -> steering.start(transformable, movable, steerer, -1.0));
        assertThrows(IllegalArgumentException.class,
                     () -> steering.start(transformable, movable, steerer, Double.NaN));
        assertThrows(IllegalArgumentException.class,
                     () -> steering.start(transformable, movable, steerer, Double.POSITIVE_INFINITY));
        assertThrows(IllegalStateException.class, () -> steering.seek(1.0, 1.0, 1.0));
    }

    /**
     * A behavior refuses an object without a finite maximum speed, and a behavior before the start.
     */
    @Test
    void testInfiniteSpeedRefused()
    {
        assertThrows(IllegalStateException.class, () -> steering.flee(1.0, 1.0, 1.0, 1.0));

        movable.setMaxSpeed(Double.POSITIVE_INFINITY);
        start();
        final IllegalStateException refused = assertThrows(IllegalStateException.class,
                                                           () -> steering.seek(1.0, 1.0, 1.0));
        assertEquals("Maximum speed of a steered object must be finite", refused.getMessage());
    }

    /**
     * The pursuit and the evasion refuse a missing trait of their target, and a negative or not finite time, radius or
     * weight; nothing is summed then.
     */
    @Test
    void testTargetRefusals()
    {
        final Transformable place = target(1.0, 0.0, 0.0, 0.0);
        start();

        assertThrows(IllegalArgumentException.class, () -> steering.pursue(null, targetMovable, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.pursue(place, null, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.pursue(place, targetMovable, -1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.pursue(place, targetMovable, 1.0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> steering.evade(null, targetMovable, 1.0, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.evade(place, null, 1.0, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.evade(place, targetMovable, -1.0, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.evade(place, targetMovable, 1.0, -1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.evade(place, targetMovable, 1.0, 1.0, -1.0));
        assertApplied(0.0, 0.0);
    }

    /**
     * The behaviors refuse values that are not finite, negative lengths, times and weights, and a {@code null}
     * random source; nothing is summed then.
     */
    @Test
    void testBehaviorRefusals()
    {
        final RandomSource random = new RandomSource(SEED);
        start();

        assertThrows(IllegalArgumentException.class, () -> steering.seek(Double.NaN, 0.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.seek(0.0, Double.POSITIVE_INFINITY, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.seek(1.0, 0.0, -1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.seek(1.0, 0.0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> steering.flee(1.0, 0.0, -1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.flee(Double.NaN, 0.0, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.arrive(1.0, 0.0, Double.NaN, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.arrive(1.0, Double.NaN, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.wander(-1.0, 1.0, 1.0, random, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.wander(1.0, -1.0, 1.0, random, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.wander(1.0, 1.0, -1.0, random, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.wander(1.0, 1.0, 1.0, null, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.wander(1.0, 1.0, 1.0, random, -1.0));

        assertEquals(0.0, steerer.getWanderAngle());
        assertApplied(0.0, 0.0);
    }

    /**
     * Follow refuses a path out of its array, a point used that is not finite, negative radii and weight, and a path
     * index beyond the path; nothing changes then.
     */
    @Test
    void testFollowRefusals()
    {
        final double[] points =
        {
            1.0, 0.0, Double.NaN, 0.0
        };
        start();

        assertThrows(IllegalArgumentException.class, () -> steering.follow(null, 1, 0.5, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.follow(points, 0, 0.5, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.follow(points, 3, 0.5, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.follow(points, 2, 0.5, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.follow(points, 1, -0.5, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.follow(points, 1, 0.5, -1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.follow(points, 1, 0.5, 1.0, -1.0));
        steerer.setPathIndex(1);
        final IllegalStateException beyond = assertThrows(IllegalStateException.class,
                                                          () -> steering.follow(points, 1, 0.5, 1.0, 1.0));
        assertEquals("Path index 1 beyond the path of 1 points", beyond.getMessage());
        assertEquals(1, steerer.getPathIndex());
        assertApplied(0.0, 0.0);
    }
}
