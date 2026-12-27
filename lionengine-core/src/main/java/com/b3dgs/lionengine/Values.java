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
 * Small operations on values: between two of them ({@link #lerp(double, double, double)}), toward one by a step
 * ({@link #approach(double, double, double)}), around a period ({@link #wrap(double, double)}).
 *
 * <p>
 * Only the basic operations of a {@code double} and {@link Math#floor(double)} are used, so the results are the same
 * bits on every machine. The arguments are not checked, since these run in loops: a value that is not a number gives
 * what each method documents. Nothing is allocated. Any thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class Values
{
    /**
     * Returns the value at a part of the way from a value to another one, computed as
     * {@code from + (to - from) * part}.
     *
     * <p>
     * It is exactly {@code from} at {@code 0}. At {@code 1} it may differ from {@code to} by the rounding of the
     * difference, one unit in the last place for two values of the same order, and by more when {@code from} is far
     * larger than {@code to}: compare {@code part} with {@code 1}, not the result with {@code to}, to know that the
     * way ended. A part outside of {@code [0, 1]} goes on along the same line.
     * </p>
     *
     * @param from The value at {@code 0}.
     * @param to The value at {@code 1}.
     * @param part The part of the way.
     * @return The value between both; not a number when an argument is.
     */
    public static double lerp(double from, double to, double part)
    {
        return from + (to - from) * part;
    }

    /**
     * Moves a value toward a target by a step at most, never past it: the target itself, to the bit, once the step
     * reaches it.
     *
     * @param value The value.
     * @param target The value to reach, on either side.
     * @param step The largest change, positive, or {@code 0} to stay in place.
     * @return The value moved; not a number when an argument is.
     */
    public static double approach(double value, double target, double step)
    {
        return value < target ? Math.min(target, value + step) : Math.max(target, value - step);
    }

    /**
     * Wraps a value into a period: {@code -1} in a period of {@code 10} is {@code 9}. A value just below a multiple of
     * the period, whose rounded rest would be the period itself, gives {@code 0}.
     *
     * @param value The value, negative or not.
     * @param period The period, positive.
     * @return The value in {@code [0, period)}; {@code 0} when it cannot be computed, a value or a period that is not
     *         finite or a period of {@code 0}.
     */
    public static double wrap(double value, double period)
    {
        final double wrapped = value - period * Math.floor(value / period);
        return wrapped >= 0.0 && wrapped < period ? wrapped : 0.0;
    }

    /**
     * Private constructor.
     */
    private Values()
    {
        throw new UnsupportedOperationException();
    }
}
