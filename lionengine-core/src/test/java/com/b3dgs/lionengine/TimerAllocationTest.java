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
 * Allocation measure of {@link Timer}: the start, the update, the reads and the stop allocate nothing (REQ-TWEEN-003,
 * REQ-PERF-001, ADR-0030, ADR-0194).
 */
final class TimerAllocationTest
{
    /** Measured steps of a round. */
    private static final int STEPS = 10_000;
    /** Steps of a timer before the restart. */
    private static final int RUN = 50;
    /** Allocation tolerance, in bytes, over a measured round. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Creates the test.
     */
    TimerAllocationTest()
    {
        super();
    }

    /**
     * Rounds of starts, updates, reads and stops allocate nothing in steady state, measured by
     * {@link AllocationMeasure}.
     */
    @Test
    void testUpdateAndRestartAllocateNothing()
    {
        final Timer timer = new Timer();
        final double[] total = new double[1];
        final int[] fired = new int[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            double sum = 0.0;
            int fires = 0;
            for (int i = 0; i < STEPS; i++)
            {
                if (i % (2 * RUN) == 0)
                {
                    timer.startRepeating(0.1);
                }
                else if (i % RUN == 0)
                {
                    timer.start(0.1);
                }
                fires += timer.update(1.0 / 60.0);
                if (timer.isRunning())
                {
                    sum += timer.getRemaining();
                }
                if (i % RUN == RUN - 1)
                {
                    timer.stop();
                }
            }
            total[0] = sum;
            fired[0] = fires;
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(total[0] > 0.0);
        assertTrue(fired[0] > 0);
    }
}
