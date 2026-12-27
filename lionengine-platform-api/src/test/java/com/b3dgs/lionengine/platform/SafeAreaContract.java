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
package com.b3dgs.lionengine.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Contract suite of {@link SafeArea} (ADR-0020, ADR-0045), bound by each implementation: no inset
 * until the platform measured one, the insets as last measured, and reads that allocate nothing. Published in the
 * {@code platform-api} test JAR.
 *
 * @since 11.0.0
 */
public abstract class SafeAreaContract
{
    /** Bytes a read may allocate in a measure, below one object per read. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Reads per measured round. */
    private static final int READS = 10_000;

    /**
     * Checks the four insets.
     *
     * @param area The area.
     * @param left The left inset expected.
     * @param top The top inset expected.
     * @param right The right inset expected.
     * @param bottom The bottom inset expected.
     */
    private static void assertInsets(SafeArea area, int left, int top, int right, int bottom)
    {
        assertEquals(left, area.getLeft());
        assertEquals(top, area.getTop());
        assertEquals(right, area.getRight());
        assertEquals(bottom, area.getBottom());
    }

    /**
     * Creates the area under test, nothing measured.
     *
     * @return The area.
     */
    protected abstract SafeArea createArea();

    /**
     * Changes the gestures of the system, on a surface that leaves nothing on its sides, up to the next iteration of
     * the loop.
     *
     * @param area The area created by {@link #createArea()}.
     * @param left The left inset, in device pixels.
     * @param top The top inset, in device pixels.
     * @param right The right inset, in device pixels.
     * @param bottom The bottom inset, in device pixels.
     */
    protected abstract void change(SafeArea area, int left, int top, int right, int bottom);

    /**
     * There is no inset until one is measured.
     */
    @Test
    void testInitial()
    {
        assertInsets(createArea(), 0, 0, 0, 0);
    }

    /**
     * Each change is read back, on its side, until the gestures are gone.
     */
    @Test
    void testChange()
    {
        final SafeArea area = createArea();

        change(area, 1, 2, 3, 4);
        assertInsets(area, 1, 2, 3, 4);
        change(area, 0, 80, 0, 48);
        assertInsets(area, 0, 80, 0, 48);
        change(area, 0, 0, 0, 0);
        assertInsets(area, 0, 0, 0, 0);
    }

    /**
     * A read allocates nothing.
     */
    @Test
    void testNoAllocation()
    {
        final SafeArea area = createArea();
        change(area, 1, 2, 3, 4);
        final int[] sum = new int[1];
        final Runnable round = () ->
        {
            int total = 0;
            for (int i = 0; i < READS; i++)
            {
                total += area.getLeft() + area.getTop() + area.getRight() + area.getBottom();
            }
            sum[0] = total;
        };

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(10 * READS, sum[0]);
    }
}
