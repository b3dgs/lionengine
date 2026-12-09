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
package com.b3dgs.lionengine.traits;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.LargeAngles;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.World;

/**
 * Allocation measure of the wander of {@link Steering} in a process that computed the sines of large angles before
 * (REQ-STD-019, REQ-PERF-001, ADR-0255, ADR-0292): run alone, the class fails with a wander that calls
 * {@link StrictMath} for its direction.
 */
final class SteeringSineAllocationTest
{
    /** Objects steered. */
    private static final int OBJECTS = 200;
    /** Measured steps of a round. */
    private static final int STEPS = 100;
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Allocation tolerance, in bytes, over a measured round. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Runs the measured number of updates.
     *
     * @param world The world.
     */
    private static void steps(World world)
    {
        for (int step = 0; step < STEPS; step++)
        {
            world.update(STEP);
        }
    }

    /**
     * Creates the test.
     */
    SteeringSineAllocationTest()
    {
        super();
    }

    /**
     * Steady steps of 200 objects that wander allocate nothing after {@link LargeAngles#compute()}.
     */
    @Test
    void testWanderAfterLargeAngles()
    {
        final double large = LargeAngles.compute();
        final World world = new World();
        final RandomSource random = world.getRandomSource();
        final SteeringScene scene = new SteeringScene(world,
                                                      (steering, position) -> steering.wander(2.0,
                                                                                              1.0,
                                                                                              90.0,
                                                                                              random,
                                                                                              1.0));
        for (int i = 0; i < OBJECTS; i++)
        {
            scene.add(i % 20, i / 20, 3.0, 6.0);
        }
        world.flush();

        final long allocated = AllocationMeasure.steadyState(() -> steps(world), ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(Double.isFinite(large));
    }
}
