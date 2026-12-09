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
 * Allocation measure of {@link EighthTurn} in a process that computed the sines of large angles before
 * (REQ-PERF-001, ADR-0292): run alone, the class fails with a sine or a cosine that calls {@link StrictMath}. It is
 * a class of its own for that: among the other tests of {@link EighthTurn}, the methods measured would be compiled
 * before the large angles are computed, and a call of {@link StrictMath} would then allocate nothing.
 */
final class EighthTurnAllocationTest
{
    /** Largest angle accepted. */
    private static final double LIMIT = 0x1.921fbffffffffp-1;
    /** Calls of a measured round. */
    private static final int CALLS = 10_000;
    /** Allocation tolerance, in bytes, over a measured round. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Creates the test.
     */
    EighthTurnAllocationTest()
    {
        super();
    }

    /**
     * Sines and cosines allocate nothing in steady state after {@link LargeAngles#compute()}.
     */
    @Test
    void testAfterLargeAngles()
    {
        final double large = LargeAngles.compute();
        final double[] sum = new double[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            double total = 0.0;
            for (int i = 0; i < CALLS; i++)
            {
                final double radians = LIMIT * i / CALLS;
                total += EighthTurn.sin(radians) + EighthTurn.cos(radians);
            }
            sum[0] = total;
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(Double.isFinite(large + sum[0]));
    }
}
