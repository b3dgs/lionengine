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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionRole;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.SolidBodies;

/**
 * Tests of the attachment of a dynamics system to a collision system (REQ-DYN-005, ADR-0257): its refusals, the
 * bodies given to the movers, the objects seen as kinematic boxes and the push of a body that does not give way.
 */
final class DynamicsCouplingTest
{
    /** Tolerance of a resting position, in meters: the slop of the solver. */
    private static final double REST = 0.01;

    /**
     * An object with a rigid body, a collidable and a movable is refused at the flush, whichever trait comes last.
     */
    @Test
    void testBothTraitsRefusedAtFlush()
    {
        final Arena first = new Arena();
        final long both = first.box(BodyType.DYNAMIC, 0.0, 3.0, 0.5, 0.5);
        first.collidables.add(both);
        first.movables.add(both);
        final IllegalStateException refused = assertThrows(IllegalStateException.class, first.world::flush);
        assertTrue(refused.getMessage().contains("Object " + both), refused::getMessage);

        final Arena second = new Arena();
        final long body = second.box(BodyType.DYNAMIC, 0.0, 3.0, 0.5, 0.5);
        second.collidables.add(body);
        second.run(1);
        second.movables.add(body);
        assertThrows(IllegalStateException.class, second.world::flush);

        final Arena third = new Arena();
        final long mover = third.character(0.0, 3.0);
        third.run(1);
        third.bodies.add(mover);
        assertThrows(IllegalStateException.class, third.world::flush);
    }

    /**
     * A character and a dynamic box moving sideways into a column of three touching kinematic boxes stop at its side,
     * on the floor: the inner edges between the boxes do not lift them to the top of the column.
     */
    @Test
    void testColumnOfKinematicBoxesStopsAtSide()
    {
        final Arena arena = new Arena();
        for (int i = 0; i < 3; i++)
        {
            arena.box(BodyType.KINEMATIC, 3.0, 0.5 + i, 0.5, 0.5);
        }
        final long character = arena.character(0.0, 0.0);
        final long box = arena.box(BodyType.DYNAMIC, 4.5, 0.35, 0.35, 0.35);
        arena.world.flush();
        arena.body(box).setFixedRotation(true);
        double highest = 0.0;
        for (int i = 0; i < 90; i++)
        {
            arena.body(box).setVelocity(-10.0, arena.body(box).getVelocityY());
            arena.walk(1, character, 7.5);
            highest = Math.max(highest, Math.max(arena.at(character).getY(), arena.at(box).getY()));
        }

        assertEquals(2.25, arena.at(character).getX(), 1e-9);
        assertEquals(0.0, arena.at(character).getY(), 1e-9);
        assertEquals(3.85, arena.at(box).getX(), REST);
        assertEquals(0.35, arena.at(box).getY(), REST);
        final double lifted = highest;
        assertTrue(lifted < 0.35 + REST, () -> "Lifted to " + lifted);
    }

    /**
     * The attachment refuses a missing argument, a collision system without the tile storages, a second attachment and
     * an object of the world that is both a rigid body and a mover; a refused attachment attaches nothing.
     */
    @Test
    void testAttachRefused()
    {
        final Arena arena = new Arena(false);
        final CollisionSystem bare = new CollisionSystem(arena.world, arena.transformables, arena.collidables);

        final DynamicsSystem dynamics = arena.dynamics;
        final CollisionSystem collision = arena.collision;
        assertThrows(IllegalArgumentException.class, () -> dynamics.attach(null, arena.collidables, arena.movables));
        assertThrows(IllegalArgumentException.class, () -> dynamics.attach(collision, null, arena.movables));
        assertThrows(IllegalArgumentException.class, () -> dynamics.attach(collision, arena.collidables, null));
        assertThrows(IllegalStateException.class, () -> arena.dynamics.attach(bare, arena.collidables, arena.movables));
        assertThrows(IllegalStateException.class, bare::getSolidBodies);

        final long both = arena.box(BodyType.DYNAMIC, 0.0, 3.0, 0.5, 0.5);
        arena.collidables.add(both);
        arena.movables.add(both);
        arena.world.flush();
        assertThrows(IllegalStateException.class,
                     () -> arena.dynamics.attach(arena.collision, arena.collidables, arena.movables));
        assertNull(arena.collision.getSolidBodies());

        arena.movables.remove(both);
        arena.world.flush();
        arena.dynamics.attach(arena.collision, arena.collidables, arena.movables);
        assertNotNull(arena.collision.getSolidBodies());
        assertThrows(IllegalStateException.class,
                     () -> arena.dynamics.attach(arena.collision, arena.collidables, arena.movables));
    }

    /**
     * The movers see the bodies that are not sensors and whose object is not already a solid, platform or pushable
     * object, in ascending ID, with their layer, mask and boxes; a still body has the same box at the start and at the
     * end of the step.
     */
    @Test
    void testBodiesGivenToMovers()
    {
        final Arena arena = new Arena();
        final long plain = arena.box(BodyType.DYNAMIC, 0.0, 0.5, 0.5, 0.5);
        final long sensor = arena.box(BodyType.STATIC, 3.0, 0.5, 0.5, 0.5);
        final long solid = arena.box(BodyType.STATIC, 6.0, 0.5, 0.5, 0.5);
        final long trigger = arena.box(BodyType.STATIC, 9.0, 0.5, 0.5, 0.5);
        final long none = arena.box(BodyType.STATIC, 12.0, 0.5, 0.5, 0.5);
        final long round = arena.create(15.0, 0.5);
        arena.bodies.add(round).setShape(new Circle(0.0, 0.0, 0.5));
        arena.world.flush();
        arena.body(sensor).setSensor(true);
        arena.collidables.add(solid).setRole(CollisionRole.SOLID);
        final Collidable triggered = arena.collidables.add(trigger);
        triggered.setRole(CollisionRole.PLATFORM);
        triggered.setTrigger(true);
        arena.collidables.add(none);
        arena.body(plain).setLayer(4);
        arena.body(plain).setMask(6);

        arena.run(120);

        final SolidBodies seen = arena.collision.getSolidBodies();
        assertEquals(4, seen.getSolidCount());
        assertEquals(plain, seen.getSolidId(0));
        assertEquals(trigger, seen.getSolidId(1));
        assertEquals(none, seen.getSolidId(2));
        assertEquals(round, seen.getSolidId(3));
        assertEquals(4, seen.getSolidLayer(0));
        assertEquals(6, seen.getSolidMask(0));
        final Box previous = new Box(0.0, 0.0, 1.0, 1.0);
        final Box current = new Box(0.0, 0.0, 1.0, 1.0);
        seen.getSolidBoxes(3, previous, current);
        assertEquals(15.0, current.getX(), 1e-9);
        assertEquals(1.0, current.getWidth(), 1e-9);
        assertEquals(current.getY(), previous.getY());
        seen.getSolidBoxes(0, previous, current);
        assertEquals(1.0, current.getHeight(), 1e-9);
        assertEquals(current.getX(), previous.getX());
    }

    /**
     * The movers see the outline of a polygon body, its corners turned with it, counterclockwise, held by its box and
     * the same at the start and at the end of the step while it is still; a circle has no outline (ADR-0307).
     */
    @Test
    void testOutlinesGivenToMovers()
    {
        final Arena arena = new Arena();
        final long turned = arena.box(BodyType.STATIC, 0.0, 0.5, 0.5, 0.5);
        final long round = arena.create(4.0, 0.5);
        arena.bodies.add(round).setShape(new Circle(0.0, 0.0, 0.5));
        arena.world.flush();
        arena.body(turned).setAngle(45.0);

        arena.run(2);

        final SolidBodies seen = arena.collision.getSolidBodies();
        assertEquals(turned, seen.getSolidId(0));
        final double[] previous = new double[2 * SolidBodies.MAX_CORNERS];
        final double[] current = new double[2 * SolidBodies.MAX_CORNERS];
        assertEquals(0, seen.getSolidOutline(1, previous, current));
        assertEquals(4, seen.getSolidOutline(0, previous, current));
        final Box box = new Box(0.0, 0.0, 1.0, 1.0);
        seen.getSolidBoxes(0, box, box);
        final double corner = Math.sqrt(0.5);
        double area = 0.0;
        for (int i = 0; i < 4; i++)
        {
            final int next = (i + 1) % 4;
            assertEquals(previous[2 * i], current[2 * i]);
            assertEquals(previous[2 * i + 1], current[2 * i + 1]);
            assertEquals(corner, Math.hypot(current[2 * i], current[2 * i + 1] - 0.5), 1e-9);
            assertTrue(current[2 * i] >= box.getMinX() - 1e-9 && current[2 * i] <= box.getMaxX() + 1e-9);
            area += current[2 * i] * current[2 * next + 1] - current[2 * next] * current[2 * i + 1];
        }
        assertEquals(2.0, area, 1e-9);
    }

    /**
     * A push on a body that is not dynamic, or whose rigid body was removed, does nothing and does not give way; a
     * body already moving away faster than the mover gives way without impulse; a body moving away slower than the
     * sleep speed does not give way.
     */
    @Test
    void testPushOfBodies()
    {
        final Arena arena = new Arena();
        final long crate = arena.box(BodyType.DYNAMIC, 0.0, 0.5, 0.5, 0.5);
        final long wall = arena.box(BodyType.STATIC, 3.0, 0.5, 0.5, 0.5);
        final long hero = arena.character(-2.0, 0.0);
        arena.run(30);
        final SolidBodies seen = arena.collision.getSolidBodies();
        assertEquals(wall, seen.getSolidId(1));

        assertFalse(seen.push(1, hero, 2.0, 2.5, 0.5));
        arena.body(crate).setVelocity(-5.0, 0.0);
        assertTrue(seen.push(0, hero, -2.0, 0.5, 0.5));
        assertEquals(-5.0, arena.body(crate).getVelocityX());
        arena.body(crate).setVelocity(arena.dynamics.getSettings().getSleepSpeed() * 0.5, 0.0);
        arena.body(crate).setAngularVelocity(0.0);
        assertFalse(seen.push(0, hero, 2.0, -0.5, 0.5));
        arena.body(crate).setVelocity(0.0, 0.0);
        arena.body(crate).setAngularVelocity(0.0);
        assertFalse(seen.push(0, hero, 2.0, -0.5, 0.5));

        arena.bodies.remove(crate);
        arena.world.flush();
        assertFalse(seen.push(0, hero, 2.0, -0.5, 0.5));
    }

    /**
     * The solid and platform objects of positive size, not triggers, without rigid body, are kinematic boxes of their
     * collidable box for the bodies, following a change of size; the others are not, and the layers and masks filter
     * their contacts.
     */
    @Test
    void testObjectsAsBoxes()
    {
        final Arena arena = new Arena();
        final long growing = arena.solid(CollisionRole.SOLID, 0.0, 3.0, 1.0, 0.5);
        final long trigger = arena.solid(CollisionRole.SOLID, 4.0, 3.0, 4.0, 0.5);
        final long flat = arena.solid(CollisionRole.SOLID, 8.0, 3.0, 4.0, 0.0);
        arena.solid(CollisionRole.PUSHABLE, 12.0, 3.0, 4.0, 0.5);
        final long masked = arena.solid(CollisionRole.SOLID, 16.0, 3.0, 4.0, 0.5);
        final long[] falling = new long[5];
        for (int i = 0; i < falling.length; i++)
        {
            falling[i] = arena.box(BodyType.DYNAMIC, 1.5 + 4.0 * i, 5.0, 0.25, 0.25);
        }
        arena.world.flush();
        arena.collidables.get(trigger).setTrigger(true);
        arena.collidables.get(masked).setLayer(2);
        arena.body(falling[4]).setMask(1);
        arena.collidables.get(growing).setSize(4.0, 0.5);
        assertEquals(0.0, arena.collidables.get(flat).getHeight());

        arena.run(120);

        assertEquals(3.5, arena.at(falling[0]).getY(), REST);
        for (int i = 1; i < falling.length; i++)
        {
            assertEquals(0.25, arena.at(falling[i]).getY(), REST, "Body " + i);
        }
    }
}
