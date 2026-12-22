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

/**
 * Allocation measure of the steady step of {@link ProjectileSystem}: shots fired, flying, ending on targets, on the
 * wall and at their life, and their ends reported, allocate nothing per step (REQ-STD-025, REQ-PERF-001, ADR-0428).
 */
final class ProjectileAllocationTest
{
    /** Shots of a round. */
    private static final int SHOTS = 60;
    /** Steps of a round: every shot ends within it. */
    private static final int STEPS = 12;
    /** Allocation tolerance, in bytes, over every measured round. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Steady rounds of shots allocate nothing.
     */
    @Test
    void testSteadyStateAllocatesNothing()
    {
        final ProjectileScene scene = new ProjectileScene();
        scene.system.removeProjectileListener(scene.recorder);
        final int[] ends = new int[1];
        scene.system.addProjectileListener((id, end, x, y, other, effect) -> ends[0]++);
        for (int i = 0; i < SHOTS / 3; i++)
        {
            scene.target(38.0, 1.0 + i, 0.5);
        }
        scene.world.reserve(SHOTS * 4);
        round(scene);

        final long allocated = AllocationMeasure.steadyState(() -> round(scene), ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(0, ends[0] % SHOTS);
    }

    /**
     * Fires the shots of a round, then plays its steps: a third on the targets, a third on the wall, a third at their
     * life.
     *
     * @param scene The scene.
     */
    private static void round(ProjectileScene scene)
    {
        for (int i = 0; i < SHOTS; i++)
        {
            final int row = i / 3;
            final long id = scene.shot(30.0, 1.0 + row, 120.0);
            if (i % 3 == 1)
            {
                scene.collidables.get(id).setMask(0);
            }
            else if (i % 3 == 2)
            {
                scene.lifetimes.add(id).setDuration(0.05);
                scene.world.flush();
                scene.projectiles.get(id).setHittingTiles(false);
                scene.transformables.get(id).setPosition(30.0, 100.0 + row);
                scene.transformables.get(id).setPreviousPosition(30.0, 100.0 + row);
            }
            scene.system.fire(id, 1.0, 0.0);
        }
        scene.step(STEPS);
    }
}
