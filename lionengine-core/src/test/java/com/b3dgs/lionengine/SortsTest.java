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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link Sorts}: the order of {@link Arrays#sort(long[])} on the values sorted only, the refusals and no
 * allocation (REQ-PERF-001, ADR-0463).
 */
final class SortsTest
{
    /** Values of the allocation test. */
    private static final int VALUES = 1000;

    /**
     * Creates the test.
     */
    SortsTest()
    {
        super();
    }

    /**
     * Arrays of every small length and random content, equal values included, are sorted like
     * {@link Arrays#sort(long[], int, int)}, the values past the count left as they are.
     */
    @Test
    void testSort()
    {
        long seed = 0x9E3779B97F4A7C15L;
        for (int length = 0; length < 70; length++)
        {
            final long[] values = new long[length + 3];
            for (int i = 0; i < values.length; i++)
            {
                seed = seed * 6364136223846793005L + 1442695040888963407L;
                values[i] = (seed >>> 33) % 17 - 8;
            }
            final long[] expected = values.clone();
            Arrays.sort(expected, 0, length);

            Sorts.sort(values, length);

            assertArrayEquals(expected, values, () -> "Length " + values.length);
        }
    }

    /**
     * The extreme values keep their order.
     */
    @Test
    void testExtremes()
    {
        final long[] values =
        {
            Long.MAX_VALUE, 0L, Long.MIN_VALUE, -1L, Long.MAX_VALUE
        };

        Sorts.sort(values, values.length);

        assertArrayEquals(new long[]
        {
            Long.MIN_VALUE, -1L, 0L, Long.MAX_VALUE, Long.MAX_VALUE
        }, values);
    }

    /**
     * A missing array and a count out of it are refused, the array unchanged.
     */
    @Test
    void testRefusals()
    {
        final long[] values =
        {
            2L, 1L
        };

        assertThrows(IllegalArgumentException.class, () -> Sorts.sort(null, 0));
        assertThrows(IllegalArgumentException.class, () -> Sorts.sort(values, -1));
        assertThrows(IllegalArgumentException.class, () -> Sorts.sort(values, 3));
        assertArrayEquals(new long[]
        {
            2L, 1L
        }, values);
    }

    /**
     * A sort allocates nothing.
     */
    @Test
    void testAllocatesNothing()
    {
        final long[] values = new long[VALUES];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < values.length; i++)
            {
                values[i] = i * 7919L % VALUES;
            }
            Sorts.sort(values, values.length);
        }, VALUES);

        assertTrue(allocated < VALUES, () -> "Allocated bytes: " + allocated);
    }
}
