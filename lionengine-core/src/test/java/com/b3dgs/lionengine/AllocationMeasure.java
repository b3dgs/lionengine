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

import java.lang.management.CompilationMXBean;
import java.lang.management.ManagementFactory;
import java.util.function.LongSupplier;

import com.sun.management.ThreadMXBean;

/**
 * Steady-state allocation measure of the engine tests, with the per-thread allocation counter of the JVM (ADR-0030,
 * testing.md).
 *
 * <p>
 * Published in the {@code core} test JAR, which every module may use in test scope (ADR-0045). A round is warmed up
 * until {@value #QUIET_ROUNDS} rounds in a row allocate nothing (at most {@value #WARM_UP_ROUNDS} rounds), then the
 * smallest of up to {@value #MEASURES} measured rounds is kept, stopping at the first under the tolerance. The JVM
 * allocates a little now and then while it compiles the measured code or initializes a class, at moments that depend on
 * the compilation and the test order, so a single warm-up round is not enough (9,768 bytes seen once over the 10,000
 * mouse moves of {@code AwtInputPointerTest}), nor is a single round without allocation: an interpreted round
 * allocates nothing, and the compilations that follow it allocated from 64 to 1,480 bytes in single rounds, or in a
 * few rounds in a row, over the first rounds of the inventory panel drawing (testing.md). Code that allocates in each
 * step allocates in every round and still fails.
 * </p>
 *
 * <p>
 * The compilation runs in the background and takes the time it gets, not a number of rounds: on a runner whose
 * processors are busy, the drawing code of {@code AwtFrame} was still being compiled 3,400 frames in (720 frames on an
 * idle machine), and its 78,080 bytes a round came from the interpreter's allocations, not from the code. A result at
 * or over the tolerance is therefore not final while the JIT compiler works: the rounds go on until its accumulated
 * compilation time (the {@link CompilationMXBean}) has not moved for {@value #IDLE_MILLIS} ms, then the measure starts
 * again, at most {@value #SETTLE_SECONDS} s over the whole call. Code that allocates by design pays the idle wait once.
 * </p>
 *
 * <p>
 * A round must be repeatable: it runs at least {@value #QUIET_ROUNDS} times plus once, and up to
 * {@value #WARM_UP_ROUNDS} plus {@value #MEASURES} times. A test that checks the results of the measured work records
 * them in the round and asserts them after the measure.
 * </p>
 *
 * @since 11.0.0
 */
public final class AllocationMeasure
{
    /** Largest number of warm-up rounds before the measure. */
    static final int WARM_UP_ROUNDS = 20;
    /** Rounds in a row without allocation that end the warm-up. */
    static final int QUIET_ROUNDS = 3;
    /** Largest number of measured rounds, the smallest kept. */
    static final int MEASURES = 3;
    /** Milliseconds without compilation that tell the JIT compiler is idle. */
    static final long IDLE_MILLIS = 200L;
    /** Seconds after which a result over the tolerance is final, whatever the JIT compiler does. */
    static final long SETTLE_SECONDS = 30L;
    /** Nanoseconds in a millisecond. */
    private static final long NANOS_PER_MILLI = 1_000_000L;

    /**
     * Clocks of the JIT compiler wait: the milliseconds the JVM spent compiling and the time.
     */
    interface Jit
    {
        /**
         * Returns the milliseconds the JVM spent compiling since it started.
         *
         * @return The accumulated compilation time, in milliseconds.
         */
        long getCompilationMillis();

        /**
         * Returns the time.
         *
         * @return The time of a monotonic clock, in nanoseconds.
         */
        long getNanos();
    }

    /**
     * Measures the bytes allocated by a round in steady state, after the warm-up rounds.
     *
     * @param round The round, run on the calling thread at each warm-up and measure.
     * @param tolerance The tolerance in bytes: no further round is measured once one allocates less.
     * @return The smallest number of bytes allocated by a measured round.
     */
    public static long steadyState(Runnable round, long tolerance)
    {
        final ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        return steadyState(() -> measure(bean, round), tolerance, jit());
    }

    /**
     * Returns the clocks of the JVM.
     *
     * @return The clocks, a compilation time that never moves where the JVM does not report it.
     */
    private static Jit jit()
    {
        final CompilationMXBean bean = ManagementFactory.getCompilationMXBean();
        final boolean monitored = bean != null && bean.isCompilationTimeMonitoringSupported();
        return new Jit()
        {
            @Override
            public long getCompilationMillis()
            {
                return monitored ? bean.getTotalCompilationTime() : 0L;
            }

            @Override
            public long getNanos()
            {
                return System.nanoTime();
            }
        };
    }

    /**
     * Warms up then measures, each round run and measured by the measure given.
     *
     * @param measure Runs one round and returns the bytes it allocated.
     * @param tolerance The tolerance in bytes: no further round is measured once one allocates less.
     * @param jit The clocks of the JIT compiler wait.
     * @return The smallest number of bytes allocated by a measured round.
     */
    static long steadyState(LongSupplier measure, long tolerance, Jit jit)
    {
        final long deadline = jit.getNanos() + SETTLE_SECONDS * 1_000L * NANOS_PER_MILLI;
        warmUp(measure);
        long allocated = best(measure, Long.MAX_VALUE, tolerance);
        while (allocated >= tolerance && settle(measure, jit, deadline))
        {
            allocated = best(measure, allocated, tolerance);
        }
        return allocated;
    }

    /**
     * Runs warm-up rounds until the quiet rounds in a row, or the largest number of rounds.
     *
     * @param measure Runs one round and returns the bytes it allocated.
     */
    private static void warmUp(LongSupplier measure)
    {
        int rounds = 0;
        int quiet = 0;
        do
        {
            if (measure.getAsLong() == 0L)
            {
                quiet++;
            }
            else
            {
                quiet = 0;
            }
            rounds++;
        }
        while (quiet < QUIET_ROUNDS && rounds < WARM_UP_ROUNDS);
    }

    /**
     * Measures up to the largest number of rounds, stopping at the first under the tolerance.
     *
     * @param measure Runs one round and returns the bytes it allocated.
     * @param previous The smallest result so far.
     * @param tolerance The tolerance in bytes.
     * @return The smallest of the previous result and the measured rounds.
     */
    private static long best(LongSupplier measure, long previous, long tolerance)
    {
        long allocated = Math.min(previous, measure.getAsLong());
        for (int i = 1; i < MEASURES && allocated >= tolerance; i++)
        {
            allocated = Math.min(allocated, measure.getAsLong());
        }
        return allocated;
    }

    /**
     * Runs rounds until the JIT compiler has been idle for {@value #IDLE_MILLIS} ms, or the deadline.
     *
     * @param measure Runs one round and returns the bytes it allocated.
     * @param jit The clocks of the JIT compiler wait.
     * @param deadline The time after which no round is run, in nanoseconds of the clock.
     * @return {@code true} if the compiler compiled meanwhile, so that the code measured may have changed.
     */
    private static boolean settle(LongSupplier measure, Jit jit, long deadline)
    {
        final long start = jit.getCompilationMillis();
        long seen = start;
        long since = jit.getNanos();
        while (jit.getNanos() - since < IDLE_MILLIS * NANOS_PER_MILLI && jit.getNanos() - deadline < 0L)
        {
            measure.getAsLong();
            final long now = jit.getCompilationMillis();
            if (now != seen)
            {
                seen = now;
                since = jit.getNanos();
            }
        }
        return seen != start && jit.getNanos() - deadline < 0L;
    }

    /**
     * Runs a round and measures the bytes allocated by the calling thread meanwhile.
     *
     * @param bean The thread bean.
     * @param round The round.
     * @return The allocated bytes.
     */
    private static long measure(ThreadMXBean bean, Runnable round)
    {
        final long before = bean.getCurrentThreadAllocatedBytes();
        round.run();
        return bean.getCurrentThreadAllocatedBytes() - before;
    }

    /**
     * Private constructor.
     */
    private AllocationMeasure()
    {
        throw new AssertionError();
    }
}
