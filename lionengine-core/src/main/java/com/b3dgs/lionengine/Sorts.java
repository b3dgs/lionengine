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
 * Sorts primitive values in place without allocating (REQ-PERF-001, ADR-0030, ADR-0463), for the paths run at each step
 * that give the identifiers of objects an order that does not depend on their storage. Outside them, use
 * {@link java.util.Arrays#sort(long[])}, which is faster on a large array and may allocate.
 *
 * <p>
 * Stateless; safe to use from several threads on distinct arrays.
 * </p>
 *
 * @since 11.0.0
 */
public final class Sorts
{
    /**
     * Sorts the first values of an array in ascending order, in place, without allocating (heapsort: the cost grows as
     * {@code count * log(count)} whatever the order of the values).
     *
     * @param values The array; its values from {@code count} on are left as they are.
     * @param count The number of values sorted, in {@code [0, values.length]}.
     * @throws IllegalArgumentException If the array is {@code null} or the count is out of its range; the array is left
     *             unchanged.
     */
    public static void sort(long[] values, int count)
    {
        if (values == null || count < 0 || count > values.length)
        {
            throw new IllegalArgumentException("Values null or shorter than the count sorted: " + count);
        }
        for (int i = count / 2 - 1; i >= 0; i--)
        {
            siftDown(values, i, count);
        }
        for (int end = count - 1; end > 0; end--)
        {
            final long top = values[0];
            values[0] = values[end];
            values[end] = top;
            siftDown(values, 0, end);
        }
    }

    /**
     * Moves an element down a max-heap until its children are not greater.
     *
     * @param values The heap.
     * @param start The position of the element.
     * @param length The heap length.
     */
    private static void siftDown(long[] values, int start, int length)
    {
        final long value = values[start];
        int parent = start;
        int child = 2 * parent + 1;
        while (child < length)
        {
            if (child + 1 < length && values[child + 1] > values[child])
            {
                child++;
            }
            if (values[child] <= value)
            {
                break;
            }
            values[parent] = values[child];
            parent = child;
            child = 2 * parent + 1;
        }
        values[parent] = value;
    }

    /**
     * No instance.
     */
    private Sorts()
    {
        throw new UnsupportedOperationException();
    }
}
