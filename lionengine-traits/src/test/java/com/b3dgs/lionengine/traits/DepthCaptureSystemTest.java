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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;

/**
 * Tests of {@link DepthCaptureSystem}: the previous depth is the depth the step started from whatever the order the
 * systems were added in, objects created during a step, excluded trait types, the refused arguments and the absence
 * of allocation (REQ-DEPTH-004, REQ-STD-011, REQ-RT-006, ADR-0250, ADR-0254).
 */
final class DepthCaptureSystemTest
{
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Slot of the game system of the tests, in the input and intent range (ADR-0034). */
    private static final int GAME_SLOT = 500;
    /** Objects captured per step in the allocation test. */
    private static final int OBJECTS = 1000;
    /** Measured steps of the allocation test. */
    private static final int STEPS = 1000;
    /** Allocation tolerance, in bytes, over every measured step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The world. */
    private final World world = new World();
    /** The depths. */
    private final TraitStorage<Depth> depths = world.register(Depth.TYPE);

    /**
     * Creates the test.
     */
    DepthCaptureSystemTest()
    {
        super();
    }

    /**
     * Requests an object at a depth, its previous depth equal to it.
     *
     * @param z The depth, in meters.
     * @return The object ID, pending until the flush.
     */
    private long create(double z)
    {
        final long id = world.create();
        final Depth depth = depths.add(id);
        depth.setZ(z);
        depth.setPreviousZ(z);
        return id;
    }

    /**
     * Runs the measured number of updates.
     */
    private void steps()
    {
        for (int step = 0; step < STEPS; step++)
        {
            world.update(STEP);
        }
    }

    /**
     * The slot is the one of the capture of the positions, before every other slot.
     */
    @Test
    void testSlot()
    {
        assertEquals(Integer.MIN_VALUE, DepthCaptureSystem.SLOT);
        assertEquals(TransformCaptureSystem.SLOT, DepthCaptureSystem.SLOT);
    }

    /**
     * The capture runs before every other system: a game system moving the depth at slot 500 leaves the previous depth
     * at the value of the step start, even when the capture is added last; an object nothing moves has its previous
     * depth equal to its depth.
     */
    @Test
    void testCapturedAtStepStart()
    {
        final long asteroid = create(300.0);
        final long pillar = create(20.0);
        world.flush();
        world.addSystem(step ->
        {
            final Depth depth = depths.get(asteroid);
            depth.setZ(depth.getZ() - 60.0);
        }, GAME_SLOT);
        final DepthCaptureSystem capture = new DepthCaptureSystem(world, depths);
        world.addSystem(capture, DepthCaptureSystem.SLOT);

        world.update(STEP);

        assertEquals(2, capture.getQuery().getCount());
        DepthTest.assertState(depths.get(asteroid), 240.0, 300.0, 0.5, 0.5);
        DepthTest.assertState(depths.get(pillar), 20.0, 20.0, 0.5, 0.5);

        world.update(STEP);

        DepthTest.assertState(depths.get(asteroid), 180.0, 240.0, 0.5, 0.5);
        DepthTest.assertState(depths.get(pillar), 20.0, 20.0, 0.5, 0.5);
    }

    /**
     * An object created during a step keeps the previous depth the game gave it until the next step start.
     */
    @Test
    void testCreatedDuringStep()
    {
        final long[] created = new long[1];
        world.addSystem(new DepthCaptureSystem(world, depths), DepthCaptureSystem.SLOT);
        world.addSystem(step ->
        {
            if (created[0] == World.NO_OBJECT)
            {
                created[0] = create(50.0);
            }
            else
            {
                depths.get(created[0]).setZ(45.0);
            }
        }, GAME_SLOT);

        world.update(STEP);

        DepthTest.assertState(depths.get(created[0]), 50.0, 50.0, 0.5, 0.5);

        world.update(STEP);

        DepthTest.assertState(depths.get(created[0]), 45.0, 50.0, 0.5, 0.5);

        world.update(STEP);

        DepthTest.assertState(depths.get(created[0]), 45.0, 45.0, 0.5, 0.5);
    }

    /**
     * An object carrying an excluded trait type is not captured; the others are (REQ-STD-011).
     */
    @Test
    void testExcluded()
    {
        final TraitStorage<Object> proxies = world.register(new MarkerType());
        final DepthCaptureSystem capture = new DepthCaptureSystem(world, depths, new TraitStorage<?>[]
        {
            proxies
        });
        world.addSystem(capture, DepthCaptureSystem.SLOT);
        final long kept = create(10.0);
        final long proxy = create(20.0);
        proxies.add(proxy);
        world.flush();
        depths.get(kept).setZ(40.0);
        depths.get(proxy).setZ(50.0);

        world.update(STEP);

        assertEquals(1, capture.getQuery().getCount());
        DepthTest.assertState(depths.get(kept), 40.0, 40.0, 0.5, 0.5);
        DepthTest.assertState(depths.get(proxy), 50.0, 20.0, 0.5, 0.5);
    }

    /**
     * Invalid arguments are refused.
     */
    @Test
    void testInvalidArguments()
    {
        final TraitStorage<?>[] none = new TraitStorage<?>[0];
        final World other = new World();
        final TraitStorage<Depth> foreign = other.register(Depth.TYPE);

        assertThrows(IllegalArgumentException.class, () -> new DepthCaptureSystem(null, depths));
        assertThrows(IllegalArgumentException.class, () -> new DepthCaptureSystem(world, null));
        assertThrows(IllegalArgumentException.class, () -> new DepthCaptureSystem(world, depths, null));
        assertThrows(IllegalArgumentException.class, () -> new DepthCaptureSystem(world, foreign, none));
        assertThrows(IllegalArgumentException.class, () -> new DepthCaptureSystem(world, depths, new TraitStorage<?>[]
        {
            depths
        }));
        assertThrows(IllegalArgumentException.class, () -> new DepthCaptureSystem(world, depths, new TraitStorage<?>[]
        {
            null
        }));
    }

    /**
     * Steady steps of 1,000 objects moved in depth and captured allocate nothing.
     */
    @Test
    void testSteadyStateAllocatesNothing()
    {
        world.addSystem(new DepthCaptureSystem(world, depths), DepthCaptureSystem.SLOT);
        final long first = create(0.0);
        for (int i = 1; i < OBJECTS; i++)
        {
            create(i);
        }
        world.flush();
        world.addSystem(step ->
        {
            final Depth depth = depths.get(first);
            depth.setZ(depth.getZ() + 1.0);
        }, GAME_SLOT);
        steps();

        final long allocated = AllocationMeasure.steadyState(this::steps, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(OBJECTS, world.getObjectCount());
        assertEquals(depths.get(first).getZ() - 1.0, depths.get(first).getPreviousZ());
    }
}
