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
package com.b3dgs.lionengine.network;

import com.b3dgs.lionengine.Clock;

/**
 * Controllable {@link Clock}: time moves only when the test advances it, so that network timing is verified
 * without real waiting (REQ-NET-017, ADR-0039 section 1, ADR-0045, ADR-0101).
 *
 * <p>
 * Published in the {@code network} test JAR for the tests of the sessions and of the games. Starts at a given value
 * ({@code 0} by default); a start near {@code Long.MAX_VALUE} checks that the code compares times by difference, as
 * {@code System.nanoTime} requires. Test thread; not thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class ControllableNetworkTime implements Clock
{
    /** Nanoseconds per second. */
    private static final double NANOS_PER_SECOND = 1e9;

    /** Current time, in nanoseconds; may wrap. */
    private long nanos;

    /**
     * Creates a time at {@code 0}.
     */
    public ControllableNetworkTime()
    {
        this(0L);
    }

    /**
     * Creates a time at a given value.
     *
     * @param start The first value, in nanoseconds; any value.
     */
    public ControllableNetworkTime(long start)
    {
        nanos = start;
    }

    @Override
    public long nanoTime()
    {
        return nanos;
    }

    /**
     * Moves the time forward.
     *
     * @param durationNanos The duration, in nanoseconds, not negative.
     * @throws IllegalArgumentException If the duration is negative.
     */
    public void advance(long durationNanos)
    {
        if (durationNanos < 0L)
        {
            throw new IllegalArgumentException("A monotonic time never goes back: " + durationNanos);
        }
        nanos += durationNanos;
    }

    /**
     * Moves the time forward.
     *
     * @param durationSeconds The duration, in seconds, not negative; rounded to the nanosecond.
     * @throws IllegalArgumentException If the duration is negative.
     */
    public void advanceSeconds(double durationSeconds)
    {
        advance(Math.round(durationSeconds * NANOS_PER_SECOND));
    }
}
