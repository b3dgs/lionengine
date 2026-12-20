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
package com.b3dgs.lionengine.render;

/**
 * Checks of the arguments of a {@link CommandBuffer}.
 */
final class CommandChecks
{
    /**
     * Checks that a size is positive.
     *
     * @param value The size.
     * @param name The name of the size, for the message.
     * @throws IllegalArgumentException If the size is not positive.
     */
    static void positive(int value, String name)
    {
        if (value <= 0)
        {
            throw new IllegalArgumentException(name + " not positive: " + value);
        }
    }

    /**
     * Returns the last entry of a buffer.
     *
     * @param size The number of entries.
     * @return The index of the last entry.
     * @throws IllegalStateException If no entry was added since the last clear.
     */
    static int last(int size)
    {
        if (size == 0)
        {
            throw new IllegalStateException("No entry added since the last clear");
        }
        return size - 1;
    }

    /**
     * Checks an entry index or a rank.
     *
     * @param index The index.
     * @param size The number of entries.
     * @throws IndexOutOfBoundsException If {@code index} is outside {@code [0, size)}.
     */
    static void entry(int index, int size)
    {
        if (index < 0 || index >= size)
        {
            throw new IndexOutOfBoundsException("Entry " + index + " outside [0, " + size + ')');
        }
    }

    /**
     * Checks that an argument is given.
     *
     * @param value The argument.
     * @param name The name of the argument, for the message.
     * @throws IllegalArgumentException If the argument is {@code null}.
     */
    static void given(Object value, String name)
    {
        if (value == null)
        {
            throw new IllegalArgumentException(name + " must not be null");
        }
    }

    /**
     * Private constructor.
     */
    private CommandChecks()
    {
        throw new UnsupportedOperationException("No instance");
    }
}
