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
 * Allocation measure of {@link Tween} and {@link Easing}: the update, the read and the restart allocate nothing
 * (REQ-TWEEN-001, REQ-TWEEN-002, REQ-PERF-001, ADR-0030, ADR-0194).
 */
final class TweenAllocationTest
{
    /** Measured steps of a round. */
    private static final int STEPS = 10_000;
    /** Steps of a tween before the restart. */
    private static final int RUN = 40;
    /** Allocation tolerance, in bytes, over a measured round. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Creates the test.
     */
    TweenAllocationTest()
    {
        super();
    }

    /**
     * Rounds of updates, reads and restarts over every curve allocate nothing in steady state, measured by
     * {@link AllocationMeasure}.
     */
    @Test
    void testUpdateAndRestartAllocateNothing()
    {
        final Easing[] curves = Easing.values();
        final Tween tween = new Tween(0.0, 1.0, 1.0, Easing.LINEAR);
        final double[] total = new double[1];
        final int[] finished = new int[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            double sum = 0.0;
            int ends = 0;
            for (int i = 0; i < STEPS; i++)
            {
                if (i % RUN == 0)
                {
                    tween.restart(0.0, 2.0, 0.5, curves[(i / RUN) % curves.length]);
                }
                tween.update(1.0 / 60.0);
                sum += tween.getValue();
                if (tween.isFinished())
                {
                    ends++;
                    sum += tween.getOverflow();
                }
            }
            total[0] = sum;
            finished[0] = ends;
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(total[0] > 0.0);
        assertTrue(finished[0] > 0);
    }
}
