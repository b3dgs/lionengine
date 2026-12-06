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
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Allocation measure of the steady step of {@link CollisionSystem} with the tile push-out, on walking and hopping
 * objects landing, hitting walls and leaving the ground: nothing is allocated per step (REQ-STD-010, REQ-ECS-009,
 * ADR-0030, ADR-0083).
 *
 * <p>
 * Measured with the per-thread allocation counter of the JVM over 1,000 steps of the 1,000 objects of
 * {@link TileBenchmarkWorld}, in steady state by {@link AllocationMeasure}, with the 1 KiB tolerance of the other
 * allocation tests.
 * </p>
 */
final class TileCollisionAllocationTest
{
    /** Objects. */
    private static final int OBJECTS = 1000;
    /** Measured steps. */
    private static final int STEPS = 1000;
    /** Allocation tolerance, in bytes, over every measured step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Steps of 1,000 objects pushed out of the tiles allocate nothing, with half of them swept too, and with one in
     * eight a solid or platform object carrying and pushing the others and one in eight a pushable object too
     * (ADR-0210).
     *
     * @param swept {@code true} to make half of the objects swept.
     * @param roles {@code true} to make some objects solid, platform or pushable objects.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "false, false", "true, false", "false, true", "true, true"
    })
    void testSteadyStateAllocatesNothing(boolean swept, boolean roles)
    {
        final TileBenchmarkWorld scene = new TileBenchmarkWorld(OBJECTS);
        scene.populate(swept, roles);
        for (int step = 0; step < STEPS; step++)
        {
            scene.getWorld().update(TileBenchmarkWorld.STEP);
        }
        final long[] grounded = new long[1];

        final long allocated = AllocationMeasure.steadyState(() -> play(scene, grounded), ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(scene.getGrounded() > grounded[0], "No landing in the measured steps");
        assertEquals(OBJECTS, scene.getCollision().getTileQuery().getCount());
        assertEquals(roles, scene.getSolidContacts() > 0);
        assertEquals(roles, scene.getPushableContacts() > 0);
    }

    /**
     * Runs the measured steps, recording the landings counted before them.
     *
     * @param scene The scene.
     * @param grounded The landings counted at the start of the round, written first.
     */
    private static void play(TileBenchmarkWorld scene, long[] grounded)
    {
        grounded[0] = scene.getGrounded();
        for (int step = 0; step < STEPS; step++)
        {
            scene.getWorld().update(TileBenchmarkWorld.STEP);
        }
    }
}
