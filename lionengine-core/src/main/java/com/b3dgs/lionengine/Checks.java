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
 * Checks of the arguments of a method, the same for the whole engine (ADR-0482): each throws an
 * {@link IllegalArgumentException} that names the argument, the rule and the value refused.
 *
 * <p>
 * The message has one form, the name, then {@code must} and the rule, then the value:
 * </p>
 *
 * <pre>
 * Camera must not be null
 * Angle must be finite: NaN
 * Position must be finite: NaN, 2.0
 * Capacity must be positive: 0
 * Frame size must be positive: 320 x 0
 * Step must be finite and positive: 0.0
 * Row must not be negative: -1
 * Elapsed time must be finite and not negative: -0.5
 * Alpha must be in [0, 1]: 1.5
 * </pre>
 *
 * <p>
 * A check that passes allocates nothing, on the condition that its name is a constant: these methods may be called at
 * each step and each frame (REQ-PERF-001). A name made by a concatenation is made before the check, whether it passes
 * or not: such a check writes its own test.
 * </p>
 *
 * <p>
 * Stateless; safe to use from any thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class Checks
{
    /** Rule of a finite value. */
    private static final String FINITE = " must be finite: ";
    /** Rule of a positive integer. */
    private static final String POSITIVE = " must be positive: ";
    /** Separator of the two coordinates of a message. */
    private static final String SEPARATOR = ", ";
    /** Separator of the two sizes of a message. */
    private static final String BY = " x ";

    /**
     * Checks that an argument is not {@code null}.
     *
     * @param <T> The type of the argument.
     * @param value The argument.
     * @param name The name of the argument in the message, with a capital first letter and no unit: a constant.
     * @return The value, to check it where it is stored.
     * @throws IllegalArgumentException If the argument is {@code null}.
     */
    public static <T> T notNull(T value, String name)
    {
        if (value == null)
        {
            throw new IllegalArgumentException(name + " must not be null");
        }
        return value;
    }

    /**
     * Checks that a value is finite: neither infinite nor NaN.
     *
     * @param value The value.
     * @param name The name of the argument in the message, with a capital first letter and no unit: a constant.
     * @return The value, to check it where it is stored.
     * @throws IllegalArgumentException If the value is not finite.
     */
    public static double finite(double value, String name)
    {
        if (!Double.isFinite(value))
        {
            throw new IllegalArgumentException(name + FINITE + value);
        }
        return value;
    }

    /**
     * Checks that the two coordinates of one argument, such as a position, are finite.
     *
     * @param first The first value.
     * @param second The second value.
     * @param name The name of the argument in the message, with a capital first letter and no unit: a constant.
     * @throws IllegalArgumentException If a value is not finite; the message holds both.
     */
    public static void finite(double first, double second, String name)
    {
        if (!Double.isFinite(first) || !Double.isFinite(second))
        {
            throw new IllegalArgumentException(name + FINITE + first + SEPARATOR + second);
        }
    }

    /**
     * Checks that an integer is at least {@code 1}.
     *
     * @param value The value.
     * @param name The name of the argument in the message, with a capital first letter and no unit: a constant.
     * @return The value, to check it where it is stored.
     * @throws IllegalArgumentException If the value is {@code 0} or negative.
     */
    public static int positive(int value, String name)
    {
        if (value < 1)
        {
            throw new IllegalArgumentException(name + POSITIVE + value);
        }
        return value;
    }

    /**
     * Checks that the width and the height of one argument, such as a frame size, are at least {@code 1}.
     *
     * @param width The width.
     * @param height The height.
     * @param name The name of the argument in the message, with a capital first letter and no unit: a constant.
     * @throws IllegalArgumentException If a value is {@code 0} or negative; the message holds both.
     */
    public static void positive(int width, int height, String name)
    {
        if (width < 1 || height < 1)
        {
            throw new IllegalArgumentException(name + POSITIVE + width + BY + height);
        }
    }

    /**
     * Checks that a value is finite and above {@code 0}.
     *
     * @param value The value.
     * @param name The name of the argument in the message, with a capital first letter and no unit: a constant.
     * @return The value, to check it where it is stored.
     * @throws IllegalArgumentException If the value is {@code 0}, negative or not finite.
     */
    public static double positive(double value, String name)
    {
        if (!Double.isFinite(value) || value <= 0.0)
        {
            throw new IllegalArgumentException(name + " must be finite and positive: " + value);
        }
        return value;
    }

    /**
     * Checks that an integer is at least {@code 0}.
     *
     * @param value The value.
     * @param name The name of the argument in the message, with a capital first letter and no unit: a constant.
     * @return The value, to check it where it is stored.
     * @throws IllegalArgumentException If the value is negative.
     */
    public static int notNegative(int value, String name)
    {
        if (value < 0)
        {
            throw new IllegalArgumentException(name + " must not be negative: " + value);
        }
        return value;
    }

    /**
     * Checks that a value is finite and at least {@code 0}; {@code -0.0} is accepted, and returned as it is.
     *
     * @param value The value.
     * @param name The name of the argument in the message, with a capital first letter and no unit: a constant.
     * @return The value, to check it where it is stored.
     * @throws IllegalArgumentException If the value is negative or not finite.
     */
    public static double notNegative(double value, String name)
    {
        if (!Double.isFinite(value) || value < 0.0)
        {
            throw new IllegalArgumentException(name + " must be finite and not negative: " + value);
        }
        return value;
    }

    /**
     * Checks that a value is in {@code [0, 1]}, such as an opacity or a share; {@code -0.0} is accepted, and
     * returned as it is.
     *
     * @param value The value.
     * @param name The name of the argument in the message, with a capital first letter and no unit: a constant.
     * @return The value, to check it where it is stored.
     * @throws IllegalArgumentException If the value is outside {@code [0, 1]} or NaN.
     */
    public static double unit(double value, String name)
    {
        if (!(value >= 0.0 && value <= 1.0))
        {
            throw new IllegalArgumentException(name + " must be in [0, 1]: " + value);
        }
        return value;
    }

    /**
     * No instance.
     */
    private Checks()
    {
        throw new UnsupportedOperationException();
    }
}
