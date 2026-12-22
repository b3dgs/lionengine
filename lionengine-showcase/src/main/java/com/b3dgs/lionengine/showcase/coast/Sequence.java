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
package com.b3dgs.lionengine.showcase.coast;

/**
 * A fixed sequence of numbers: the same seed gives the same numbers on every platform, which keeps the roadside and the
 * traffic the same in every run.
 */
final class Sequence
{
    /** Multiplier of the sequence. */
    private static final long MULTIPLIER = 6_364_136_223_846_793_005L;
    /** Increment of the sequence. */
    private static final long INCREMENT = 1_442_695_040_888_963_407L;
    /** Bits dropped from a number of the sequence. */
    private static final int SHIFT = 33;

    /** Last number of the sequence, before its bits are dropped. */
    private long last;

    /**
     * Creates the sequence.
     *
     * @param seed The number the sequence starts from.
     */
    Sequence(long seed)
    {
        last = seed;
    }

    /**
     * Starts the sequence again.
     *
     * @param seed The number the sequence starts from.
     */
    void restart(long seed)
    {
        last = seed;
    }

    /**
     * Returns the next number of the sequence.
     *
     * @return A number, positive or zero.
     */
    int next()
    {
        last = last * MULTIPLIER + INCREMENT;
        return (int) (last >>> SHIFT);
    }

    /**
     * Returns the next number of the sequence, under a bound.
     *
     * @param bound The number of values, strictly positive.
     * @return A number in {@code [0, bound)}.
     */
    int next(int bound)
    {
        return next() % bound;
    }
}
