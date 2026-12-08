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
import com.b3dgs.lionengine.ecs.World;

/**
 * Allocation measure of the flocking and the avoidance: 200 objects that separate, align, keep together, avoid the
 * walls and the pillars and fly, in a world with the movement and the collision, allocate nothing once the buffer of
 * the caster fits, over the whole query or through a {@link NeighbourGrid} (REQ-STD-020, REQ-STD-021, REQ-PERF-001,
 * ADR-0030, ADR-0262, ADR-0279).
 */
final class FlockAllocationTest
{
    /** Objects of the flock. */
    private static final int OBJECTS = 200;
    /** Columns of the flock at the start. */
    private static final int COLUMNS = 20;
    /** Spacing of the flock at the start, in meters. */
    private static final double SPACING = 0.8;
    /** Measured steps of a round. */
    private static final int STEPS = 100;
    /** Warm-up steps: the buffers of the casters and the broad phase grow. */
    private static final int WARMUP = 200;
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Allocation tolerance, in bytes, over a measured round. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Steady steps of 200 objects with every behavior of the flock allocate nothing, measured by
     * {@link AllocationMeasure}.
     */
    @Test
    void testFlockAllocatesNothing()
    {
        assertAllocatesNothing(null);
    }

    /**
     * Steady steps of 200 objects with every behavior of the flock, the neighbours read through a grid built each
     * step, allocate nothing, measured by {@link AllocationMeasure}.
     */
    @Test
    void testFlockWithGridAllocatesNothing()
    {
        assertAllocatesNothing(new NeighbourGrid(0.0, 0.0, 40.0, 20.0, FlockSystem.NEIGHBOUR_RADIUS, OBJECTS));
    }

    /**
     * Steps 200 objects in a room with pillars and checks that the steady steps allocate nothing.
     *
     * @param grid The neighbour grid, {@code null} to walk the whole query.
     */
    private static void assertAllocatesNothing(NeighbourGrid grid)
    {
        final World world = new World();
        final FlockScene scene = new FlockScene(world, FlockWalls.room(40.0, 20.0), grid);
        for (int x = 0; x < 4; x++)
        {
            for (int y = 0; y < 3; y++)
            {
                scene.addPillar(22.0 + x * 5.0, 4.0 + y * 6.0, 0.6);
            }
        }
        scene.addGrid(OBJECTS, COLUMNS, 1.0, 6.0, SPACING, SPACING);
        world.flush();
        steps(world, WARMUP);

        final long allocated = AllocationMeasure.steadyState(() -> steps(world, STEPS), ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * Runs updates.
     *
     * @param world The world.
     * @param count The number of updates.
     */
    private static void steps(World world, int count)
    {
        for (int step = 0; step < count; step++)
        {
            world.update(STEP);
        }
    }
}
