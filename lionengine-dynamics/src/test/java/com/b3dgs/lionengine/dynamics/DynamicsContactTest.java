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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BoxListQuery;

/**
 * Tests of the contact events and of the triggers: begin and end of each pair, their order and fields, the listeners,
 * and the triggers that report without response (REQ-DYN-003, ADR-0221, ADR-0233).
 */
final class DynamicsContactTest
{
    /** Step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps per second. */
    private static final int RATE = 60;
    /** Tolerance of a computed value. */
    private static final double EPSILON = 1e-9;

    /**
     * A box landing on a static ground begins one contact, ground as {@code A}, normal up, a positive impulse; thrown
     * up, it ends that contact once.
     */
    @Test
    void testBoxLandsAndLeaves()
    {
        final Scene scene = new Scene();
        final ContactRecorder recorder = new ContactRecorder();
        scene.system.addContactListener(recorder);
        final long ground = scene.addBox(BodyType.STATIC, 0.0, -0.5, 5.0, 0.5);
        final long box = scene.addBox(BodyType.DYNAMIC, 0.0, 2.0, 0.5, 0.5);

        scene.run(RATE, STEP);

        assertEquals(1, recorder.events.size());
        final ContactRecorder.Event begin = recorder.events.get(0);
        assertTrue(begin.begin());
        assertEquals(ground, begin.objectA());
        assertEquals(box, begin.objectB());
        assertFalse(begin.tile());
        assertFalse(begin.trigger());
        assertEquals(0.0, begin.normalX(), EPSILON);
        assertEquals(1.0, begin.normalY(), EPSILON);
        assertEquals(0.0, begin.pointX(), 0.01);
        assertEquals(0.0, begin.pointY(), 0.05);
        assertEquals(0.0, begin.tileX());
        assertEquals(0.0, begin.tileY());
        assertTrue(begin.impulse() > 0.0);

        scene.body(box).applyImpulse(0.0, 5.0 * scene.body(box).getMass());
        scene.run(RATE / 2, STEP);

        assertEquals(2, recorder.events.size());
        final ContactRecorder.Event end = recorder.events.get(1);
        assertFalse(end.begin());
        assertEquals(ground, end.objectA());
        assertEquals(box, end.objectB());
        assertTrue(end.impulse() >= 0.0);
    }

    /**
     * A contact with a tile names the tile by its center, with {@link World#NO_OBJECT} as {@code B} and the normal from
     * the body toward the tile.
     */
    @Test
    void testTileContact()
    {
        final Scene scene = new Scene();
        final ContactRecorder recorder = new ContactRecorder();
        scene.system.addContactListener(recorder);
        scene.system.setTiles(new BoxListQuery(new Box(0.0, -0.5, 2.0, 1.0)));
        final long box = scene.addBox(BodyType.DYNAMIC, 0.0, 1.0, 0.5, 0.5);

        scene.run(RATE, STEP);

        assertEquals(1, recorder.events.size());
        final ContactRecorder.Event begin = recorder.events.get(0);
        assertEquals(box, begin.objectA());
        assertEquals(World.NO_OBJECT, begin.objectB());
        assertTrue(begin.tile());
        assertEquals(0.0, begin.tileX());
        assertEquals(-0.5, begin.tileY());
        assertEquals(0.0, begin.normalX(), EPSILON);
        assertEquals(-1.0, begin.normalY(), EPSILON);
        assertTrue(begin.impulse() > 0.0);
    }

    /**
     * The ends of a step come before its begins, each kind in ascending key; bodies placed at rest in contact begin at
     * the first step.
     */
    @Test
    void testOrder()
    {
        final Scene scene = new Scene();
        final ContactRecorder recorder = new ContactRecorder();
        scene.system.addContactListener(recorder);
        final long left = scene.addBox(BodyType.STATIC, 0.0, -0.5, 2.0, 0.5);
        final long first = scene.addBox(BodyType.DYNAMIC, -1.0, 0.5, 0.5, 0.5);
        final long second = scene.addBox(BodyType.DYNAMIC, 1.0, 0.5, 0.5, 0.5);
        final long right = scene.addBox(BodyType.STATIC, 10.0, -0.5, 2.0, 0.5);
        scene.world.flush();

        scene.run(1, STEP);

        assertEquals(2, recorder.events.size());
        assertTrue(recorder.events.get(0).begin());
        assertEquals(first, recorder.events.get(0).objectB());
        assertEquals(second, recorder.events.get(1).objectB());

        scene.run(RATE, STEP);
        recorder.events.clear();
        scene.at(first).setPosition(10.0, 0.5);
        scene.run(1, STEP);

        assertEquals(2, recorder.events.size());
        assertFalse(recorder.events.get(0).begin());
        assertEquals(left, recorder.events.get(0).objectA());
        assertEquals(first, recorder.events.get(0).objectB());
        assertTrue(recorder.events.get(1).begin());
        assertEquals(first, recorder.events.get(1).objectA());
        assertEquals(right, recorder.events.get(1).objectB());
    }

    /**
     * A body removed while in contact ends its contact at the next step, with its stale ID.
     */
    @Test
    void testRemovedBody()
    {
        final Scene scene = new Scene();
        final ContactRecorder recorder = new ContactRecorder();
        scene.system.addContactListener(recorder);
        final long ground = scene.addBox(BodyType.STATIC, 0.0, -0.5, 5.0, 0.5);
        final long box = scene.addBox(BodyType.DYNAMIC, 0.0, 0.5, 0.5, 0.5);
        scene.run(RATE, STEP);
        recorder.events.clear();

        scene.world.remove(box);
        scene.run(2, STEP);

        assertFalse(scene.world.isAlive(box));
        assertEquals(1, recorder.events.size());
        assertFalse(recorder.events.get(0).begin());
        assertEquals(ground, recorder.events.get(0).objectA());
        assertEquals(box, recorder.events.get(0).objectB());
    }

    /**
     * The listeners receive each event in registration order; a removed listener receives nothing more; a
     * {@code null}, duplicate or unknown listener is refused.
     */
    @Test
    void testListeners()
    {
        final Scene scene = new Scene();
        final List<String> calls = new ArrayList<>();
        final RigidContactListener first = new Named("first", calls);
        final RigidContactListener second = new Named("second", calls);
        final RigidContactListener silent = new RigidContactListener()
        {
            // The default methods only.
        };
        scene.system.addContactListener(first);
        scene.system.addContactListener(second);
        scene.system.addContactListener(silent);
        scene.addBox(BodyType.STATIC, 0.0, -0.5, 5.0, 0.5);
        final long box = scene.addBox(BodyType.DYNAMIC, 0.0, 0.5, 0.5, 0.5);
        scene.world.flush();

        assertThrows(IllegalArgumentException.class, () -> scene.system.addContactListener(null));
        assertThrows(IllegalArgumentException.class, () -> scene.system.addContactListener(first));
        assertThrows(IllegalArgumentException.class, () -> scene.system.removeContactListener(null));

        scene.run(1, STEP);
        assertEquals(List.of("first begin", "second begin"), calls);

        scene.system.removeContactListener(first);
        assertThrows(IllegalArgumentException.class, () -> scene.system.removeContactListener(first));
        scene.world.remove(box);
        scene.run(2, STEP);
        assertEquals(List.of("first begin", "second begin", "second end"), calls);
        scene.system.removeContactListener(silent);
        scene.system.removeContactListener(second);
    }

    /**
     * A ball crossing a static trigger at constant speed reports its begin and end, never slowed, with a zero impulse.
     */
    @Test
    void testTriggerReports()
    {
        final Scene scene = new Scene();
        scene.system.getSettings().setGravity(0.0, 0.0);
        final ContactRecorder recorder = new ContactRecorder();
        scene.system.addContactListener(recorder);
        final long trigger = scene.addBox(BodyType.STATIC, 0.0, 0.0, 1.0, 1.0);
        final long ball = scene.addCircle(BodyType.DYNAMIC, -3.0, 0.0, 0.25);
        scene.world.flush();
        scene.body(trigger).setTrigger(true);
        scene.body(ball).setVelocity(3.0, 0.0);

        scene.run(2 * RATE, STEP);

        assertEquals(3.0, scene.body(ball).getVelocityX());
        assertEquals(0.0, scene.body(ball).getVelocityY());
        assertEquals(0.0, scene.body(ball).getAngularVelocity());
        assertEquals(3.0, scene.at(ball).getX(), 1e-6);
        assertEquals(1, recorder.count(true));
        assertEquals(1, recorder.count(false));
        final ContactRecorder.Event begin = recorder.events.get(0);
        assertTrue(begin.begin());
        assertTrue(begin.trigger());
        assertEquals(trigger, begin.objectA());
        assertEquals(ball, begin.objectB());
        assertEquals(0.0, begin.impulse());
        assertTrue(recorder.events.get(1).trigger());
    }

    /**
     * A dynamic trigger falls through a static body and through tiles, reporting both; it meets another trigger.
     */
    @Test
    void testDynamicTriggerFalls()
    {
        final Scene scene = new Scene();
        final ContactRecorder recorder = new ContactRecorder();
        scene.system.addContactListener(recorder);
        scene.system.setTiles(new BoxListQuery(new Box(0.0, -5.0, 4.0, 1.0)));
        final long ground = scene.addBox(BodyType.STATIC, 0.0, -0.5, 2.0, 0.5);
        final long zone = scene.addBox(BodyType.STATIC, 0.0, -2.5, 2.0, 0.5);
        final long falling = scene.addBox(BodyType.DYNAMIC, 0.0, 1.0, 0.25, 0.25);
        scene.world.flush();
        scene.body(falling).setTrigger(true);
        scene.body(zone).setTrigger(true);

        scene.run(2 * RATE, STEP);

        assertTrue(scene.at(falling).getY() < -8.0);
        assertEquals(3, recorder.count(true));
        assertEquals(3, recorder.count(false));
        assertEquals(ground, recorder.events.get(0).objectA());
        assertEquals(zone, recorder.events.get(2).objectA());
        assertTrue(recorder.events.stream().allMatch(ContactRecorder.Event::trigger));
        assertTrue(recorder.events.stream().anyMatch(ContactRecorder.Event::tile));
    }

    /**
     * A moving kinematic trigger crossing a sleeping box reports its contact and leaves the box asleep.
     */
    @Test
    void testTriggerDoesNotWake()
    {
        final Scene scene = new Scene();
        final ContactRecorder recorder = new ContactRecorder();
        scene.system.addContactListener(recorder);
        scene.addBox(BodyType.STATIC, 0.0, -0.5, 5.0, 0.5);
        final long box = scene.addBox(BodyType.DYNAMIC, 0.0, 0.5, 0.5, 0.5);
        final long sweeper = scene.addBox(BodyType.KINEMATIC, -3.0, 0.5, 0.25, 0.25);
        scene.world.flush();
        scene.body(sweeper).setTrigger(true);
        scene.run(RATE, STEP);
        assertTrue(scene.body(box).isSleeping());
        recorder.events.clear();

        scene.body(sweeper).setVelocity(3.0, 0.0);
        scene.run(2 * RATE, STEP);

        assertTrue(scene.body(box).isSleeping());
        assertEquals(1, recorder.count(true));
        assertEquals(1, recorder.count(false));
        assertEquals(box, recorder.events.get(0).objectA());
        assertEquals(sweeper, recorder.events.get(0).objectB());
    }

    /**
     * A listener recording its calls by name.
     */
    private static final class Named implements RigidContactListener
    {
        /** The name. */
        private final String name;
        /** The calls of every listener. */
        private final List<String> calls;

        /**
         * Creates the listener.
         *
         * @param name The name.
         * @param calls The calls of every listener.
         */
        Named(String name, List<String> calls)
        {
            this.name = name;
            this.calls = calls;
        }

        @Override
        public void onBegin(RigidContact contact)
        {
            calls.add(name + " begin");
        }

        @Override
        public void onEnd(RigidContact contact)
        {
            calls.add(name + " end");
        }
    }
}
