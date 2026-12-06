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
package com.b3dgs.lionengine.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * Test of {@link FrameStats}.
 */
final class FrameStatsTest
{
    /** Tolerance of the real values. */
    private static final double EPSILON = 1.0E-9;

    /**
     * An empty window answers zero everywhere.
     */
    @Test
    void testEmpty()
    {
        final FrameStats stats = new FrameStats();

        assertEquals(FrameStats.DEFAULT_FRAMES, stats.getCapacity());
        assertEquals(0, stats.getCount());
        assertEquals(0.0, stats.getTotalSeconds());
        assertEquals(0.0, stats.getAverageSeconds());
        assertEquals(0.0, stats.getMaxSeconds());
        assertEquals(0.0, stats.getFramesPerSecond());
        assertEquals(0.0, stats.getStepsPerSecond());
        assertThrows(IllegalArgumentException.class, () -> stats.getSeconds(0));
    }

    /**
     * The frames and their steps fill the window, the newest at age {@code 0}; the rates divide by the total time.
     */
    @Test
    void testFrames()
    {
        final FrameStats stats = new FrameStats(4);
        stats.frame(0.0);
        stats.step();
        stats.frame(0.02);
        stats.step();
        stats.step();
        stats.frame(0.03);

        assertEquals(3, stats.getCount());
        assertEquals(0.03, stats.getSeconds(0), EPSILON);
        assertEquals(2, stats.getSteps(0));
        assertEquals(0.02, stats.getSeconds(1), EPSILON);
        assertEquals(1, stats.getSteps(1));
        assertEquals(0.0, stats.getSeconds(2), EPSILON);
        assertEquals(0, stats.getSteps(2));
        assertEquals(0.05, stats.getTotalSeconds(), EPSILON);
        assertEquals(0.05 / 3.0, stats.getAverageSeconds(), EPSILON);
        assertEquals(0.03, stats.getMaxSeconds(), EPSILON);
        assertEquals(60.0, stats.getFramesPerSecond(), EPSILON);
        assertEquals(60.0, stats.getStepsPerSecond(), EPSILON);
        assertThrows(IllegalArgumentException.class, () -> stats.getSteps(3));
        assertThrows(IllegalArgumentException.class, () -> stats.getSeconds(-1));
    }

    /**
     * The oldest frame leaves a full window.
     */
    @Test
    void testRing()
    {
        final FrameStats stats = new FrameStats(2);
        stats.frame(0.5);
        stats.frame(0.1);
        stats.frame(0.2);

        assertEquals(2, stats.getCount());
        assertEquals(0.2, stats.getSeconds(0), EPSILON);
        assertEquals(0.1, stats.getSeconds(1), EPSILON);
        assertEquals(0.2, stats.getMaxSeconds(), EPSILON);
        assertEquals(2.0 / 0.3, stats.getFramesPerSecond(), EPSILON);
    }

    /**
     * Clearing empties the window and forgets the pending steps.
     */
    @Test
    void testClear()
    {
        final FrameStats stats = new FrameStats(3);
        stats.frame(0.1);
        stats.step();
        stats.clear();
        stats.frame(0.1);

        assertEquals(1, stats.getCount());
        assertEquals(0, stats.getSteps(0));
    }

    /**
     * Invalid sizes and times are refused, and a refused time changes nothing.
     */
    @Test
    void testInvalid()
    {
        assertThrows(IllegalArgumentException.class, () -> new FrameStats(0));
        assertThrows(IllegalArgumentException.class, () -> new FrameStats(FrameStats.MAX_FRAMES + 1));
        assertEquals(FrameStats.MAX_FRAMES, new FrameStats(FrameStats.MAX_FRAMES).getCapacity());
        final FrameStats stats = new FrameStats(1);
        assertThrows(IllegalArgumentException.class, () -> stats.frame(-0.1));
        assertThrows(IllegalArgumentException.class, () -> stats.frame(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> stats.frame(Double.POSITIVE_INFINITY));
        assertEquals(0, stats.getCount());
    }
}
