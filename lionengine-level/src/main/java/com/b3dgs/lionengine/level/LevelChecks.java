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
package com.b3dgs.lionengine.level;

import java.util.List;

/**
 * The checks of the values of the model of a level, shared by its records: each refuses a wrong value with an
 * {@link IllegalArgumentException} naming it.
 */
final class LevelChecks
{
    /** Error end: a value that must not be {@code null}. */
    private static final String ERROR_NULL = " must not be null";

    /**
     * Checks a name: a text of one character or more.
     *
     * @param name The name.
     * @param what What the name names, for the error.
     * @return The name.
     * @throws IllegalArgumentException If the name is {@code null} or empty.
     */
    static String checkName(String name, String what)
    {
        if (name == null || name.isEmpty())
        {
            throw new IllegalArgumentException(what + " must not be null or empty");
        }
        return name;
    }

    /**
     * Checks a value that must be given.
     *
     * @param <T> The type of the value.
     * @param value The value.
     * @param what What the value is, for the error.
     * @return The value.
     * @throws IllegalArgumentException If the value is {@code null}.
     */
    static <T> T checkNotNull(T value, String what)
    {
        if (value == null)
        {
            throw new IllegalArgumentException(what + ERROR_NULL);
        }
        return value;
    }

    /**
     * Copies a list whose elements must be given.
     *
     * @param <T> The type of the elements.
     * @param list The list.
     * @param what What the list holds, for the error.
     * @return An unmodifiable copy.
     * @throws IllegalArgumentException If the list or one of its elements is {@code null}.
     */
    static <T> List<T> copy(List<T> list, String what)
    {
        checkNotNull(list, what);
        final int count = list.size();
        for (int i = 0; i < count; i++)
        {
            if (list.get(i) == null)
            {
                throw new IllegalArgumentException(what + " element " + i + ERROR_NULL);
            }
        }
        return List.copyOf(list);
    }

    /**
     * Checks a coordinate: a finite number.
     *
     * @param value The coordinate.
     * @param what What the coordinate is, for the error.
     * @return The coordinate.
     * @throws IllegalArgumentException If the coordinate is {@code NaN} or infinite.
     */
    static double checkFinite(double value, String what)
    {
        if (!Double.isFinite(value))
        {
            throw new IllegalArgumentException(what + " must be finite: " + value);
        }
        return value;
    }

    /**
     * Private constructor.
     */
    private LevelChecks()
    {
        throw new UnsupportedOperationException();
    }
}
