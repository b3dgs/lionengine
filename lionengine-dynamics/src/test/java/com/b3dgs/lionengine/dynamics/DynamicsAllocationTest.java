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
package com.b3dgs.lionengine.dynamics;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BoxListQuery;
import com.b3dgs.lionengine.physics.RayHit;
import com.b3dgs.lionengine.traits.Collidable;

/**
 * Tests that the steps of the dynamics system allocate nothing in steady state, with sleeping bodies, a bullet, a
 * trigger, contact listeners, joints, the kinematic collision and the rays too (REQ-DYN-002, REQ-DYN-003, REQ-DYN-004,
 * REQ-DYN-005, ADR-0221, ADR-0233, ADR-0239, ADR-0257, ADR-0476).
 */
final class DynamicsAllocationTest
{
    /** Measured steps. */
    private static final int STEPS = 200;
    /** Allocation tolerance, in bytes, over every measured step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Steps between two shots of the bullet. */
    private static final int SHOT = 20;

    /**
     * Steps of a pile of boxes, circles and polygons on tiles, its buffers grown by a warm-up second, allocate
     * nothing, measured in steady state by {@link AllocationMeasure}.
     */
    @Test
    void testSteadyStateAllocatesNothing()
    {
        final Scene scene = new Scene();
        scene.system.setTiles(new BoxListQuery(new Box(0.0, -0.5, 30.0, 1.0),
                                                    new Box(-6.0, 2.0, 1.0, 4.0),
                                                    new Box(6.0, 2.0, 1.0, 4.0)));
        final long[] ids = Pile.create(scene);
        scene.world.flush();
        scene.run(60, 1.0 / 60.0);
        final RigidBody pushed = scene.body(ids[0]);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int s = 0; s < STEPS; s++)
            {
                pushed.applyForce(1.0, 0.0);
                scene.run(1, 1.0 / 60.0);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * Steps of a pile asleep on tiles, with a bullet shot again and again through a trigger at a thin static box and
     * a contact listener, allocate nothing, measured in steady state by {@link AllocationMeasure}.
     */
    @Test
    void testSleepingBulletAndEventsAllocateNothing()
    {
        final Scene scene = new Scene();
        scene.system.setTiles(new BoxListQuery(new Box(0.0, -0.5, 30.0, 1.0),
                                                    new Box(-6.0, 2.0, 1.0, 4.0),
                                                    new Box(6.0, 2.0, 1.0, 4.0)));
        final long[] ids = Pile.create(scene);
        final long trigger = scene.addBox(BodyType.STATIC, 10.0, 0.5, 0.5, 0.5);
        scene.addBox(BodyType.STATIC, 13.0, 1.0, 0.05, 1.0);
        final long bullet = scene.addCircle(BodyType.DYNAMIC, 8.0, 0.5, 0.05);
        final int[] events = new int[2];
        scene.system.addContactListener(new RigidContactListener()
        {
            @Override
            public void onBegin(RigidContact contact)
            {
                events[0]++;
            }

            @Override
            public void onEnd(RigidContact contact)
            {
                events[1]++;
            }
        });
        scene.world.flush();
        scene.body(trigger).setTrigger(true);
        scene.body(bullet).setSwept(true);
        scene.run(300, 1.0 / 60.0);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int s = 0; s < STEPS; s++)
            {
                if (s % SHOT == 0)
                {
                    scene.at(bullet).setPosition(8.0, 0.5);
                    scene.body(bullet).setVelocity(100.0, 0.0);
                }
                scene.run(1, 1.0 / 60.0);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(scene.body(ids[0]).isSleeping());
        assertTrue(events[0] > 0 && events[1] > 0);
    }

    /**
     * Rays cast against a pile after each of its steps allocate nothing, measured in steady state by {@link
     * AllocationMeasure}.
     */
    @Test
    void testRaysAllocateNothing()
    {
        final Scene scene = new Scene();
        scene.system.setTiles(new BoxListQuery(new Box(0.0, -0.5, 30.0, 1.0)));
        Pile.create(scene);
        scene.world.flush();
        scene.run(60, 1.0 / 60.0);
        final RayHit hit = new RayHit();
        final int[] hits = new int[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int s = 0; s < STEPS; s++)
            {
                scene.run(1, 1.0 / 60.0);
                final double height = 0.01 * (s % SHOT);
                final long met = scene.system.castRay(-10.0, height, 20.0, 1.0, Collidable.ALL_LAYERS, hit);
                hits[0] += met == World.NO_OBJECT ? 0 : 1;
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(hits[0] > 0);
    }

    /**
     * Steps of a bridge of revolute joints holding a box, a pendulum, a spring, two welded boxes and a limited motor,
     * kept awake by a force on a plank, allocate nothing, measured in steady state by {@link AllocationMeasure}.
     */
    @Test
    void testJointsAllocateNothing()
    {
        final Scene scene = new Scene();
        final long[] ids = JointRig.create(scene);
        scene.run(60, 1.0 / 60.0);
        final RigidBody pushed = scene.body(ids[0]);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int s = 0; s < STEPS; s++)
            {
                pushed.applyForce(0.0, s % SHOT < SHOT / 2 ? 20.0 : -20.0);
                scene.run(1, 1.0 / 60.0);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(scene.at(ids[JointRig.PLANKS]).getY() > 1.5);
    }

    /**
     * Steps of the dynamics attached to the kinematic collision, a character pushing a crate back and forth, a solid
     * object carrying a crate, a box on a one-way platform object and a tall box, allocate nothing, measured in steady
     * state by {@link AllocationMeasure} (REQ-DYN-005, ADR-0257).
     */
    @Test
    void testCoexistenceAllocatesNothing()
    {
        final Arena arena = new Arena();
        final long[] ids = arena.yard();
        final int[] step = new int[1];
        for (; step[0] < 2 * SHOT * 9; step[0]++)
        {
            arena.drive(ids, step[0]);
        }

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int s = 0; s < STEPS; s++)
            {
                arena.drive(ids, step[0]++);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(arena.collision.getSolidBodies().getSolidCount() >= Arena.YARD_BODIES);
    }
}
