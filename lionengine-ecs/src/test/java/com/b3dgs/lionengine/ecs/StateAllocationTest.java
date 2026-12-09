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
package com.b3dgs.lionengine.ecs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Allocation measure of the state checks of the world: {@link World#isPending(long)} and {@link World#isAlive(long)}
 * allocate nothing, on pending, alive, stale and foreign IDs (REQ-ECS-002).
 *
 * <p>
 * Measured with the per-thread allocation counter of the JVM, in steady state by {@link AllocationMeasure}; the
 * tolerance absorbs the counter's own noise, far below one allocation per check.
 * </p>
 */
final class StateAllocationTest
{
    /** Checks of each ID per round. */
    private static final int CHECKS = 10_000;
    /** Allocation tolerance, in bytes, over every measured round. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The world. */
    private final World world = new World();
    /** The IDs checked: pending, alive, stale, never given. */
    private final long[] ids = new long[4];
    /** The number of pending objects found. */
    private long pending;
    /** The number of alive objects found. */
    private long alive;

    /**
     * Checking whether an object is pending or alive allocates nothing.
     */
    @Test
    void testChecksAllocateNothing()
    {
        final long stale = world.create();
        world.flush();
        world.remove(stale);
        final long living = world.create();
        world.flush();
        ids[0] = world.create();
        ids[1] = living;
        ids[2] = stale;
        ids[3] = Long.MAX_VALUE;
        checks();

        final long allocated = AllocationMeasure.steadyState(this::checks, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(pending, alive);
    }

    /**
     * Runs the checks of a round.
     */
    private void checks()
    {
        for (int i = 0; i < CHECKS; i++)
        {
            for (final long id : ids)
            {
                if (world.isPending(id))
                {
                    pending++;
                }
                if (world.isAlive(id))
                {
                    alive++;
                }
            }
        }
    }
}
