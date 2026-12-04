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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.LongSupplier;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link AllocationMeasure}: the warm-up ends after rounds in a row without allocation, the smallest measured
 * round is kept, the tolerance stops the measure, and the counter of the JVM is read (ADR-0030, testing.md).
 */
final class AllocationMeasureTest
{
    /** Tolerance of the strict tests, in bytes: only a round without allocation passes. */
    private static final long STRICT = 1L;

    /**
     * Replays scripted allocations, one value per round, then rounds without allocation.
     */
    private static final class Script implements LongSupplier
    {
        /** The bytes of the first rounds. */
        private final long[] values;
        /** The rounds run. */
        private int rounds;

        /**
         * Creates a script.
         *
         * @param values The bytes of the first rounds.
         */
        Script(long... values)
        {
            this.values = values;
        }

        @Override
        public long getAsLong()
        {
            final long value = rounds < values.length ? values[rounds] : 0L;
            rounds++;
            return value;
        }

        /**
         * Returns the rounds run.
         *
         * @return The rounds run.
         */
        int getRounds()
        {
            return rounds;
        }
    }

    /** Where a round stores what it allocates, so that the allocation is kept. */
    private Object sink;

    /**
     * Regression: a round without allocation followed by compilations in three rounds in a row, the sequence that
     * failed the drawing of an inventory panel (an interpreted round, then 344, 72 and 464 bytes). The warm-up used to
     * end at the first round without allocation and measure 72 bytes; it now goes on until three rounds in a row
     * allocate nothing, then measures one round.
     */
    @Test
    void testCompilationAfterQuietRound()
    {
        final Script script = new Script(500L, 0L, 344L, 72L, 464L);

        assertEquals(0L, AllocationMeasure.steadyState(script, STRICT));
        assertEquals(5 + AllocationMeasure.QUIET_ROUNDS + 1, script.getRounds());
    }

    /**
     * A round that never allocates is warmed up for the quiet rounds, then measured once.
     */
    @Test
    void testQuietFromStart()
    {
        final Script script = new Script();

        assertEquals(0L, AllocationMeasure.steadyState(script, STRICT));
        assertEquals(AllocationMeasure.QUIET_ROUNDS + 1, script.getRounds());
    }

    /**
     * A round that allocates each time is warmed up for the largest number of rounds, then the smallest of the measured
     * rounds is kept.
     */
    @Test
    void testAllocatingRound()
    {
        final long[] values = new long[AllocationMeasure.WARM_UP_ROUNDS + AllocationMeasure.MEASURES];
        for (int i = 0; i < AllocationMeasure.WARM_UP_ROUNDS; i++)
        {
            values[i] = 1_000L;
        }
        values[AllocationMeasure.WARM_UP_ROUNDS] = 300L;
        values[AllocationMeasure.WARM_UP_ROUNDS + 1] = 200L;
        values[AllocationMeasure.WARM_UP_ROUNDS + 2] = 250L;
        final Script script = new Script(values);

        assertEquals(200L, AllocationMeasure.steadyState(script, STRICT));
        assertEquals(values.length, script.getRounds());
    }

    /**
     * A measured round under the tolerance ends the measure.
     */
    @Test
    void testTolerance()
    {
        final Script script = new Script(0L, 0L, 0L, 500L, 100L);

        assertEquals(500L, AllocationMeasure.steadyState(script, 1_024L));
        assertEquals(AllocationMeasure.QUIET_ROUNDS + 1, script.getRounds());
    }

    /**
     * A round allocating an array each time is measured with the counter of the JVM.
     */
    @Test
    void testCounter()
    {
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            sink = new byte[64];
        }, STRICT);

        assertTrue(allocated >= 64L, () -> "Allocated bytes: " + allocated);
        assertEquals(64, ((byte[]) sink).length);
    }
}
