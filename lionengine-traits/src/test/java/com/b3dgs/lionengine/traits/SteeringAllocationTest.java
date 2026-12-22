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
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.World;

/**
 * Allocation measure of {@link Steering}: the start, every behavior of batch 4 and the apply, in a world with the
 * movement, allocate nothing (REQ-STD-019, REQ-PERF-001, ADR-0030, ADR-0255).
 */
final class SteeringAllocationTest
{
    /** Objects steered. */
    private static final int OBJECTS = 200;
    /** Measured steps of a round. */
    private static final int STEPS = 100;
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Allocation tolerance, in bytes, over a measured round. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** The path followed. */
    private static final double[] PATH =
    {
        0.0, 0.0, 10.0, 0.0, 10.0, 10.0, 0.0, 10.0
    };

    /**
     * Steady steps of 200 objects that seek, flee, arrive, pursue, evade, wander and follow a path allocate nothing,
     * measured by {@link AllocationMeasure}.
     */
    @Test
    void testBehaviorsAndApplyAllocateNothing()
    {
        final World world = new World();
        final RandomSource random = world.getRandomSource();
        final Transformable prey = new Transformable();
        prey.place(1.0, 9.0);
        final Movable preyMovable = new Movable();
        preyMovable.setVelocity(0.5, -0.5);
        final Transformable hunter = new Transformable();
        hunter.place(9.0, 1.0);
        final Movable hunterMovable = new Movable();
        hunterMovable.setVelocity(-0.5, 0.5);
        final SteeringScene scene = new SteeringScene(world, (steering, position) ->
        {
            steering.seek(5.0, 5.0, 0.2);
            steering.flee(4.0, 4.0, 3.0, 0.2);
            steering.arrive(6.0, 2.0, 2.0, 0.2);
            steering.pursue(prey, preyMovable, 1.0, 0.2);
            steering.evade(hunter, hunterMovable, 1.0, 3.0, 0.2);
            steering.wander(2.0, 1.0, 90.0, random, 0.2);
            steering.follow(PATH, 4, 0.5, 1.0, 0.2);
        });
        for (int i = 0; i < OBJECTS; i++)
        {
            scene.add(i % 20, i / 20, 3.0, 6.0);
        }
        world.flush();
        steps(world);

        final long allocated = AllocationMeasure.steadyState(() -> steps(world), ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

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
}
