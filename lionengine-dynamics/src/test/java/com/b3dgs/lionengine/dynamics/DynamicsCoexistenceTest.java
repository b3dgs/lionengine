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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.traits.CollisionRole;
import com.b3dgs.lionengine.traits.Projectile;
import com.b3dgs.lionengine.traits.ProjectileSystem;

/**
 * Tests of the coexistence of the rigid bodies with the kinematic collision (REQ-DYN-005, ADR-0221, ADR-0257): a
 * character stands on a body, pushes a crate within the push force, is stopped by a heavy, static or kinematic body,
 * rides a solid object with a body on it and stays on a body that topples; bodies land on a one-way platform object.
 */
final class DynamicsCoexistenceTest
{
    /** Tolerance of a resting position, in meters: the slop of the solver. */
    private static final double REST = 0.01;
    /** Tolerance of a computed value. */
    private static final double EPSILON = 1e-9;
    /** Speed of a walking character, in meters per second. */
    private static final double WALK = 2.0;
    /** Half the width of a character, in meters. */
    private static final double CHARACTER_HALF = 0.25;

    /**
     * A character falling on a box stands on its top, grounded.
     */
    @Test
    void testStandOnBox()
    {
        final Arena arena = new Arena();
        final long crate = arena.box(BodyType.DYNAMIC, 0.0, 0.5, 0.5, 0.5);
        final long hero = arena.character(0.0, 2.0);

        arena.run(60);

        assertEquals(arena.at(crate).getY() + 0.5, arena.at(hero).getY(), REST);
        assertTrue(arena.jumpables.get(hero).isGrounded());
        assertEquals(0.0, arena.movable(hero).getVelocityY());
        assertEquals(0.5, arena.at(crate).getY(), REST);
    }

    /**
     * A character walking into a light crate pushes it at nearly its speed and keeps its own.
     */
    @Test
    void testPushLightCrate()
    {
        final Arena arena = new Arena();
        final long crate = arena.box(BodyType.DYNAMIC, 2.0, 0.5, 0.5, 0.5);
        final long hero = arena.character(0.0, 0.0);

        arena.walk(120, hero, WALK);

        assertEquals(WALK, arena.movable(hero).getVelocityX());
        assertTrue(arena.at(crate).getX() > 3.5, () -> "Crate at " + arena.at(crate).getX());
        assertTrue(arena.body(crate).getVelocityX() > 1.5, () -> "Crate speed " + arena.body(crate).getVelocityX());
        assertTrue(arena.at(hero).getX() + CHARACTER_HALF <= arena.body(crate).getConvexShape().getMinX() + EPSILON);
        assertTrue(arena.jumpables.get(hero).isGrounded());
    }

    /**
     * A crate too heavy for the push force does not give way: the character is stopped at its side, its velocity set
     * to zero at each step once there, and the crate barely moves.
     */
    @Test
    void testHeavyBodyStopsMover()
    {
        final Arena arena = new Arena();
        final long crate = arena.box(BodyType.DYNAMIC, 2.0, 0.5, 0.5, 0.5);
        arena.world.flush();
        arena.body(crate).setDensity(300.0);
        final long hero = arena.character(0.0, 0.0);

        arena.walk(60, hero, WALK);
        int moving = 0;
        for (int i = 0; i < 60; i++)
        {
            arena.walk(1, hero, WALK);
            moving += Double.compare(arena.movable(hero).getVelocityX(), 0.0) == 0 ? 0 : 1;
        }

        assertEquals(0, moving, "Steps where the character moved against the crate");
        assertEquals(1.5 - CHARACTER_HALF, arena.at(hero).getX(), 1e-3);
        assertEquals(2.0, arena.at(crate).getX(), 1e-3);
    }

    /**
     * Static and kinematic bodies are not pushed and stop the character.
     */
    @Test
    void testStaticAndKinematicStopMover()
    {
        for (final BodyType type : new BodyType[]
        {
            BodyType.STATIC, BodyType.KINEMATIC
        })
        {
            final Arena arena = new Arena();
            final long wall = arena.box(type, 2.0, 0.5, 0.5, 0.5);
            final long hero = arena.character(0.0, 0.0);

            arena.walk(60, hero, WALK);

            assertEquals(1.5 - CHARACTER_HALF, arena.at(hero).getX(), EPSILON);
            assertEquals(0.0, arena.movable(hero).getVelocityX());
            assertEquals(2.0, arena.at(wall).getX());
            assertEquals(0.0, arena.body(wall).getVelocityX());
        }
    }

    /**
     * The push gives a frictionless crate of 1 kg at most the push force times the step each step, until the crate
     * moves at the speed of the character; a push force above what the crate needs brings it to that speed at once.
     */
    @Test
    void testPushBoundedByForce()
    {
        final double force = 10.0;
        final Arena arena = new Arena();
        arena.dynamics.getSettings().setPushForce(force);
        final long crate = frictionless(arena);
        final long hero = arena.character(0.0, 0.0);
        walkToContact(arena, hero, crate);

        assertEquals(force * Arena.STEP, arena.body(crate).getVelocityX(), EPSILON);
        arena.walk(1, hero, WALK);
        assertEquals(2.0 * force * Arena.STEP, arena.body(crate).getVelocityX(), EPSILON);
        arena.walk(30, hero, WALK);
        assertEquals(WALK, arena.body(crate).getVelocityX(), EPSILON);
        assertEquals(WALK, arena.movable(hero).getVelocityX());

        final Arena strong = new Arena();
        final long other = frictionless(strong);
        final long walker = strong.character(0.0, 0.0);
        walkToContact(strong, walker, other);

        assertEquals(DynamicsSettings.DEFAULT_PUSH_FORCE, strong.dynamics.getSettings().getPushForce());
        assertEquals(WALK, strong.body(other).getVelocityX(), EPSILON);
    }

    /**
     * A solid object moving at 1 m/s carries a character exactly, and a crate by friction: the crate slides on it
     * until it moves at its speed, then keeps its place on it.
     */
    @Test
    void testRideSolidObject()
    {
        final Arena arena = new Arena();
        final long platform = arena.solid(CollisionRole.SOLID, 0.0, 3.0, 4.0, 0.5);
        final long crate = arena.box(BodyType.DYNAMIC, -1.0, 3.75, 0.5, 0.5);
        final long hero = arena.character(1.0, 3.25);
        arena.world.flush();
        arena.movable(platform).setVelocity(1.0, 0.0);

        arena.run(60);
        final double gap = arena.at(platform).getX() - arena.at(crate).getX();
        arena.run(60);

        final double x = arena.at(platform).getX();
        assertEquals(2.0, x, 1e-6);
        assertTrue(gap > 1.0 && gap < 1.1, () -> "Slid " + (gap - 1.0));
        assertEquals(gap, x - arena.at(crate).getX(), 1e-3);
        assertEquals(1.0, arena.body(crate).getVelocityX(), 1e-3);
        assertEquals(3.75, arena.at(crate).getY(), REST);
        assertEquals(x + 1.0, arena.at(hero).getX(), 1e-6);
        assertEquals(3.25, arena.at(hero).getY(), 1e-6);
        assertTrue(arena.jumpables.get(hero).isGrounded());
    }

    /**
     * A kinematic body moving at 1 m/s carries the character standing on it.
     */
    @Test
    void testRideKinematicBody()
    {
        final Arena arena = new Arena();
        final long lift = arena.box(BodyType.KINEMATIC, 0.0, 3.0, 2.0, 0.25);
        final long hero = arena.character(0.0, 3.25);
        arena.world.flush();
        arena.body(lift).setVelocity(1.0, 0.5);

        arena.run(60);

        assertEquals(1.0, arena.at(lift).getX(), 1e-6);
        assertEquals(1.0, arena.at(hero).getX(), 1e-6);
        assertEquals(arena.at(lift).getY() + 0.25, arena.at(hero).getY(), 1e-6);
        assertTrue(arena.jumpables.get(hero).isGrounded());
    }

    /**
     * A character landing on a tall box leaning at 25 degrees rides it as it topples, and stands on it lying down.
     */
    @Test
    void testStandOnToppledBox()
    {
        final Arena arena = new Arena();
        final double angle = Math.toRadians(25.0);
        final long crate = arena.box(BodyType.DYNAMIC, 0.0, Math.cos(angle) + 0.25 * Math.sin(angle), 0.25, 1.0);
        arena.world.flush();
        arena.body(crate).setAngle(-25.0);
        final long hero = arena.character(-0.1, 2.6);

        boolean landed = false;
        for (int i = 0; i < 60; i++)
        {
            arena.run(1);
            landed |= arena.jumpables.get(hero).isGrounded() && arena.at(hero).getY() > 1.0;
        }
        arena.run(120);

        assertTrue(landed, "Never stood on the leaning box");
        assertEquals(270.0, arena.body(crate).getAngle(), 1.0);
        assertEquals(arena.body(crate).getConvexShape().getMaxY(), arena.at(hero).getY(), REST);
        assertTrue(arena.at(hero).getY() > 0.4, () -> "Hero at " + arena.at(hero).getY());
        assertTrue(arena.jumpables.get(hero).isGrounded());
    }

    /**
     * A platform object is one-way for the bodies: a body rising through it passes, then lands on it like a body
     * falling from above.
     */
    @Test
    void testOneWayPlatformObject()
    {
        final Arena arena = new Arena();
        arena.solid(CollisionRole.PLATFORM, 0.0, 3.0, 4.0, 0.5);
        final long up = arena.box(BodyType.DYNAMIC, -1.0, 1.0, 0.25, 0.25);
        final long down = arena.box(BodyType.DYNAMIC, 1.0, 5.0, 0.25, 0.25);
        arena.world.flush();
        arena.body(up).setVelocity(0.0, 9.0);

        double highest = 0.0;
        for (int i = 0; i < 120; i++)
        {
            arena.run(1);
            highest = Math.max(highest, arena.at(up).getY());
        }

        assertTrue(highest > 4.5, "Stopped under the platform");
        assertEquals(3.5, arena.at(up).getY(), REST);
        assertEquals(3.5, arena.at(down).getY(), REST);
    }

    /**
     * The contacts of a body with a solid object are reported with the ID of the object; a trigger body is not solid
     * for the movers.
     */
    @Test
    void testObjectContactsAndTrigger()
    {
        final Arena arena = new Arena();
        final long platform = arena.solid(CollisionRole.SOLID, 0.0, 3.0, 4.0, 0.5);
        final long crate = arena.box(BodyType.DYNAMIC, 0.0, 4.0, 0.5, 0.5);
        final long trigger = arena.box(BodyType.STATIC, 2.0, 0.5, 0.5, 0.5);
        final long hero = arena.character(0.0, 0.0);
        final ContactRecorder recorder = new ContactRecorder();
        arena.dynamics.addContactListener(recorder);
        arena.world.flush();
        arena.body(trigger).setTrigger(true);

        arena.walk(90, hero, WALK);

        assertTrue(hasBegun(recorder, crate, platform), () -> "Events: " + recorder.events);
        assertTrue(arena.at(hero).getX() > 2.5, () -> "Hero at " + arena.at(hero).getX());
        assertEquals(WALK, arena.movable(hero).getVelocityX());
        assertEquals(3.75, arena.at(crate).getY(), REST);
    }

    /**
     * Tells whether a contact between an object and a body began, not on a tile.
     *
     * @param recorder The recorded events.
     * @param body The body.
     * @param object The object.
     * @return {@code true} if a begin event names both.
     */
    private static boolean hasBegun(ContactRecorder recorder, long body, long object)
    {
        for (final ContactRecorder.Event event : recorder.events)
        {
            final boolean pair = event.objectA() == body && event.objectB() == object
                                 || event.objectA() == object && event.objectB() == body;
            if (event.begin() && pair && !event.tile())
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Adds a crate of 1 kg that slides without friction and does not turn, at 2 m on the floor.
     *
     * @param arena The arena.
     * @return The crate ID.
     */
    private static long frictionless(Arena arena)
    {
        final long crate = arena.box(BodyType.DYNAMIC, 2.0, 0.5, 0.5, 0.5);
        arena.world.flush();
        arena.body(crate).setFriction(0.0);
        arena.body(crate).setFixedRotation(true);
        arena.run(30);
        return crate;
    }

    /**
     * Walks a character until the crate it walks into moves.
     *
     * @param arena The arena.
     * @param hero The character.
     * @param crate The crate.
     */
    private static void walkToContact(Arena arena, long hero, long crate)
    {
        for (int i = 0; i < 120 && arena.body(crate).getVelocityX() <= 0.0; i++)
        {
            arena.walk(1, hero, WALK);
        }
    }

    /**
     * A projectile, swept or not, stopped by a rigid body that has no {@link com.b3dgs.lionengine.traits.Collidable}
     * ends on it, though no pair is ever reported (ADR-0428, ADR-0463).
     *
     * @param swept {@code true} for a swept projectile.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testProjectileEndsOnBody(boolean swept)
    {
        final Arena arena = new Arena();
        final TraitStorage<Projectile> projectiles = arena.world.register(Projectile.TYPE);
        final ProjectileSystem system = new ProjectileSystem(arena.world);
        final List<Long> hits = new ArrayList<>();
        system.addProjectileListener((id, end, x, y, other, effect) -> hits.add(Long.valueOf(other)));
        arena.collision.addCollisionListener(system);
        arena.collision.addSolidContactListener(system);
        arena.collision.addTileContactListener(system);
        arena.world.addSystem(system);
        final long crate = arena.box(BodyType.DYNAMIC, 3.0, 0.5, 0.5, 0.5);
        final long shot = arena.create(0.0, 0.5);
        arena.movables.add(shot);
        arena.collidables.add(shot).setSize(0.1, 0.1);
        arena.collidables.getStaged(shot).setSwept(swept);
        projectiles.add(shot).setSpeed(10.0);
        arena.world.flush();
        system.fire(shot, 1.0, 0.0);

        arena.run(60);

        assertEquals(List.of(Long.valueOf(crate)), hits);
        assertFalse(arena.world.isAlive(shot));
    }
}
