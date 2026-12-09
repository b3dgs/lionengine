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

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Allocation measure of {@link Easing#SINE_IN_OUT} in a process that computed the sines of large angles before
 * (REQ-TWEEN-001, REQ-PERF-001, ADR-0292): run alone, the class fails with a curve that calls {@link StrictMath}.
 */
final class EasingSineAllocationTest
{
    /** Measured calls of a round. */
    private static final int CALLS = 10_000;
    /** Allocation tolerance, in bytes, over a measured round. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Creates the test.
     */
    EasingSineAllocationTest()
    {
        super();
    }

    /**
     * The sinusoidal curve allocates nothing in steady state after {@link LargeAngles#compute()}.
     */
    @Test
    void testSineAfterLargeAngles()
    {
        final double large = LargeAngles.compute();
        final double[] total = new double[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            double sum = 0.0;
            for (int i = 1; i < CALLS; i++)
            {
                sum += Easing.SINE_IN_OUT.apply((double) i / CALLS);
            }
            total[0] = sum;
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(Double.isFinite(large + total[0]));
    }
}
