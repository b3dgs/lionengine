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
package com.b3dgs.lionengine;

/**
 * Hash of the state of a simulation, to compare two runs step by step: a replay with its recording, or the machines of
 * a lockstep session (REQ-DET-004, ADR-0560).
 *
 * <p>
 * The game adds the values that matter (positions, health, resources, the draws of its random source) in an order that
 * is the same in every run, by object id for example, then reads {@link #get()}. Two runs that added the same values in
 * the same order have the same hash; two that differ by one bit have, in practice, different ones. The numbers are the
 * same on every platform. Not meant for security. Allocates nothing. Not thread-safe: one thread at a time.
 * </p>
 *
 * @since 11.0.0
 */
public final class StateHash
{
    /** Increment of the state at each value: the golden gamma of SplitMix64, so that a zero still changes the hash. */
    private static final long GAMMA = 0x9E37_79B9_7F4A_7C15L;

    /** The state. */
    private long state;

    /**
     * Creates a hash of nothing.
     */
    public StateHash()
    {
        super();
    }

    /**
     * Starts again from nothing.
     */
    public void clear()
    {
        state = 0L;
    }

    /**
     * Adds an integer value.
     *
     * @param value The value.
     */
    public void add(long value)
    {
        state = RandomSource.mix64(state + GAMMA ^ value);
    }

    /**
     * Adds a number by its bits: {@code 0.0} and {@code -0.0} differ, every {@code NaN} is the same.
     *
     * @param value The value.
     */
    public void add(double value)
    {
        add(Double.doubleToLongBits(value));
    }

    /**
     * Adds a flag.
     *
     * @param value The value.
     */
    public void add(boolean value)
    {
        add(Boolean.compare(value, false));
    }

    /**
     * Returns the hash of the values added since the creation or the last {@link #clear()}.
     *
     * @return The hash, {@code 0} for nothing.
     */
    public long get()
    {
        return state;
    }
}
