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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.physics.Circle;

/**
 * Tests of the life of the joints: the islands they link and wake, their removal with a body and its report, their
 * removal by the game, and the bodies they skip (REQ-DYN-003, REQ-DYN-004, ADR-0221, ADR-0233, ADR-0239).
 */
final class DynamicsJointLifecycleTest
{
    /** Step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps per second. */
    private static final int RATE = 60;

    /**
     * Creating a joint between two boxes asleep apart wakes both; they then sleep as one island, and an impulse on one
     * wakes the other in the same step.
     */
    @Test
    void testJointWakesAndLinksIslands()
    {
        final Scene scene = new Scene();
        scene.addBox(BodyType.STATIC, 0.0, -0.5, 10.0, 0.5);
        final long left = scene.addBox(BodyType.DYNAMIC, -2.0, 0.5, 0.5, 0.5);
        final long right = scene.addBox(BodyType.DYNAMIC, 2.0, 0.5, 0.5, 0.5);
        scene.run(RATE, STEP);
        assertTrue(scene.body(left).isSleeping());
        assertTrue(scene.body(right).isSleeping());

        scene.system.createDistanceJoint(left, right, -2.0, 0.5, 2.0, 0.5);

        assertFalse(scene.body(left).isSleeping());
        assertFalse(scene.body(right).isSleeping());
        scene.run(RATE, STEP);
        assertTrue(scene.body(left).isSleeping());
        assertTrue(scene.body(right).isSleeping());

        scene.body(left).applyImpulse(-2.0, 0.0);
        scene.run(1, STEP);

        assertFalse(scene.body(right).isSleeping());
        assertTrue(scene.body(right).getVelocityX() < 0.0);
        assertEquals(4.0, scene.at(right).getX() - scene.at(left).getX(), 1e-3);
    }

    /**
     * A box hanging from a moving kinematic body by a revolute joint is carried and never sleeps.
     */
    @Test
    void testKinematicKeepsAwake()
    {
        final Scene scene = new Scene();
        final long carrier = scene.addBox(BodyType.KINEMATIC, 0.0, 0.0, 0.5, 0.1);
        final long box = scene.addBox(BodyType.DYNAMIC, 0.0, -1.0, 0.2, 0.2);
        scene.world.flush();
        scene.body(carrier).setVelocity(0.5, 0.0);
        scene.system.createRevoluteJoint(carrier, box, 0.0, 0.0);

        scene.run(4 * RATE, STEP);

        assertFalse(scene.body(box).isSleeping());
        assertEquals(2.0, scene.at(carrier).getX(), 1e-9);
        assertTrue(scene.at(box).getX() > 1.5);
    }

    /**
     * Removing the middle body of a chain of three removes its two joints at the flush, reported in creation order with
     * the removed object, both joints already removed; the end bodies wake and fall.
     */
    @Test
    void testBodyRemovedWithJoints()
    {
        final Scene scene = new Scene();
        final long anchor = scene.addBox(BodyType.STATIC, 0.0, 0.0, 0.1, 0.1);
        final long middle = scene.addBox(BodyType.DYNAMIC, 0.0, -1.0, 0.1, 0.1);
        final long end = scene.addBox(BodyType.DYNAMIC, 0.0, -2.0, 0.1, 0.1);
        scene.world.flush();
        final RevoluteJoint upper = scene.system.createRevoluteJoint(anchor, middle, 0.0, -0.5);
        final RevoluteJoint lower = scene.system.createRevoluteJoint(middle, end, 0.0, -1.5);
        final List<Joint> removed = new ArrayList<>();
        final List<Long> objects = new ArrayList<>();
        scene.system.addJointListener((joint, objectId) ->
        {
            assertTrue(joint.isRemoved());
            assertTrue(scene.world.isAlive(objectId));
            removed.add(joint);
            objects.add(Long.valueOf(objectId));
        });
        scene.run(RATE, STEP);
        assertTrue(scene.body(end).isSleeping());
        final double y = scene.at(end).getY();

        scene.world.remove(middle);
        scene.world.flush();

        assertEquals(List.of(upper, lower), removed);
        assertEquals(List.of(Long.valueOf(middle), Long.valueOf(middle)), objects);
        assertEquals(0, scene.system.getJointCount());
        assertFalse(scene.body(end).isSleeping());
        scene.run(RATE / 2, STEP);
        assertTrue(scene.at(end).getY() < y - 0.5);
    }

    /**
     * Removing the rigid body of an object removes its joints, reported with that object; removing its transformable
     * only skips its joint while it lacks one.
     */
    @Test
    void testTraitRemoved()
    {
        final Scene scene = new Scene();
        final long anchor = scene.addBox(BodyType.STATIC, 0.0, 0.0, 0.1, 0.1);
        final long first = scene.addCircle(BodyType.DYNAMIC, 1.0, 0.0, 0.1);
        final long second = scene.addCircle(BodyType.DYNAMIC, -1.0, 0.0, 0.1);
        scene.world.flush();
        final DistanceJoint kept = scene.system.createDistanceJoint(anchor, first, 0.0, 0.0, 1.0, 0.0);
        final DistanceJoint dropped = scene.system.createDistanceJoint(second, anchor, -1.0, 0.0, 0.0, 0.0);
        final long[] reported = new long[1];
        final JointListener listener = (joint, objectId) ->
        {
            assertSame(dropped, joint);
            reported[0] = objectId;
        };
        scene.system.addJointListener(listener);

        scene.bodies.remove(second);
        scene.transformables.remove(first);
        scene.world.flush();

        assertEquals(second, reported[0]);
        assertTrue(dropped.isRemoved());
        assertFalse(kept.isRemoved());
        assertEquals(1, scene.system.getJointCount());
        scene.run(RATE, STEP);
        scene.system.removeJointListener(listener);
        scene.world.remove(anchor);
        scene.world.flush();
        assertTrue(kept.isRemoved());
        assertEquals(second, reported[0]);
    }

    /**
     * A joint removed by the game is not reported, wakes its bodies and stops acting; it cannot be removed twice, nor
     * by another system; changing it then wakes nothing.
     */
    @Test
    void testRemoveJoint()
    {
        final Scene scene = new Scene();
        final long anchor = scene.addBox(BodyType.STATIC, 0.0, 0.0, 0.1, 0.1);
        final long bob = scene.addCircle(BodyType.DYNAMIC, 0.0, -1.0, 0.1);
        scene.world.flush();
        final DistanceJoint joint = scene.system.createDistanceJoint(anchor, bob, 0.0, 0.0, 0.0, -1.0);
        final int[] events = new int[1];
        scene.system.addJointListener((removed, objectId) -> events[0]++);
        scene.run(RATE, STEP);
        assertTrue(scene.body(bob).isSleeping());
        final Scene other = new Scene();

        assertThrows(IllegalArgumentException.class, () -> other.system.removeJoint(joint));
        scene.system.removeJoint(joint);

        assertTrue(joint.isRemoved());
        assertFalse(scene.body(bob).isSleeping());
        assertEquals(0, events[0]);
        assertThrows(IllegalArgumentException.class, () -> scene.system.removeJoint(joint));
        assertThrows(IllegalArgumentException.class, () -> scene.system.removeJoint(null));
        scene.run(RATE / 2, STEP);
        assertTrue(scene.at(bob).getY() < -1.5);
        scene.body(bob).setSleeping(true);
        joint.setLength(3.0);
        joint.setCollideConnected(true);
        assertTrue(scene.body(bob).isSleeping());
        assertEquals(3.0, joint.getLength());
    }

    /**
     * A listener removing another joint of the removed body during its report leaves the others reported once each.
     */
    @Test
    void testListenerRemovesJoint()
    {
        final Scene scene = new Scene();
        final long hub = scene.addCircle(BodyType.DYNAMIC, 0.0, 0.0, 0.1);
        final long[] spokes = new long[3];
        for (int i = 0; i < spokes.length; i++)
        {
            spokes[i] = scene.addCircle(BodyType.DYNAMIC, i + 1.0, 0.0, 0.1);
        }
        scene.world.flush();
        final Joint[] joints = new Joint[spokes.length];
        for (int i = 0; i < spokes.length; i++)
        {
            joints[i] = scene.system.createWeldJoint(hub, spokes[i], i + 1.0, 0.0);
        }
        final List<Joint> reported = new ArrayList<>();
        scene.system.addJointListener((joint, objectId) ->
        {
            reported.add(joint);
            if (joint == joints[0])
            {
                scene.system.removeJoint(joints[1]);
            }
        });

        scene.world.remove(hub);
        scene.world.flush();

        assertEquals(List.of(joints[0], joints[2]), reported);
        assertEquals(0, scene.system.getJointCount());
    }

    /**
     * The creation of a joint refuses the same object twice, a pending object, an object without a rigid body, a stale
     * object, an anchor not finite and the anchors of a distance joint at one point.
     */
    @Test
    void testCreateRefused()
    {
        final Scene scene = new Scene();
        final long body = scene.addCircle(BodyType.DYNAMIC, 0.0, 0.0, 0.5);
        final long plain = scene.world.create();
        scene.transformables.add(plain);
        final long stale = scene.world.create();
        scene.world.flush();
        scene.world.remove(stale);
        scene.world.flush();
        final long pending = scene.addCircle(BodyType.DYNAMIC, 0.0, 0.0, 0.5);
        final DynamicsSystem system = scene.system;

        assertThrows(IllegalArgumentException.class, () -> system.createWeldJoint(body, body, 0.0, 0.0));
        assertThrows(IllegalStateException.class, () -> system.createWeldJoint(body, pending, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> system.createWeldJoint(body, plain, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> system.createRevoluteJoint(stale, body, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> system.createRevoluteJoint(body, plain, Double.NaN, 0.0));
        scene.world.flush();
        assertThrows(IllegalArgumentException.class,
                     () -> system.createDistanceJoint(body, pending, 1.0, 1.0, 1.0, 1.0));
        assertEquals(0, system.getJointCount());
    }

    /**
     * The joint listeners refuse {@code null}, a duplicate and an unknown listener.
     */
    @Test
    void testListenersRefused()
    {
        final DynamicsSystem system = new Scene().system;
        final JointListener listener = (joint, objectId) ->
        {
            // Nothing: only registered.
        };
        system.addJointListener(listener);

        assertThrows(IllegalArgumentException.class, () -> system.addJointListener(null));
        assertThrows(IllegalArgumentException.class, () -> system.addJointListener(listener));
        system.removeJointListener(listener);
        assertThrows(IllegalArgumentException.class, () -> system.removeJointListener(listener));
    }

    /**
     * A joint with a body without shape is skipped; once the body has a shape, the joint acts.
     */
    @Test
    void testShapelessBodySkipped()
    {
        final Scene scene = new Scene();
        final long anchor = scene.addBox(BodyType.STATIC, 0.0, 0.0, 0.1, 0.1);
        final long bob = scene.world.create();
        scene.transformables.add(bob).setPosition(0.0, -1.0);
        scene.bodies.add(bob);
        scene.world.flush();
        final DistanceJoint joint = scene.system.createDistanceJoint(anchor, bob, 0.0, 0.0, 0.0, -1.0);
        joint.setCollideConnected(true);

        scene.run(RATE, STEP);
        assertEquals(-1.0, scene.at(bob).getY());

        scene.body(bob).setShape(new Circle(0.0, 0.0, 0.1));
        scene.body(bob).setVelocity(1.0, 0.0);
        scene.run(RATE, STEP);
        assertEquals(1.0, Math.hypot(scene.at(bob).getX(), scene.at(bob).getY()), 1e-6);
    }

    /**
     * A bullet jointed to a static wall is not stopped by that wall, the joint keeping them from colliding, while
     * another bullet is.
     */
    @Test
    void testBulletPassesJointedWall()
    {
        final Scene scene = new Scene();
        scene.system.getSettings().setGravity(0.0, 0.0);
        final long wall = scene.addBox(BodyType.STATIC, 0.0, 0.0, 0.05, 1.0);
        final long jointed = scene.addCircle(BodyType.DYNAMIC, -1.0, 0.0, 0.05);
        final long free = scene.addCircle(BodyType.DYNAMIC, -1.0, 0.5, 0.05);
        scene.world.flush();
        scene.body(jointed).setBullet(true);
        scene.body(free).setBullet(true);
        final DistanceJoint rope = scene.system.createDistanceJoint(wall, jointed, -1.0, 100.0, -1.0, 0.0);
        rope.setSpring(0.01, 0.0);
        scene.body(jointed).setVelocity(120.0, 0.0);
        scene.body(free).setVelocity(120.0, 0.0);

        scene.run(2, STEP);

        assertTrue(scene.at(jointed).getX() > 1.0, () -> "Jointed: " + scene.at(jointed).getX());
        assertTrue(scene.at(free).getX() < 0.0, () -> "Free: " + scene.at(free).getX());
    }
}
