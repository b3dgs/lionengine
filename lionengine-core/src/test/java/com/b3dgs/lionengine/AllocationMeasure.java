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
        return steadyState(() -> measure(bean, round), tolerance);
    }

    /**
     * Warms up then measures, each round run and measured by the measure given.
     *
     * @param measure Runs one round and returns the bytes it allocated.
     * @param tolerance The tolerance in bytes: no further round is measured once one allocates less.
     * @return The smallest number of bytes allocated by a measured round.
     */
    static long steadyState(LongSupplier measure, long tolerance)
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
        long allocated = measure.getAsLong();
        for (int i = 1; i < MEASURES && allocated >= tolerance; i++)
        {
            allocated = Math.min(allocated, measure.getAsLong());
        }
        return allocated;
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
