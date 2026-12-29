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
 * Allocation measure of {@link TweenSequence}: the update, the reads, the restart and a new start value allocate
 * nothing (REQ-TWEEN-004, REQ-PERF-001, ADR-0586).
 */
final class TweenSequenceAllocationTest
{
    /** Measured steps of a round. */
    private static final int STEPS = 10_000;
    /** Steps between two restarts. */
    private static final int RUN = 200;
    /** Allocation tolerance, in bytes, over a measured round. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Creates the test.
     */
    TweenSequenceAllocationTest()
    {
        super();
    }

    /**
     * Rounds of updates over steps, tracks and rounds allocate nothing in steady state, measured by
     * {@link AllocationMeasure}.
     */
    @Test
    void testUpdateAllocatesNothing()
    {
        final TweenSequenceBuilder builder = new TweenSequenceBuilder(0.0);
        final int second = builder.track(1.0);
        final TweenSequence sequence = builder.to(4.0, 0.3, Easing.SINE_IN_OUT)
                                              .with(second, 0.0, 0.2, Easing.BOUNCE_OUT)
                                              .hold(0.1)
                                              .to(0.0, 0.3, Easing.BACK_OUT)
                                              .rounds(3)
                                              .build();
        final double[] total = new double[1];
        final int[] ended = new int[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < STEPS; i++)
            {
                if (i % RUN == 0)
                {
                    sequence.setStart(0, i / (double) STEPS);
                    sequence.restart();
                }
                ended[0] += sequence.update(1.0 / 60.0);
                total[0] += sequence.getValue() + sequence.getValue(second);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(total[0] > 0.0);
        assertTrue(ended[0] > 0);
    }
}
