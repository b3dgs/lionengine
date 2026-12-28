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
package com.b3dgs.lionengine.classlib.web.java.util.concurrent.locks;

import java.util.HashSet;
import java.util.Set;

/**
 * {@code java.util.concurrent.locks.LockSupport} in the browser: one permit for each thread, which
 * {@link #park(Object)} waits for and takes.
 *
 * @since 11.0.0
 */
public final class TLockSupport
{
    /** Nanoseconds in a millisecond. */
    private static final long NANOS_PER_MILLI = 1_000_000L;
    /** Threads given a permit they did not take yet. */
    private static final Set<Thread> PERMITS = new HashSet<>();

    /**
     * Gives a thread its permit.
     *
     * @param thread The thread, {@code null} for no effect.
     */
    public static void unpark(Thread thread)
    {
        if (thread != null)
        {
            synchronized (PERMITS)
            {
                PERMITS.add(thread);
                PERMITS.notifyAll();
            }
        }
    }

    /**
     * Waits for the permit of the calling thread, or for its interruption, which stays set.
     *
     * @param blocker Not used.
     */
    public static void park(Object blocker)
    {
        final Thread thread = Thread.currentThread();
        synchronized (PERMITS)
        {
            while (!PERMITS.remove(thread) && !thread.isInterrupted())
            {
                pause(0L);
            }
        }
    }

    /**
     * Waits for the permit of the calling thread, at most for a time.
     *
     * @param nanos The time in nanoseconds, rounded up to a millisecond.
     */
    public static void parkNanos(long nanos)
    {
        final Thread thread = Thread.currentThread();
        synchronized (PERMITS)
        {
            if (!PERMITS.remove(thread) && !thread.isInterrupted() && nanos > 0L)
            {
                pause((nanos + NANOS_PER_MILLI - 1L) / NANOS_PER_MILLI);
                PERMITS.remove(thread);
            }
        }
    }

    /**
     * Waits for a permit given to a thread.
     *
     * @param millis The longest time in milliseconds, {@code 0} without limit.
     */
    private static void pause(long millis)
    {
        try
        {
            PERMITS.wait(millis);
        }
        catch (@SuppressWarnings("unused") final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Private constructor.
     */
    private TLockSupport()
    {
        throw new UnsupportedOperationException();
    }
}
