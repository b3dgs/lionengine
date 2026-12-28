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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Test {@link StateHash} (REQ-DET-004, ADR-0560).
 */
final class StateHashTest
{
    /**
     * Hashes integers.
     *
     * @param values The values, in order.
     * @return The hash.
     */
    private static long hash(long... values)
    {
        final StateHash hash = new StateHash();
        for (final long value : values)
        {
            hash.add(value);
        }
        return hash.get();
    }

    /**
     * The hash depends on the values, their number and their order.
     */
    @Test
    void testDifferences()
    {
        assertEquals(0L, hash());
        assertEquals(hash(1L, 2L), hash(1L, 2L));
        assertNotEquals(hash(1L, 2L), hash(2L, 1L));
        assertNotEquals(hash(0L), hash());
        assertNotEquals(hash(0L), hash(0L, 0L));
    }

    /**
     * The number of a sequence never changes: replays and other machines hold it.
     */
    @Test
    void testReference()
    {
        final StateHash hash = new StateHash();
        hash.add(0L);

        // The first output of SplitMix64 for the seed 0.
        assertEquals(0xE220A8397B1DCDAFL, hash.get());
    }

    /**
     * Numbers and flags are added by their bits.
     */
    @Test
    void testTypes()
    {
        final StateHash positive = new StateHash();
        positive.add(0.0);
        final StateHash negative = new StateHash();
        negative.add(-0.0);
        assertNotEquals(positive.get(), negative.get());

        final StateHash flag = new StateHash();
        flag.add(true);
        assertEquals(hash(1L), flag.get());
        flag.clear();
        assertEquals(0L, flag.get());
        flag.add(false);
        assertEquals(hash(0L), flag.get());
    }

    /**
     * Nothing is allocated.
     */
    @Test
    void testAllocation()
    {
        final StateHash hash = new StateHash();

        assertTrue(AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 10_000; i++)
            {
                hash.add(i * 0.5);
                hash.add((long) i);
            }
        }, 1024L) < 1024L);
    }
}
