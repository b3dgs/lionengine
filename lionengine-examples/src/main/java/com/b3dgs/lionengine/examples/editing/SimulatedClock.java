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
package com.b3dgs.lionengine.examples.editing;

import com.b3dgs.lionengine.runtime.Clock;

/**
 * Clock moved by the examples of the package, in nanoseconds.
 */
final class SimulatedClock implements Clock
{
    /** Current time, in nanoseconds. */
    private long nanos;

    /**
     * Creates a clock at time {@code 0}.
     */
    SimulatedClock()
    {
        super();
    }

    /**
     * Moves the clock.
     *
     * @param delta The time to add, in nanoseconds.
     */
    void advance(long delta)
    {
        nanos += delta;
    }

    @Override
    public long nanoTime()
    {
        return nanos;
    }
}
