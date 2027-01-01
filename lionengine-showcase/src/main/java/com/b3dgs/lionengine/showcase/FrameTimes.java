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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.composition.LoopHook;

/**
 * The time of the last frames of a game, for the frame-time measurement of REQ-PERF-002 (ADR-0117, ADR-0145).
 *
 * <p>
 * A frame is one iteration of the loop: its update steps, then its render, from the start of its first callback to
 * the end of the presentation of its commands, read on the clock of the loop. The buffer swap the platform does after
 * the presentation, and the time the GPU takes, are not part of it. The last {@link #getCapacity()} frames are kept in
 * a ring allocated once, so that measuring allocates nothing. It is the {@link LoopHook} of a loop that needs no other:
 * a game that has one of its own calls {@link #begin()} and {@link #end()} from it. Runtime thread only: another thread
 * reads the times through an event posted to the inbox of the loop.
 * </p>
 *
 * @since 11.0.0
 */
public final class FrameTimes implements LoopHook
{
    /** Default capacity: one minute of frames at 60 frames per second. */
    public static final int DEFAULT_CAPACITY = 3600;

    /** The clock of the loop. */
    private final Clock clock;
    /** Durations of the last frames, in nanoseconds, in a ring. */
    private final long[] durations;
    /** Frames measured since the creation. */
    private long count;
    /** Start of the current frame, in nanoseconds. */
    private long start;
    /** {@code true} between the start and the end of a frame. */
    private boolean started;

    /**
     * Creates the measurement.
     *
     * @param clock The clock of the loop.
     * @param capacity The number of frames kept, at least {@code 1}.
     * @throws IllegalArgumentException If the capacity is below {@code 1}.
     */
    public FrameTimes(Clock clock, int capacity)
    {
        Checks.positive(capacity, "Capacity");
        this.clock = clock;
        durations = new long[capacity];
    }

    /**
     * Starts the frame if it is not started yet; called at the start of each update step and of the render.
     */
    public void begin()
    {
        if (!started)
        {
            start = clock.nanoTime();
            started = true;
        }
    }

    /**
     * Ends the frame; called at the end of the render, once its commands are presented. Does nothing without a start.
     */
    public void end()
    {
        if (started)
        {
            durations[(int) (count % durations.length)] = clock.nanoTime() - start;
            count++;
            started = false;
        }
    }

    /**
     * Creates the loop hook of a game: it measures each frame, and runs the input of the game before the input states
     * of the wiring advance.
     *
     * @param input The input of the game, run at each step.
     * @return The hook.
     */
    LoopHook createHook(Runnable input)
    {
        return new InputHook(this, input);
    }

    @Override
    public void beforeStep()
    {
        begin();
    }

    @Override
    public void beforeRender()
    {
        begin();
    }

    @Override
    public void afterRender()
    {
        end();
    }

    /**
     * Returns the number of frames measured since the creation.
     *
     * @return The number of frames ended.
     */
    public long getCount()
    {
        return count;
    }

    /**
     * Returns the number of frames kept.
     *
     * @return The capacity.
     */
    public int getCapacity()
    {
        return durations.length;
    }

    /**
     * Copies the durations of the last frames, the oldest first.
     *
     * @param into The array receiving them; its length is the most frames copied.
     * @return The number of durations copied: the smallest of the frames measured, the capacity and the length.
     */
    public int copyLast(long[] into)
    {
        final int copied = (int) Math.min(Math.min(count, durations.length), into.length);
        for (int i = 0; i < copied; i++)
        {
            into[i] = durations[(int) ((count - copied + i) % durations.length)];
        }
        return copied;
    }

    /**
     * The loop hook of a game: the measurement, and the input of the game.
     */
    private static final class InputHook implements LoopHook
    {
        /** The frame times. */
        private final FrameTimes times;
        /** The input of the game. */
        private final Runnable input;

        /**
         * Creates the hook.
         *
         * @param times The frame times.
         * @param input The input of the game, run at each step.
         */
        InputHook(FrameTimes times, Runnable input)
        {
            this.times = times;
            this.input = input;
        }

        @Override
        public void beforeStep()
        {
            times.begin();
            input.run();
        }

        @Override
        public void beforeRender()
        {
            times.begin();
        }

        @Override
        public void afterRender()
        {
            times.end();
        }
    }
}
