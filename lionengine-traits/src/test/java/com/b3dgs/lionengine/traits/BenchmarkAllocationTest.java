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

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.ecs.CountingType;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.World;

/**
 * Allocation measure of the benchmark step of REQ-ECS-009: with 1,000 objects and the 4 standard traits, the full step
 * (the five systems of the scene, their four queries, removals and creations, one flush) allocates nothing in steady
 * state (ADR-0030, decision 3; ADR-0079; ADR-0081).
 *
 * <p>
 * Measured with the per-thread allocation counter of the JVM, in steady state by {@link AllocationMeasure}, with the
 * 1 KiB tolerance of the other allocation tests; this is the CI-asserted part of the benchmark, the wall-clock time is
 * {@link StepBenchmarkTest}.
 * </p>
 */
final class BenchmarkAllocationTest
{
    /** Objects. */
    private static final int OBJECTS = 1000;
    /** Warm-up steps, more than one full lifetime cycle. */
    private static final int WARMUP = 1000;
    /** Measured steps. */
    private static final int STEPS = 1000;
    /** Allocation tolerance, in bytes, over every measured step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * The steady benchmark step allocates nothing: no instance is created by the pools and no capacity grows.
     */
    @Test
    void testSteadyStepAllocatesNothing()
    {
        final BenchmarkWorld scene = new BenchmarkWorld(OBJECTS);
        scene.populate();
        scene.run(WARMUP);
        final World world = scene.getWorld();
        final int capacity = world.getObjectCapacity();
        final long created = created(scene);
        final long[] spawned = new long[1];

        final long allocated = AllocationMeasure.steadyState(() -> run(scene, spawned), ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(capacity, world.getObjectCapacity());
        assertEquals(created, created(scene));
        assertEquals(OBJECTS, world.getObjectCount());
        for (final Query query : scene.getQueries())
        {
            assertEquals(OBJECTS, query.getCount());
        }
        final long respawned = scene.getSpawned() - spawned[0];
        assertTrue(respawned > (long) STEPS, () -> "Respawned: " + respawned);
        assertTrue(Double.isFinite(scene.getChecksum()));
    }

    /**
     * Runs the measured steps, recording the respawns counted before them.
     *
     * @param scene The scene.
     * @param spawned The respawns counted at the start of the round, written first.
     */
    private static void run(BenchmarkWorld scene, long[] spawned)
    {
        spawned[0] = scene.getSpawned();
        scene.run(STEPS);
    }

    /**
     * Returns the instances created by the pools of the scene.
     *
     * @param scene The scene.
     * @return The sum of the creations of its four types.
     */
    private static long created(BenchmarkWorld scene)
    {
        long sum = 0L;
        for (final CountingType<?> type : scene.getTypes())
        {
            sum += type.getCreated();
        }
        return sum;
    }
}
