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
package com.b3dgs.lionengine.graphics;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.LargeAngles;

/**
 * Allocation measure of the sines of {@code graphics} in a process that computed the sines of large angles before
 * (REQ-RASTER-003, REQ-PERF-001, ADR-0292): {@link ParticleAngles}, which the particles read, and
 * {@link LineScroll#wave(int, int, double, double, double, int)}. Run alone, the class fails with sines that call
 * {@link StrictMath}.
 */
final class SineAllocationTest
{
    /** Measured calls of a round of angles. */
    private static final int CALLS = 10_000;
    /** Lines of the wave. */
    private static final int LINES = 90;
    /** Waves of a round. */
    private static final int WAVES = 100;
    /** Allocation tolerance, in bytes, over a measured round. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Creates the test.
     */
    SineAllocationTest()
    {
        super();
    }

    /**
     * The sines and the cosines of angles in degrees allocate nothing in steady state after
     * {@link LargeAngles#compute()}.
     */
    @Test
    void testAnglesAfterLargeAngles()
    {
        final double large = LargeAngles.compute();
        final double[] total = new double[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            double sum = 0.0;
            for (int i = 0; i < CALLS; i++)
            {
                final double degrees = i * 0.72 - 3600.0;
                sum += ParticleAngles.sin(degrees) + ParticleAngles.cos(degrees);
            }
            total[0] = sum;
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(Double.isFinite(large + total[0]));
    }

    /**
     * A wave written on the lines of a frame allocates nothing in steady state after {@link LargeAngles#compute()}.
     */
    @Test
    void testWaveAfterLargeAngles()
    {
        final double large = LargeAngles.compute();
        final LineScroll scroll = new LineScroll(LINES);
        final int[] total = new int[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            int sum = 0;
            for (int i = 0; i < WAVES; i++)
            {
                scroll.clear();
                scroll.wave(0, LINES, 6.0, 24.0, i, 1);
                sum += scroll.getOffset(i % LINES);
            }
            total[0] = sum;
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(Double.isFinite(large + total[0]));
    }
}
