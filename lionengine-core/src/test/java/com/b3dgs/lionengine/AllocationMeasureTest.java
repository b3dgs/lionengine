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
 * round is kept, the tolerance stops the measure, a result over the tolerance waits for the JIT compiler to be idle, and
 * the counter of the JVM is read (ADR-0030, ADR-0181, testing.md).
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

    /**
     * A round whose allocation ends with the compilation: it allocates 1,000 bytes until the compiler was read as
     * having compiled {@code busyReads} times, then nothing. Its clock advances by one millisecond per reading.
     */
    private static final class Compiling implements LongSupplier, AllocationMeasure.Jit
    {
        /** Readings of the compilation time that see it move. */
        private final int busyReads;
        /** Readings of the compilation time so far. */
        private int reads;
        /** Time, in nanoseconds. */
        private long nanos;

        /**
         * Creates the fake.
         *
         * @param busyReads The readings of the compilation time that see it move, a large number for a compiler that
         *            never rests.
         */
        Compiling(int busyReads)
        {
            this.busyReads = busyReads;
        }

        @Override
        public long getAsLong()
        {
            return reads < busyReads ? ALLOCATED : 0L;
        }

        @Override
        public long getCompilationMillis()
        {
            reads++;
            return Math.min(reads, busyReads);
        }

        @Override
        public long getNanos()
        {
            nanos += 1_000_000L;
            return nanos;
        }

        /**
         * Returns the time.
         *
         * @return The time, in nanoseconds.
         */
        long getTime()
        {
            return nanos;
        }
    }

    /** Bytes a round allocates while the compiler works. */
    private static final long ALLOCATED = 1_000L;

    /** Where a round stores what it allocates, so that the allocation is kept. */
    private Object sink;

    /**
     * Measures with a compiler that never compiled.
     *
     * @param round The round.
     * @param tolerance The tolerance.
     * @return The bytes.
     */
    private static long steady(LongSupplier round, long tolerance)
    {
        return AllocationMeasure.steadyState(round, tolerance, new Compiling(0));
    }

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

        assertEquals(0L, steady(script, STRICT));
        assertEquals(5 + AllocationMeasure.QUIET_ROUNDS + 1, script.getRounds());
    }

    /**
     * A round that never allocates is warmed up for the quiet rounds, then measured once.
     */
    @Test
    void testQuietFromStart()
    {
        final Script script = new Script();

        assertEquals(0L, steady(script, STRICT));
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

        assertEquals(200L, steady(script, STRICT));
        assertTrue(script.getRounds() >= values.length);
    }

    /**
     * A measured round under the tolerance ends the measure.
     */
    @Test
    void testTolerance()
    {
        final Script script = new Script(0L, 0L, 0L, 500L, 100L);

        assertEquals(500L, steady(script, 1_024L));
        assertEquals(AllocationMeasure.QUIET_ROUNDS + 1, script.getRounds());
    }

    /**
     * Regression: the drawing code of the AWT frame was still being compiled after the warm-up of a loaded runner
     * (78,080 bytes a round over the tolerance, seen on a runner of the CI): a result over the tolerance goes on while
     * the compiler compiles, then measures again.
     */
    @Test
    void testCompilationAfterWarmUp()
    {
        final Compiling compiling = new Compiling(50);

        assertEquals(0L, AllocationMeasure.steadyState(compiling, STRICT, compiling));
    }

    /**
     * A round that allocates while the compiler is idle is a real allocation: it is kept, after the idle wait only.
     */
    @Test
    void testAllocationWithIdleCompiler()
    {
        final Compiling compiling = new Compiling(0);
        final LongSupplier always = () -> ALLOCATED;

        assertEquals(ALLOCATED, AllocationMeasure.steadyState(always, STRICT, compiling));
        assertTrue(compiling.getTime() < AllocationMeasure.IDLE_MILLIS * 1_000_000L * 2L);
    }

    /**
     * A compiler that never rests does not hold the measure beyond the limit.
     */
    @Test
    void testCompilerNeverIdle()
    {
        final Compiling compiling = new Compiling(Integer.MAX_VALUE);
        final LongSupplier always = () -> ALLOCATED;

        assertEquals(ALLOCATED, AllocationMeasure.steadyState(always, STRICT, compiling));
        assertTrue(compiling.getTime() >= AllocationMeasure.SETTLE_SECONDS * 1_000_000_000L);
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
