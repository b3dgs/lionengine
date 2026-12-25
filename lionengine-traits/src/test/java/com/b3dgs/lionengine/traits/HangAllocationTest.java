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

/**
 * Allocation measure of the steady step of {@link HangSystem}: hangers catching a rope, hanging from it and moving
 * along it allocate nothing per step (REQ-STD-024, REQ-PERF-001, ADR-0426, ADR-0517).
 */
final class HangAllocationTest
{
    /** Hangers. */
    private static final int HANGERS = 200;
    /** Steps of a round: a fall of 0.5 m caught, then moving along. */
    private static final int STEPS = 40;
    /** Allocation tolerance, in bytes, over every measured round. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Columns of the grids. */
    private static final int COLUMNS = 40;

    /**
     * Steady rounds of hangers let go above a rope, catching it and moving along it allocate nothing.
     */
    @Test
    void testSteadyStateAllocatesNothing()
    {
        final HangScene scene = new HangScene(COLUMNS, 10);
        scene.system.removeHangListener(scene.recorder);
        scene.marks.set(1, 5, COLUMNS - 2, HangScene.ROPE.marks());
        final long[] ids = new long[HANGERS];
        for (int i = 0; i < HANGERS; i++)
        {
            ids[i] = scene.add(2.0 + i * 0.1, 6.5);
            scene.hanger(ids[i]).setDelay(0.0);
            scene.collidables.get(ids[i]).setMask(0);
        }
        round(scene, ids);

        final long allocated = AllocationMeasure.steadyState(() -> round(scene, ids), ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(scene.hanger(ids[0]).isHanging());
    }

    /**
     * Steady rounds of hangers standing on a rope, climbing down to hang from it, then climbing up to stand on it
     * again, allocate nothing (ADR-0444).
     */
    @Test
    void testDescentAllocatesNothing()
    {
        final HangScene scene = new HangScene(COLUMNS, 10, HangScene.ROPE, HangScene.EDGE, HangScene.LINE);
        scene.system.removeHangListener(scene.recorder);
        scene.marks.set(1, 5, COLUMNS - 2, HangScene.LINE.marks());
        scene.platforms.fill(1, 5, COLUMNS - 2, 1);
        final long[] ids = new long[HANGERS];
        for (int i = 0; i < HANGERS; i++)
        {
            ids[i] = scene.add(2.0 + i * 0.1, 6.0 + HangScene.HEIGHT);
            scene.collidables.get(ids[i]).setMask(0);
        }
        scene.step(2);
        descentRound(scene, ids);

        final long allocated = AllocationMeasure.steadyState(() -> descentRound(scene, ids), ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(scene.jumpables.get(ids[0]).isGrounded());
        assertTrue(scene.system.descend(ids[0]));
    }

    /**
     * Steady rounds of hangers catching a rope that rises and goes down from cell to cell, then following it over its
     * joints with two hands, allocate nothing (ADR-0517).
     */
    @Test
    void testSurfaceAllocatesNothing()
    {
        final HangScene scene = new HangScene(COLUMNS, 10, HangKind.surface(1, true, false));
        scene.system.removeHangListener(scene.recorder);
        scene.collision.setTiles(null);
        for (int column = 1; column < COLUMNS - 1; column++)
        {
            scene.marks.set(column, 5, 1, 1);
            scene.slopes.set(column, 5, column % 2, 1 - column % 2);
        }
        final long[] ids = new long[HANGERS];
        for (int i = 0; i < HANGERS; i++)
        {
            ids[i] = scene.add(2.0 + i * 0.1, 6.5);
            scene.hanger(ids[i]).setDelay(0.0);
            scene.hanger(ids[i]).setGrip(0.5);
            scene.hanger(ids[i]).setEndMargin(0.25);
        }
        round(scene, ids);

        final long allocated = AllocationMeasure.steadyState(() -> round(scene, ids), ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(scene.hanger(ids[0]).isHanging());
    }

    /**
     * Climbs every hanger down from the rope it stands on, then up onto it, and grounds it again.
     *
     * @param scene The scene.
     * @param ids The hangers, standing on the rope.
     */
    private static void descentRound(HangScene scene, long[] ids)
    {
        for (final long id : ids)
        {
            scene.system.descend(id);
        }
        scene.step(1);
        for (final long id : ids)
        {
            scene.system.climb(id);
        }
        scene.step(2);
    }

    /**
     * Lets every hanger go above the rope, moving right, then plays the steps of a round.
     *
     * @param scene The scene.
     * @param ids The hangers.
     */
    private static void round(HangScene scene, long[] ids)
    {
        for (int i = 0; i < ids.length; i++)
        {
            final long id = ids[i];
            scene.system.release(id);
            final double x = 2.0 + i * 0.1;
            final Transformable transformable = scene.transformables.get(id);
            transformable.setPosition(x, 6.0);
            transformable.setPreviousPosition(x, 6.0);
            scene.setVelocity(id, 1.0, 0.0);
        }
        scene.step(STEPS);
    }
}
