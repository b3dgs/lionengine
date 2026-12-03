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
package com.b3dgs.lionengine.multiplayer;

import java.util.Arrays;

/**
 * Growth of the arrays of the replication classes: a larger array holding the content of the one it replaces, at least
 * twice as long, so that a growing state costs a bounded number of copies (a warm-up cost, ADR-0039).
 */
final class Growth
{
    /**
     * Grows an array.
     *
     * @param array The array to grow.
     * @param needed The number of elements needed.
     * @return The array copied to the larger length, the larger of {@code needed} and twice the current length.
     */
    static int[] grow(int[] array, int needed)
    {
        return Arrays.copyOf(array, Math.max(needed, array.length * 2));
    }

    /**
     * Grows an array.
     *
     * @param array The array to grow.
     * @param needed The number of elements needed.
     * @return The array copied to the larger length, the larger of {@code needed} and twice the current length.
     */
    static long[] grow(long[] array, int needed)
    {
        return Arrays.copyOf(array, Math.max(needed, array.length * 2));
    }

    /**
     * Grows an array.
     *
     * @param array The array to grow.
     * @param needed The number of elements needed.
     * @return The array copied to the larger length, the larger of {@code needed} and twice the current length.
     */
    static byte[] grow(byte[] array, int needed)
    {
        return Arrays.copyOf(array, Math.max(needed, array.length * 2));
    }

    /**
     * Private constructor.
     */
    private Growth()
    {
        throw new AssertionError();
    }
}
