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

import com.sun.management.ThreadMXBean;

/**
 * Steady-state allocation measure of the engine tests, with the per-thread allocation counter of the JVM (ADR-0030,
 * testing.md).
 *
 * <p>
 * Published in the {@code core} test JAR, which every module may use in test scope (ADR-0045). A round is warmed up
 * until it allocates nothing (at most {@value #WARM_UP_ROUNDS} rounds), then the smallest of up to {@value #MEASURES}
 * measured rounds is kept, stopping at the first under the tolerance, as {@code NetworkAllocationTest} and
 * {@code CameraAllocationTest} do: the JVM allocates a little once while it compiles the measured code or initializes a
 * class, at a moment that depends on the compilation and the test order, so a single warm-up round is not enough
 * (9,768 bytes seen once over the 10,000 mouse moves of {@code AwtInputPointerTest}). Code that allocates in each step
 * allocates in every round and still fails.
 * </p>
 *
 * <p>
 * A round must be repeatable: it runs at least twice, and up to {@value #WARM_UP_ROUNDS} plus {@value #MEASURES} times.
 * A test that checks the results of the measured work records them in the round and asserts them after the measure.
 * </p>
 *
 * @since 11.0.0
 */
public final class AllocationMeasure
{
    /** Largest number of warm-up rounds before the measure. */
    private static final int WARM_UP_ROUNDS = 20;
    /** Largest number of measured rounds, the smallest kept. */
    private static final int MEASURES = 3;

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
        int rounds = 0;
        long warmUp;
        do
        {
            warmUp = measure(bean, round);
            rounds++;
        }
        while (warmUp > 0L && rounds < WARM_UP_ROUNDS);
        long allocated = measure(bean, round);
        for (int i = 1; i < MEASURES && allocated >= tolerance; i++)
        {
            allocated = Math.min(allocated, measure(bean, round));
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
