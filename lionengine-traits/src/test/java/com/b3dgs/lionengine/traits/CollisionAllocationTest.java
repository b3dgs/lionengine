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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.physics.RayHit;

/**
 * Allocation measure of the steady step of {@link CollisionSystem} on moving boxes and circles, with pairs starting
 * and ending, their events delivered and rays cast after each step, swept or not: nothing is allocated per step or
 * per cast
 * (REQ-STD-005, REQ-STD-014, REQ-STD-015, REQ-ECS-009, ADR-0030, ADR-0079, ADR-0082, ADR-0210).
 *
 * <p>
 * Measured with the per-thread allocation counter of the JVM, in steady state by {@link AllocationMeasure}, as the
 * {@code ecs} allocation tests; the tolerance absorbs the counter's own noise, far below one allocation per operation.
 * </p>
 */
final class CollisionAllocationTest
{
    /** Objects colliding per step. */
    private static final int OBJECTS = 1000;
    /** Warm-up and measured steps. */
    private static final int STEPS = 1000;
    /** Allocation tolerance, in bytes, over every measured step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Steady steps of 1,000 moving objects in a bounded area, half boxes and half circles, with enters and exits every
     * step and 64 rays cast across the area after each step, allocate nothing, with half of them swept too (their path
     * boxes and sweeps, ADR-0210).
     *
     * @param swept {@code true} to make half of the objects swept.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        false, true
    })
    void testSteadyStateAllocatesNothing(boolean swept)
    {
        final CollisionBenchmarkWorld scene = new CollisionBenchmarkWorld(OBJECTS);
        scene.populate(swept);
        for (int step = 0; step < STEPS; step++)
        {
            scene.getWorld().update(CollisionBenchmarkWorld.STEP);
        }
        final long[] events = new long[2];
        final RayHit hit = new RayHit();

        final long allocated = AllocationMeasure.steadyState(() -> play(scene, events, hit), ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(scene.getEvents() > events[0], "No event in the measured steps");
        assertTrue(events[1] > 0L, "No ray met an object");
        assertTrue(scene.getCollision().getPairCount() > 0, "No pair");
        assertEquals(OBJECTS, scene.getCollision().getQuery().getCount());
    }

    /**
     * Runs the measured steps, each followed by its rays, recording the events counted before them.
     *
     * @param scene The scene.
     * @param events The events counted at the start of the round, written first, then the rays that met an object.
     * @param hit The hit of the rays.
     */
    private static void play(CollisionBenchmarkWorld scene, long[] events, RayHit hit)
    {
        events[0] = scene.getEvents();
        events[1] = 0L;
        for (int step = 0; step < STEPS; step++)
        {
            scene.getWorld().update(CollisionBenchmarkWorld.STEP);
            events[1] += scene.castRays(hit);
        }
    }
}
