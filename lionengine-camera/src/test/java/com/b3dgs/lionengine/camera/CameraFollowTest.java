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
package com.b3dgs.lionengine.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test the follow of {@link Camera}: rigid follow, a missing and a removed object, the frame-rate independent
 * smoothing at 30, 60 and 120 steps per second, the smooth target switch, the snap and the snap distance, and every
 * refusal (REQ-CAM-004, REQ-CAM-005, REQ-CAM-008, ADR-0029, ADR-0092).
 */
final class CameraFollowTest
{
    /** Exact comparison of {@code double} values. */
    private static final double EXACT = 0.0;
    /** Tolerance of the smoothing compared with its closed form, in meters. */
    private static final double TOLERANCE = 1.0E-9;
    /** Key of the first object. */
    private static final long HERO = 7L;
    /** Key of the second object. */
    private static final long FLAG = 9L;
    /** Step at 60 steps per second, in seconds. */
    private static final double STEP = 1.0 / 60.0;

    /**
     * Creates the test.
     */
    CameraFollowTest()
    {
        super();
    }

    /**
     * Creates a camera, 320 by 240 pixels for 20 m, with a lookup.
     *
     * @param lookup The lookup.
     * @return The camera.
     */
    private static Camera create(FollowLookup lookup)
    {
        final Camera camera = new Camera(320, 240, 20.0);
        camera.setFollowLookup(lookup);
        return camera;
    }

    /**
     * Plays one step of a game: capture at the step start, then the follow at its end.
     *
     * @param camera The camera.
     * @param step The step, in seconds.
     */
    private static void step(Camera camera, double step)
    {
        camera.capture();
        camera.update(step);
    }

    /**
     * Asserts the camera center.
     *
     * @param x The expected horizontal coordinate.
     * @param y The expected vertical coordinate.
     * @param camera The camera.
     */
    private static void assertCenter(double x, double y, Camera camera)
    {
        assertEquals(x, camera.getX(), EXACT);
        assertEquals(y, camera.getY(), EXACT);
    }

    /**
     * A new camera does not follow, is rigid and has no snap distance.
     */
    @Test
    void testDefaults()
    {
        final Camera camera = new Camera(320, 240, 20.0);

        assertFalse(camera.isFollowing());
        assertEquals(Camera.NO_TARGET, camera.getFollowKey());
        assertEquals(Camera.DEFAULT_TIME_CONSTANT, camera.getTimeConstant(), EXACT);
        assertEquals(0.0, camera.getTimeConstant(), EXACT);
        assertEquals(Double.POSITIVE_INFINITY, camera.getSnapDistance(), EXACT);

        camera.update(STEP);
        camera.snap();

        assertCenter(0.0, 0.0, camera);
    }

    /**
     * A rigid follow puts the center on the target at the end of each step, not at the call of {@code follow}, and the
     * frames interpolate from the step start as for a translation.
     */
    @Test
    void testRigidFollow()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        lookup.place(HERO, 3.0, 4.0);
        final Camera camera = create(lookup);
        camera.follow(HERO);

        assertTrue(camera.isFollowing());
        assertEquals(HERO, camera.getFollowKey());
        assertCenter(0.0, 0.0, camera);
        assertEquals(0, lookup.getCalls());

        step(camera, STEP);

        assertCenter(3.0, 4.0, camera);
        assertEquals(new ViewRectangle(-8.5, -5.5, 20.0, 15.0), camera.getViewRectangle(0.5));

        lookup.place(HERO, 5.0, -1.0);
        step(camera, STEP);

        assertCenter(5.0, -1.0, camera);
        assertEquals(2, lookup.getCalls());
    }

    /**
     * Following an object the lookup never knew stops the follow at the first step, the camera keeps its position and
     * nothing is thrown.
     */
    @Test
    void testMissingObject()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        final Camera camera = create(lookup);
        camera.setPosition(2.0, 1.0);
        camera.follow(FLAG);

        step(camera, STEP);

        assertFalse(camera.isFollowing());
        assertEquals(Camera.NO_TARGET, camera.getFollowKey());
        assertCenter(2.0, 1.0, camera);
    }

    /**
     * A removed object stops the follow at the next step, smoothing or not, the camera keeps its last position; the
     * object coming back does not restart the follow.
     */
    @Test
    void testRemovedObject()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        lookup.place(HERO, 8.0, 0.0);
        final Camera camera = create(lookup);
        camera.setTimeConstant(0.5);
        camera.follow(HERO);
        for (int i = 0; i < 10; i++)
        {
            step(camera, STEP);
        }
        final double x = camera.getX();
        lookup.remove(HERO);

        step(camera, STEP);

        assertFalse(camera.isFollowing());
        assertEquals(x, camera.getX(), EXACT);
        assertTrue(x > 0.0 && x < 8.0);

        lookup.place(HERO, 1.0, 1.0);
        step(camera, STEP);

        assertFalse(camera.isFollowing());
        assertCenter(x, 0.0, camera);
    }

    /**
     * Stopping the follow keeps the position, and the lookup is no longer called.
     */
    @Test
    void testStopFollow()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        lookup.place(HERO, 3.0, 4.0);
        final Camera camera = create(lookup);
        camera.follow(HERO);
        step(camera, STEP);
        camera.stopFollow();
        lookup.place(HERO, 6.0, 6.0);

        step(camera, STEP);
        camera.snap();

        assertFalse(camera.isFollowing());
        assertCenter(3.0, 4.0, camera);
        assertEquals(1, lookup.getCalls());
    }

    /**
     * A time constant of 0.5 s, a still target at {@code (10, -4)} for half a second, then a switch to a still target
     * at {@code (-2, 6)}: at 30, 60 and 120 steps per second, the center at each sixth of a second is the closed form
     * {@code target + (start - target) * exp(-t / 0.5)}, so the three rates reach the same positions at the same
     * times.
     *
     * @param rate The number of steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testSmoothingIndependentOfRate(int rate)
    {
        final double timeConstant = 0.5;
        final FakeFollowLookup lookup = new FakeFollowLookup();
        lookup.place(HERO, 10.0, -4.0);
        lookup.place(FLAG, -2.0, 6.0);
        final Camera camera = create(lookup);
        camera.setTimeConstant(timeConstant);
        camera.follow(HERO);
        final int stepsPerSixth = rate / 6;
        final double step = 1.0 / rate;
        final double switchX = 10.0 * -StrictMath.expm1(-1.0);
        final double switchY = -4.0 * -StrictMath.expm1(-1.0);
        for (int sixth = 1; sixth <= 6; sixth++)
        {
            if (sixth == 4)
            {
                camera.follow(FLAG);
            }
            for (int i = 0; i < stepsPerSixth; i++)
            {
                step(camera, step);
            }
            final double t = sixth / 6.0;
            final double expectedX;
            final double expectedY;
            if (sixth <= 3)
            {
                final double decay = StrictMath.exp(-t / timeConstant);
                expectedX = 10.0 * (1.0 - decay);
                expectedY = -4.0 * (1.0 - decay);
            }
            else
            {
                final double decay = StrictMath.exp(-(t - 0.5) / timeConstant);
                expectedX = -2.0 + (switchX + 2.0) * decay;
                expectedY = 6.0 + (switchY - 6.0) * decay;
            }
            assertEquals(expectedX, camera.getX(), TOLERANCE, "x at " + sixth + "/6 s");
            assertEquals(expectedY, camera.getY(), TOLERANCE, "y at " + sixth + "/6 s");
        }
    }

    /**
     * A target switch while smoothing moves from the current center by the step fraction, without jump; with a rigid
     * camera the switch puts the center on the new target at the next step.
     */
    @Test
    void testTargetSwitch()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        lookup.place(HERO, 4.0, 0.0);
        lookup.place(FLAG, 4.0, 12.0);
        final Camera camera = create(lookup);
        camera.setTimeConstant(1.0);
        camera.follow(HERO);
        step(camera, STEP);
        final double x = camera.getX();
        camera.follow(FLAG);

        assertEquals(FLAG, camera.getFollowKey());

        step(camera, STEP);
        final double factor = -StrictMath.expm1(-STEP);

        assertEquals(x + (4.0 - x) * factor, camera.getX(), EXACT);
        assertEquals(12.0 * factor, camera.getY(), EXACT);

        camera.setTimeConstant(0.0);
        camera.follow(HERO);
        step(camera, STEP);

        assertCenter(4.0, 0.0, camera);
    }

    /**
     * A snap jumps to the target at the call and captures, so the frames show no sweep; with an absent target it stops
     * the follow and keeps the position.
     */
    @Test
    void testSnap()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        lookup.place(HERO, 50.0, 2.0);
        final Camera camera = create(lookup);
        camera.setTimeConstant(1.0);
        camera.follow(HERO);
        camera.capture();

        camera.snap();

        assertCenter(50.0, 2.0, camera);
        assertEquals(camera.getViewTransform(1.0), camera.getViewTransform(0.0));
        assertTrue(camera.isFollowing());

        lookup.remove(HERO);
        camera.snap();

        assertFalse(camera.isFollowing());
        assertCenter(50.0, 2.0, camera);
    }

    /**
     * With a snap distance of 5 m, a target up to 5 m away is smoothed and a farther one is snapped to, without sweep.
     */
    @Test
    void testSnapDistance()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        lookup.place(HERO, 3.0, 4.0);
        final Camera camera = create(lookup);
        camera.setTimeConstant(1.0);
        camera.setSnapDistance(5.0);
        camera.follow(HERO);

        assertEquals(5.0, camera.getSnapDistance(), EXACT);

        step(camera, STEP);
        final double factor = -StrictMath.expm1(-STEP);

        assertEquals(3.0 * factor, camera.getX(), EXACT);
        assertEquals(4.0 * factor, camera.getY(), EXACT);

        lookup.place(HERO, 20.0, -3.0);
        step(camera, STEP);

        assertCenter(20.0, -3.0, camera);
        assertEquals(camera.getViewRectangle(1.0), camera.getViewRectangle(0.0));

        camera.setSnapDistance(Camera.DEFAULT_SNAP_DISTANCE);
        lookup.place(HERO, 1.0E6, -3.0);
        step(camera, STEP);

        assertEquals(20.0 + (1.0E6 - 20.0) * factor, camera.getX(), EXACT);
    }

    /**
     * A new lookup set while following keeps the key and gives the next sample.
     */
    @Test
    void testLookupChange()
    {
        final FakeFollowLookup first = new FakeFollowLookup();
        first.place(HERO, 1.0, 1.0);
        final FakeFollowLookup second = new FakeFollowLookup(1);
        second.place(HERO, -1.0, 2.0);
        final Camera camera = create(first);
        camera.follow(HERO);
        camera.setFollowLookup(second);

        step(camera, STEP);

        assertEquals(HERO, camera.getFollowKey());
        assertCenter(-1.0, 2.0, camera);
        assertEquals(0, first.getCalls());
        assertThrows(IllegalStateException.class, () -> second.place(FLAG, 0.0, 0.0));
    }

    /**
     * The invalid key, a missing lookup, negative or non-finite time constants, non-positive snap distances and steps
     * are refused with the camera unchanged.
     */
    @Test
    void testRefusals()
    {
        final Camera alone = new Camera(320, 240, 20.0);

        assertEquals("No follow lookup set",
                     assertThrows(IllegalStateException.class, () -> alone.follow(HERO)).getMessage());
        assertEquals("Follow lookup null",
                     assertThrows(IllegalArgumentException.class, () -> alone.setFollowLookup(null)).getMessage());

        final Camera camera = create(new FakeFollowLookup());

        assertEquals("Follow key invalid: 0",
                     assertThrows(IllegalArgumentException.class, () -> camera.follow(Camera.NO_TARGET)).getMessage());
        for (final double value : new double[]
        {
            -1.0, Double.NaN, Double.POSITIVE_INFINITY
        })
        {
            assertEquals("Time constant not zero or positive and finite: " + value,
                         assertThrows(IllegalArgumentException.class, () -> camera.setTimeConstant(value)).getMessage());
        }
        for (final double value : new double[]
        {
            0.0, -1.0, Double.NaN
        })
        {
            assertEquals("Snap distance not positive: " + value,
                         assertThrows(IllegalArgumentException.class, () -> camera.setSnapDistance(value)).getMessage());
        }
        for (final double value : new double[]
        {
            0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY
        })
        {
            assertEquals("Step not positive and finite: " + value,
                         assertThrows(IllegalArgumentException.class, () -> camera.update(value)).getMessage());
        }

        assertFalse(camera.isFollowing());
        assertEquals(0.0, camera.getTimeConstant(), EXACT);
        assertEquals(Double.POSITIVE_INFINITY, camera.getSnapDistance(), EXACT);
    }

    /**
     * A lookup writing a position that is not finite is refused at the update and at the snap, with the camera
     * unchanged and still following.
     */
    @Test
    void testTargetNotFinite()
    {
        final Camera camera = create((key, position) ->
        {
            position[0] = Double.NaN;
            position[1] = 0.0;
            return true;
        });
        camera.setPosition(1.0, 2.0);
        camera.follow(HERO);

        assertEquals("Follow target not finite: NaN, 0.0",
                     assertThrows(IllegalStateException.class, () -> camera.update(STEP)).getMessage());
        assertThrows(IllegalStateException.class, camera::snap);
        assertTrue(camera.isFollowing());
        assertCenter(1.0, 2.0, camera);
    }

    /**
     * A target so far that the smoothed position overflows is refused with the camera unchanged.
     */
    @Test
    void testOverflow()
    {
        final Camera camera = create((key, position) ->
        {
            position[0] = Double.MAX_VALUE;
            position[1] = 0.0;
            return true;
        });
        camera.setPosition(-Double.MAX_VALUE, 0.0);
        camera.setTimeConstant(1.0);
        camera.follow(HERO);

        assertThrows(IllegalArgumentException.class, () -> camera.update(STEP));
        assertEquals(-Double.MAX_VALUE, camera.getX(), EXACT);
    }
}
