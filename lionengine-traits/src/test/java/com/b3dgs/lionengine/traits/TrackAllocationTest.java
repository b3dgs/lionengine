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
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Track;

/**
 * Allocation measure of the steady step of {@link TrackSystem}: riders moved along a track and free riders checked
 * against every track allocate nothing per step (REQ-STD-022, REQ-PERF-001, ADR-0312).
 */
final class TrackAllocationTest
{
    /** Riders per kind. */
    private static final int RIDERS = 500;
    /** Measured steps. */
    private static final int STEPS = 1000;
    /** Allocation tolerance, in bytes, over every measured step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;

    /**
     * Steady steps of riders riding and riders free allocate nothing.
     */
    @Test
    void testSteadyStateAllocatesNothing()
    {
        final World world = new World();
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
        final TraitStorage<TrackRider> riders = world.register(TrackRider.TYPE);
        final TrackSystem system = new TrackSystem(world, transformables, movables, collidables, riders);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        world.addSystem(system, TrackSystem.SLOT);
        system.addTrack(new Track(-1.0, 0.0, 0.0).line(1.0).arc(1.0, 360.0).line(1.0E6));
        system.addTrack(new Track(0.0, 10.0, 0.0).line(5.0));
        for (int i = 0; i < 2 * RIDERS; i++)
        {
            final long id = world.create();
            final boolean riding = i < RIDERS;
            final double x = riding ? -1.01 : i * 0.01;
            final double y = riding ? 0.5 : 20.0;
            final Transformable transformable = transformables.add(id);
            transformable.setPosition(x, y);
            transformable.setPreviousPosition(x, y);
            movables.add(id).setVelocity(riding ? 8.0 : 0.0, 0.0);
            collidables.add(id).setSize(0.5, 1.0);
            riders.add(id).setGravity(-5.0);
        }
        world.flush();
        steps(world);

        final long allocated = AllocationMeasure.steadyState(() -> steps(world), ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(riders.get(system.getQuery().getId(0)).isRiding());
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
