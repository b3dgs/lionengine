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
package com.b3dgs.lionengine.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Test the frame of an {@link Animation} at a time and at a progress: the one an {@link Animator} shows, for every
 * loop mode (ADR-0461).
 */
final class AnimationTimeTest
{
    /** Cells of the animations. */
    private static final int[] CELLS =
    {
        10, 11, 12, 13
    };
    /** Durations of the frames, sums of powers of two, so that every time of the test is exact. */
    private static final double[] DURATIONS =
    {
        0.25, 0.5, 0.125, 1.0
    };
    /** Step of the comparison with an animator. */
    private static final double STEP = 1.0 / 16.0;

    /**
     * Creates the test.
     */
    AnimationTimeTest()
    {
        super();
    }

    /**
     * Checks that an animation gives at each time the frame an animator shows after as many steps.
     *
     * @param animation The animation.
     */
    private static void assertAsAnimator(Animation animation)
    {
        final Animator animator = new Animator();
        animator.play(animation);
        for (int i = 0; i < 200; i++)
        {
            assertEquals(animator.getFrame(), animation.getFrameAt(i * STEP), "Step " + i);
            animator.update(STEP);
        }
    }

    /**
     * The frame at a time is the one of an animator, whatever the loop mode, the durations equal or not.
     *
     * @param loop The loop mode.
     */
    @ParameterizedTest
    @EnumSource
    void testAsAnimator(AnimationLoop loop)
    {
        assertAsAnimator(new Animation(CELLS, DURATIONS, loop));
        assertAsAnimator(new Animation(CELLS, 0.125, loop));
        assertAsAnimator(new Animation(new int[]
        {
            3, 5
        }, new double[]
        {
            0.5, 0.25
        }, loop));
        assertAsAnimator(new Animation(new int[]
        {
            7
        }, 0.25, loop));
    }

    /**
     * The duration of a pass counts the frames of the way back of a ping-pong.
     */
    @Test
    void testDuration()
    {
        assertEquals(1.875, new Animation(CELLS, DURATIONS, AnimationLoop.ONCE).getDuration());
        assertEquals(1.875, new Animation(CELLS, DURATIONS, AnimationLoop.LOOP).getDuration());
        assertEquals(2.5, new Animation(CELLS, DURATIONS, AnimationLoop.PING_PONG).getDuration());
        assertEquals(0.75, new Animation(CELLS, 0.125, AnimationLoop.PING_PONG).getDuration());
        assertEquals(0.125, new Animation(new int[1], 0.125, AnimationLoop.PING_PONG).getDuration());
    }

    /**
     * An animation played once keeps its last frame, one that loops goes on at any time, and a time before the start
     * shows the first frame.
     */
    @Test
    void testOutside()
    {
        final Animation once = new Animation(CELLS, DURATIONS, AnimationLoop.ONCE);
        final Animation loop = new Animation(CELLS, 0.125, AnimationLoop.LOOP);

        assertEquals(13, once.getFrameAt(1e300));
        assertEquals(13, new Animation(CELLS, 0.125, AnimationLoop.ONCE).getFrameAt(1e300));
        assertEquals(11, loop.getFrameAt(1000.0 * loop.getDuration() + 0.125));
        assertEquals(10, once.getFrameAt(-0.5));
        assertEquals(10, loop.getFrameAt(-0.5));
        assertThrows(IllegalArgumentException.class, () -> once.getFrameAt(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> loop.getFrameAt(Double.POSITIVE_INFINITY));
    }

    /**
     * The progress spreads frames of one duration evenly, the last one at the end, whatever the loop mode.
     *
     * @param progress The progress.
     * @param once The cell of an animation played once or that loops.
     * @param back The cell of a ping-pong.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-1.0, 10, 10", "0.0, 10, 10", "0.24, 10, 11", "0.25, 11, 11", "0.5, 12, 13", "0.75, 13, 12", "1.0, 13, 11",
        "2.0, 13, 11"
    })
    void testProgressEven(double progress, int once, int back)
    {
        assertEquals(once, new Animation(CELLS, 0.1, AnimationLoop.ONCE).getFrameAtProgress(progress));
        assertEquals(once, new Animation(CELLS, 0.1, AnimationLoop.LOOP).getFrameAtProgress(progress));
        assertEquals(back, new Animation(CELLS, 0.1, AnimationLoop.PING_PONG).getFrameAtProgress(progress));
    }

    /**
     * The progress gives each frame a share of its duration.
     */
    @Test
    void testProgressUneven()
    {
        final Animation blow = new Animation(CELLS, DURATIONS, AnimationLoop.LOOP);

        assertEquals(10, blow.getFrameAtProgress(0.13));
        assertEquals(11, blow.getFrameAtProgress(0.14));
        assertEquals(12, blow.getFrameAtProgress(0.41));
        assertEquals(13, blow.getFrameAtProgress(0.47));
        assertEquals(13, blow.getFrameAtProgress(1.0));
        assertThrows(IllegalArgumentException.class, () -> blow.getFrameAtProgress(Double.NaN));
    }

    /**
     * Reading a frame allocates nothing.
     */
    @Test
    void testAllocation()
    {
        final Animation walk = new Animation(CELLS, DURATIONS, AnimationLoop.PING_PONG);
        final int[] sum = new int[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                sum[0] += walk.getFrameAt(i * STEP) + walk.getFrameAtProgress(i / 1000.0);
            }
        }, 1024L);

        assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
    }
}
