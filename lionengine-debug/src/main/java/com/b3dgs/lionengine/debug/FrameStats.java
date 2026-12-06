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

/**
 * Frame times and simulation steps of the last frames, for a debug overlay (ADR-0212, REQ-DEBUG-001).
 *
 * <p>
 * The game calls {@link #step()} in each update and {@link #frame(double)} in each render, with the real elapsed time
 * the loop gives the render callback ({@code unscaledDeltaSeconds}): the time between two frames, whatever the pause
 * and the time scale, capped by the lag cap of the loop. The statistics cover the last {@link #getCapacity()} frames
 * (the window, {@value #DEFAULT_FRAMES} by default, one second at 60 frames per second); the steps counted since the
 * previous frame belong to the next one. The first frame of a loop has an elapsed time of {@code 0}: it counts in the
 * window like any other.
 * </p>
 *
 * <p>
 * Runtime thread only; nothing is allocated after the constructor.
 * </p>
 *
 * @since 11.0.0
 */
public final class FrameStats
{
    /** Default number of frames of the window. */
    public static final int DEFAULT_FRAMES = 60;
    /** Largest number of frames of the window: one minute at 60 frames per second. */
    public static final int MAX_FRAMES = 3600;

    /** Elapsed time of each frame of the window, in seconds, a ring from {@link #next}. */
    private final double[] seconds;
    /** Steps of each frame of the window, a ring from {@link #next}. */
    private final int[] steps;
    /** Number of frames in the window. */
    private int count;
    /** Slot of the next frame. */
    private int next;
    /** Steps counted since the last frame. */
    private int pending;

    /**
     * Creates the statistics over {@value #DEFAULT_FRAMES} frames.
     */
    public FrameStats()
    {
        this(DEFAULT_FRAMES);
    }

    /**
     * Creates the statistics over a number of frames.
     *
     * @param frames The number of frames of the window, in [1, {@value #MAX_FRAMES}].
     * @throws IllegalArgumentException If the number is outside its range.
     */
    public FrameStats(int frames)
    {
        if (frames < 1 || frames > MAX_FRAMES)
        {
            throw new IllegalArgumentException("Frames outside [1, " + MAX_FRAMES + "]: " + frames);
        }
        seconds = new double[frames];
        steps = new int[frames];
    }

    /**
     * Counts one simulation step, given to the next frame.
     */
    public void step()
    {
        if (pending < Integer.MAX_VALUE)
        {
            pending++;
        }
    }

    /**
     * Adds a frame to the window, with the steps counted since the previous one; the oldest frame leaves a full
     * window.
     *
     * @param elapsedSeconds The real time elapsed since the previous frame, in seconds, positive or zero and finite.
     * @throws IllegalArgumentException If the time is negative or not finite; nothing changes then.
     */
    public void frame(double elapsedSeconds)
    {
        if (!Double.isFinite(elapsedSeconds) || elapsedSeconds < 0.0)
        {
            throw new IllegalArgumentException("Elapsed time negative or not finite: " + elapsedSeconds);
        }
        seconds[next] = elapsedSeconds;
        steps[next] = pending;
        pending = 0;
        next = (next + 1) % seconds.length;
        count = Math.min(count + 1, seconds.length);
    }

    /**
     * Empties the window and forgets the steps counted since the last frame.
     */
    public void clear()
    {
        count = 0;
        next = 0;
        pending = 0;
    }

    /**
     * Returns the number of frames the window holds at most.
     *
     * @return The capacity of the window.
     */
    public int getCapacity()
    {
        return seconds.length;
    }

    /**
     * Returns the number of frames in the window.
     *
     * @return The number of frames, from {@code 0} to {@link #getCapacity()}.
     */
    public int getCount()
    {
        return count;
    }

    /**
     * Returns the elapsed time of a frame of the window.
     *
     * @param age The age of the frame: {@code 0} for the last frame, {@code getCount() - 1} for the oldest.
     * @return The elapsed time of the frame, in seconds.
     * @throws IllegalArgumentException If the age is outside [0, {@link #getCount()}).
     */
    public double getSeconds(int age)
    {
        return seconds[slot(age)];
    }

    /**
     * Returns the steps of a frame of the window: those counted between the previous frame and it.
     *
     * @param age The age of the frame: {@code 0} for the last frame, {@code getCount() - 1} for the oldest.
     * @return The steps of the frame.
     * @throws IllegalArgumentException If the age is outside [0, {@link #getCount()}).
     */
    public int getSteps(int age)
    {
        return steps[slot(age)];
    }

    /**
     * Returns the time of the frames of the window, summed.
     *
     * @return The total time, in seconds, {@code 0} for an empty window.
     */
    public double getTotalSeconds()
    {
        double total = 0.0;
        for (int age = 0; age < count; age++)
        {
            total += seconds[slot(age)];
        }
        return total;
    }

    /**
     * Returns the mean elapsed time of the frames of the window.
     *
     * @return The mean time, in seconds, {@code 0} for an empty window.
     */
    public double getAverageSeconds()
    {
        double average = 0.0;
        if (count > 0)
        {
            average = getTotalSeconds() / count;
        }
        return average;
    }

    /**
     * Returns the longest elapsed time of the frames of the window: the worst frame.
     *
     * @return The longest time, in seconds, {@code 0} for an empty window.
     */
    public double getMaxSeconds()
    {
        double max = 0.0;
        for (int age = 0; age < count; age++)
        {
            max = Math.max(max, seconds[slot(age)]);
        }
        return max;
    }

    /**
     * Returns the frames per second over the window: its frames divided by its total time.
     *
     * @return The frames per second, {@code 0} when the window holds no time.
     */
    public double getFramesPerSecond()
    {
        return perSecond(count);
    }

    /**
     * Returns the simulation steps per second over the window: its steps divided by its total time.
     *
     * @return The steps per second, {@code 0} when the window holds no time.
     */
    public double getStepsPerSecond()
    {
        long total = 0L;
        for (int age = 0; age < count; age++)
        {
            total += steps[slot(age)];
        }
        return perSecond(total);
    }

    /**
     * Divides a number by the total time of the window.
     *
     * @param value The number.
     * @return The number per second, {@code 0} when the window holds no time.
     */
    private double perSecond(long value)
    {
        final double total = getTotalSeconds();
        double rate = 0.0;
        if (total > 0.0)
        {
            rate = (double) value / total;
        }
        return rate;
    }

    /**
     * Returns the slot of a frame of the window.
     *
     * @param age The age of the frame, {@code 0} for the last one.
     * @return The slot in the rings.
     * @throws IllegalArgumentException If the age is outside [0, {@link #getCount()}).
     */
    private int slot(int age)
    {
        if (age < 0 || age >= count)
        {
            throw new IllegalArgumentException("Frame age outside [0, " + count + "): " + age);
        }
        return Math.floorMod(next - 1 - age, seconds.length);
    }
}
