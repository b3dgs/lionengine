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
package com.b3dgs.lionengine.showcase;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * Test {@link FrameTimes}: a frame from its first callback to the end of its render, the ring of the last frames and
 * the copy, oldest first (REQ-PERF-002, ADR-0145).
 */
final class FrameTimesTest
{
    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];

    /**
     * Creates the test.
     */
    FrameTimesTest()
    {
        super();
    }

    /**
     * Runs a frame of two update steps then a render.
     *
     * @param times The measurement.
     * @param duration The duration of the frame, in nanoseconds.
     */
    private void frame(FrameTimes times, long duration)
    {
        times.begin();
        now[0] += duration / 2;
        times.begin();
        now[0] += duration - duration / 2;
        times.end();
        now[0] += 1000L;
    }

    /**
     * The capacity is at least one frame.
     */
    @Test
    void testCapacity()
    {
        assertThrows(IllegalArgumentException.class, () -> new FrameTimes(() -> now[0], 0));
        assertEquals(FrameTimes.DEFAULT_CAPACITY, new FrameTimes(() -> now[0], FrameTimes.DEFAULT_CAPACITY).getCapacity());
    }

    /**
     * A frame lasts from its first begin to its end; an end without a begin counts nothing.
     */
    @Test
    void testFrame()
    {
        final FrameTimes times = new FrameTimes(() -> now[0], 4);
        times.end();
        assertEquals(0L, times.getCount());

        frame(times, 300L);
        frame(times, 500L);

        final long[] copy = new long[4];
        assertEquals(2, times.copyLast(copy));
        assertArrayEquals(new long[]
        {
            300L, 500L, 0L, 0L
        }, copy);
        assertEquals(2L, times.getCount());
    }

    /**
     * The ring keeps the last frames; a copy shorter than the ring takes the most recent ones, oldest first.
     */
    @Test
    void testRing()
    {
        final FrameTimes times = new FrameTimes(() -> now[0], 3);
        for (int i = 1; i <= 5; i++)
        {
            frame(times, i * 100L);
        }

        final long[] all = new long[4];
        assertEquals(3, times.copyLast(all));
        assertArrayEquals(new long[]
        {
            300L, 400L, 500L, 0L
        }, all);
        final long[] last = new long[2];
        assertEquals(2, times.copyLast(last));
        assertArrayEquals(new long[]
        {
            400L, 500L
        }, last);
        assertEquals(5L, times.getCount());
    }

    /**
     * As the hook of a loop, a frame lasts from its first step, or its render without a step, to the end of its
     * render.
     */
    @Test
    void testLoopHook()
    {
        final FrameTimes times = new FrameTimes(() -> now[0], 2);
        times.beforeStep();
        now[0] += 100L;
        times.beforeStep();
        now[0] += 100L;
        times.beforeRender();
        now[0] += 100L;
        times.afterRender();
        now[0] += 1000L;
        times.beforeRender();
        now[0] += 50L;
        times.afterRender();

        final long[] copy = new long[2];
        assertEquals(2, times.copyLast(copy));
        assertArrayEquals(new long[]
        {
            300L, 50L
        }, copy);
    }
}
