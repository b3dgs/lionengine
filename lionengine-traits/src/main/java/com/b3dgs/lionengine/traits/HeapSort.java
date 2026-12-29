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
package com.b3dgs.lionengine.traits;

/**
 * The heapsort of the identifiers of the movers of {@link SolidPass} and of the entries of {@link SolidObjects} with
 * their positions, in place and without allocating.
 */
final class HeapSort
{
    /**
     * Sorts the first values of an array in ascending order, in place (insertion sort, the lists being short).
     *
     * @param values The values.
     * @param length The number of values sorted.
     */
    static void sort(int[] values, int length)
    {
        for (int i = 1; i < length; i++)
        {
            final int value = values[i];
            int j = i - 1;
            while (j >= 0 && values[j] > value)
            {
                values[j + 1] = values[j];
                j--;
            }
            values[j + 1] = value;
        }
    }

    /**
     * Sorts the first values of an array in ascending order with their positions, in place, without allocating
     * (heapsort). Equal values are in ascending position.
     *
     * @param values The values.
     * @param positions The positions, moved with their values.
     * @param length The number of values sorted.
     */
    static void sort(long[] values, int[] positions, int length)
    {
        for (int start = length / 2 - 1; start >= 0; start--)
        {
            siftDown(values, positions, start, length);
        }
        for (int end = length - 1; end > 0; end--)
        {
            swap(values, positions, 0, end);
            siftDown(values, positions, 0, end);
        }
    }

    /**
     * Moves a value down the heap.
     *
     * @param values The values.
     * @param positions The positions.
     * @param start The value moved.
     * @param length The heap length.
     */
    private static void siftDown(long[] values, int[] positions, int start, int length)
    {
        int root = start;
        int child = 2 * root + 1;
        while (child < length)
        {
            if (child + 1 < length && isBefore(values, positions, child, child + 1))
            {
                child++;
            }
            if (!isBefore(values, positions, root, child))
            {
                return;
            }
            swap(values, positions, root, child);
            root = child;
            child = 2 * root + 1;
        }
    }

    /**
     * Tells whether a value goes before another one, by the values then by the positions.
     *
     * @param values The values.
     * @param positions The positions.
     * @param a The first index.
     * @param b The second index.
     * @return {@code true} if the first goes before the second.
     */
    private static boolean isBefore(long[] values, int[] positions, int a, int b)
    {
        return values[a] < values[b] || values[a] == values[b] && positions[a] < positions[b];
    }

    /**
     * Swaps two values and their positions.
     *
     * @param values The values.
     * @param positions The positions.
     * @param a The first index.
     * @param b The second index.
     */
    private static void swap(long[] values, int[] positions, int a, int b)
    {
        final long value = values[a];
        values[a] = values[b];
        values[b] = value;
        final int position = positions[a];
        positions[a] = positions[b];
        positions[b] = position;
    }

    /**
     * Not instantiable.
     */
    private HeapSort()
    {
        throw new UnsupportedOperationException();
    }
}
