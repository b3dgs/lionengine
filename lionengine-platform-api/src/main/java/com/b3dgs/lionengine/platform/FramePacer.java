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
package com.b3dgs.lionengine.platform;

import java.util.concurrent.locks.LockSupport;

import com.b3dgs.lionengine.LoopDriver;

/**
 * Pacing of the frames of a platform that runs its loop itself: how long a frame lasts, and the wait for its end
 * (ADR-0052, ADR-0448, ADR-0459).
 *
 * <p>
 * A frame lasts one refresh period of the display mode in effect ({@value #DEFAULT_REFRESH_RATE} Hz when the monitor
 * does not report it), at most the frame rate cap of the loop, at most {@value #BACKGROUND_RATE} Hz in the background.
 * Times are in nanoseconds of {@link System#nanoTime()}. Stateless: any thread; allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class FramePacer
{
    /** Refresh rate used when the monitor does not report it, in Hz. */
    public static final int DEFAULT_REFRESH_RATE = 60;
    /** Largest frame rate in the background, in Hz (ADR-0052). */
    public static final int BACKGROUND_RATE = 10;
    /** Nanoseconds per second. */
    private static final long NANOS_PER_SECOND = 1_000_000_000L;

    /**
     * Returns the refresh rate of a display mode.
     *
     * @param mode The display mode.
     * @return The refresh rate in Hz, {@value #DEFAULT_REFRESH_RATE} when unknown.
     */
    private static int getRefreshRate(DisplayMode mode)
    {
        return mode.isRefreshRateKnown() ? mode.refreshRate() : DEFAULT_REFRESH_RATE;
    }

    /**
     * Returns the frame rate in the foreground: the smallest one of the refresh rate and of the cap when there is one.
     *
     * @param mode The display mode.
     * @param maxFrameRate The frame rate cap of the loop, in Hz, {@link LoopDriver#UNCAPPED} for none.
     * @return The rate, in Hz.
     */
    private static int getRate(DisplayMode mode, int maxFrameRate)
    {
        final int rate = getRefreshRate(mode);
        return maxFrameRate > LoopDriver.UNCAPPED ? Math.min(rate, maxFrameRate) : rate;
    }

    /**
     * Returns the time a frame lasts in the foreground: the smallest rate of the refresh rate and of the cap when there
     * is one.
     *
     * @param mode The display mode in effect (never {@code null}).
     * @param maxFrameRate The frame rate cap of the loop, in Hz, {@link LoopDriver#UNCAPPED} for none.
     * @return The period, in nanoseconds (positive).
     */
    public static long getPeriod(DisplayMode mode, int maxFrameRate)
    {
        return NANOS_PER_SECOND / getRate(mode, maxFrameRate);
    }

    /**
     * Returns the time a frame lasts in the background: the smallest rate of the refresh rate, of the cap when there is
     * one, and of {@value #BACKGROUND_RATE} Hz.
     *
     * @param mode The display mode in effect (never {@code null}).
     * @param maxFrameRate The frame rate cap of the loop, in Hz, {@link LoopDriver#UNCAPPED} for none.
     * @return The period, in nanoseconds (positive).
     */
    public static long getBackgroundPeriod(DisplayMode mode, int maxFrameRate)
    {
        return NANOS_PER_SECOND / Math.min(getRate(mode, maxFrameRate), BACKGROUND_RATE);
    }

    /**
     * Tells whether a frame rate cap is below the refresh rate of a display mode: the cap paces the frames then, not
     * the refreshes (ADR-0448).
     *
     * @param mode The display mode in effect (never {@code null}).
     * @param maxFrameRate The frame rate cap of the loop, in Hz, {@link LoopDriver#UNCAPPED} for none.
     * @return {@code true} if the cap paces the frames.
     */
    public static boolean isCapped(DisplayMode mode, int maxFrameRate)
    {
        return maxFrameRate > LoopDriver.UNCAPPED && maxFrameRate < getRefreshRate(mode);
    }

    /**
     * Waits until a time, or until the calling thread is interrupted: the wait then ends at once and the interrupt flag
     * stays set, for the platform to stop its loop. Returns at once when the time is past.
     *
     * @param deadline The time to wait for, in nanoseconds of {@link System#nanoTime()}.
     */
    public static void waitUntil(long deadline)
    {
        long remaining = deadline - System.nanoTime();
        while (remaining > 0L && !Thread.currentThread().isInterrupted())
        {
            LockSupport.parkNanos(remaining);
            remaining = deadline - System.nanoTime();
        }
    }

    /**
     * Private constructor.
     */
    private FramePacer()
    {
        throw new UnsupportedOperationException();
    }
}
