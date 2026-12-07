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

import java.util.Arrays;

/**
 * Growth of the parallel arrays of {@link CommandBuffer}: each array of a new capacity keeps the values of the current
 * one, or is created when there is none. Stateless.
 */
final class ArrayGrowth
{
    /**
     * Returns an array of a capacity with the values of another.
     *
     * @param array The current array, {@code null} if none.
     * @param capacity The capacity.
     * @return The new array.
     */
    static int[] grow(int[] array, int capacity)
    {
        if (array == null)
        {
            return new int[capacity];
        }
        return Arrays.copyOf(array, capacity);
    }

    /**
     * Returns an array of a capacity with the values of another.
     *
     * @param array The current array, {@code null} if none.
     * @param capacity The capacity.
     * @return The new array.
     */
    static float[] grow(float[] array, int capacity)
    {
        if (array == null)
        {
            return new float[capacity];
        }
        return Arrays.copyOf(array, capacity);
    }

    /**
     * Returns an array of a capacity with the values of another.
     *
     * @param array The current array, {@code null} if none.
     * @param capacity The capacity.
     * @return The new array.
     */
    static byte[] grow(byte[] array, int capacity)
    {
        if (array == null)
        {
            return new byte[capacity];
        }
        return Arrays.copyOf(array, capacity);
    }

    /**
     * Returns an array of a capacity with the values of another.
     *
     * @param array The current array, {@code null} if none.
     * @param capacity The capacity.
     * @return The new array.
     */
    static long[] grow(long[] array, int capacity)
    {
        if (array == null)
        {
            return new long[capacity];
        }
        return Arrays.copyOf(array, capacity);
    }

    /**
     * Private constructor.
     */
    private ArrayGrowth()
    {
        throw new UnsupportedOperationException();
    }
}
