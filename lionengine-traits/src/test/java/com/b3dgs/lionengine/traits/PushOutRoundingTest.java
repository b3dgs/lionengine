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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.ComposedTiles;
import com.b3dgs.lionengine.physics.SideListQuery;
import com.b3dgs.lionengine.physics.SidedBox;
import com.b3dgs.lionengine.physics.TileSides;

/**
 * Regression tests of the rounding of the push-out of {@link CollisionSystem} on X: an object placed on a floor or
 * under a ceiling by a sum that rounds one unit in the last place into it does not take it for a wall at its first
 * horizontal move, while a wall it meets by more than the tolerance still stops it (REQ-STD-010, ADR-0476).
 */
final class PushOutRoundingTest
{
    /** Gravity, in meters per second squared. */
    private static final double GRAVITY = -9.81;
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** The horizontal speed, in meters per second. */
    private static final double SPEED = 3.0;
    /** The start of the objects on X, in meters. */
    private static final double START = 4.5;
    /** The top of the floor, in meters. */
    private static final double FLOOR = 1.0;
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** Width of the objects, in meters. */
    private static final double WIDTH = 0.5;
    /** Tolerance of a position. */
    private static final double EPSILON = 1.0E-9;

    /** The world. */
    private final World world = new World();
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The movables. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The gravities. */
    private final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
    /** The collidables. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The jumpables. */
    private final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
    /** The collision. */
    private final CollisionSystem collision = new CollisionSystem(world);

    /**
     * Creates the test: capture, gravity, movement, collision.
     */
    PushOutRoundingTest()
    {
        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(new GravitySystem(world));
        world.addSystem(new MovementSystem(world));
        world.addSystem(collision);
    }

    /**
     * Creates an object at a place, flushed.
     *
     * @param x The center X, in meters.
     * @param y The center Y, in meters.
     * @param width The width, in meters.
     * @param height The height, in meters.
     * @param role The role.
     * @return The object.
     */
    private long object(double x, double y, double width, double height, CollisionRole role)
    {
        final long id = world.create();
        transformables.add(id).place(x, y);
        movables.add(id);
        final Collidable collidable = collidables.add(id);
        collidable.setSize(width, height);
        collidable.setRole(role);
        jumpables.add(id);
        world.flush();
        return id;
    }

    /**
     * Creates an object walking on a floor at {@link #FLOOR}, placed by the sum of its top and of half the height, and
     * checks that its bottom is rounded under it.
     *
     * @param height The height, in meters.
     * @param velocity The horizontal velocity, in meters per second.
     * @return The object, pulled down.
     */
    private long walker(double height, double velocity)
    {
        final double y = FLOOR + height * HALF;
        assertTrue(y - height * HALF < FLOOR, "The case must round under the floor");
        final long id = object(START, y, WIDTH, height, CollisionRole.NONE);
        movables.get(id).setVelocity(velocity, 0.0);
        gravities.add(id).setAcceleration(GRAVITY);
        world.flush();
        return id;
    }

    /**
     * Checks that an object walks from its first step, on the floor.
     *
     * @param id The object.
     * @param height Its height, in meters.
     * @param velocity Its horizontal velocity, in meters per second.
     */
    private void assertWalks(long id, double height, double velocity)
    {
        world.update(STEP);

        assertEquals(START + velocity * STEP, transformables.get(id).getX(), EPSILON);
        assertEquals(velocity, movables.get(id).getVelocityX());
        assertEquals(FLOOR + height * HALF, transformables.get(id).getY(), EPSILON);
        assertTrue(jumpables.get(id).isGrounded());
    }

    /**
     * An object placed on a floor of solid tiles walks both ways.
     *
     * @param height The height, in meters.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        1.3, 1.8
    })
    void testTiles(double height)
    {
        collision.setTiles(new TileGrid(16, 4).fill(0, 0, 16, 1));

        assertWalks(walker(height, SPEED), height, SPEED);
        assertWalks(walker(height, -SPEED), height, -SPEED);
    }

    /**
     * A swept object placed on a floor of solid tiles walks too.
     */
    @Test
    void testSwept()
    {
        collision.setTiles(new TileGrid(16, 4).fill(0, 0, 16, 1));
        final long id = walker(1.8, SPEED);
        collidables.get(id).setSwept(true);

        assertWalks(id, 1.8, SPEED);
    }

    /**
     * An object placed on a floor of cells whose left and top sides are solid does not meet the left side of the next
     * cell.
     */
    @Test
    void testSides()
    {
        final int sides = TileSides.LEFT | TileSides.TOP;
        final SideListQuery cells = new SideListQuery(new SidedBox(4.5, HALF, 1.0, 1.0, sides),
                                                      new SidedBox(5.5, HALF, 1.0, 1.0, sides));
        collision.setTiles(new ComposedTiles(null, null, null, cells));
        final double height = 1.8;
        final double velocity = 20.0;
        final long id = walker(height, velocity);

        world.update(STEP);

        assertEquals(START + velocity * STEP, transformables.get(id).getX(), EPSILON);
        assertEquals(velocity, movables.get(id).getVelocityX());
    }

    /**
     * An object placed on a solid object, and one placed on a crate, walk on them.
     *
     * @param role The role of the object under them.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "SOLID", "PUSHABLE"
    })
    void testObjects(String role)
    {
        object(START, FLOOR - HALF, 4.0, 1.0, CollisionRole.valueOf(role));

        assertWalks(walker(1.8, SPEED), 1.8, SPEED);
    }

    /**
     * An object placed under a ceiling of tiles, its top rounded into it, moves along it.
     */
    @Test
    void testCeiling()
    {
        final double ceiling = 2.0;
        final double height = 1.1;
        final double y = ceiling - height * HALF + Math.ulp(ceiling);
        assertTrue(y + height * HALF > ceiling, "The case must round over the ceiling");
        collision.setTiles(new TileGrid(16, 4).fill(0, 2, 16, 1));
        final long id = object(START, y, WIDTH, height, CollisionRole.NONE);
        movables.get(id).setVelocity(SPEED, 0.0);

        world.update(STEP);

        assertEquals(START + SPEED * STEP, transformables.get(id).getX(), EPSILON);
        assertEquals(SPEED, movables.get(id).getVelocityX());
    }

    /**
     * A crate placed on a floor, its bottom rounded under it and nothing pulling it down, is pushed along it.
     */
    @Test
    void testPushedCrate()
    {
        final double height = 1.8;
        final double y = FLOOR + height * HALF;
        assertTrue(y - height * HALF < FLOOR, "The case must round under the floor");
        collision.setTiles(new TileGrid(16, 4).fill(0, 0, 16, 1));
        final long crate = object(START, y, 1.0, height, CollisionRole.PUSHABLE);
        final long pusher = object(START - 1.0, FLOOR + HALF, 1.0, 1.0, CollisionRole.NONE);
        movables.get(pusher).setVelocity(SPEED, 0.0);

        world.update(STEP);

        assertEquals(START + SPEED * STEP, transformables.get(crate).getX(), EPSILON);
        assertEquals(START - 1.0 + SPEED * STEP, transformables.get(pusher).getX(), EPSILON);
    }

    /**
     * An object placed on a floor, its bottom rounded under it and nothing pulling it down, is pushed along it by a
     * moving wall, not crushed between them.
     */
    @Test
    void testNotCrushed()
    {
        final double height = 1.8;
        final double y = FLOOR + height * HALF;
        assertTrue(y - height * HALF < FLOOR, "The case must round under the floor");
        final List<Long> crushed = new ArrayList<>();
        collision.setTiles(new TileGrid(16, 4).fill(0, 0, 16, 1));
        collision.addSolidContactListener(new SolidContactListener()
        {
            @Override
            public void onSolidContact(long object, long solid, MoverSide side)
            {
                assertEquals(MoverSide.LEFT, side);
            }

            @Override
            public void onCrushed(long object, long solid)
            {
                crushed.add(Long.valueOf(object));
            }
        });
        final long wall = object(START - 1.0, FLOOR + 1.0, 1.0, 1.0, CollisionRole.SOLID);
        final long id = object(START, y, 1.0, height, CollisionRole.NONE);
        movables.get(wall).setVelocity(SPEED, 0.0);

        world.update(STEP);

        assertEquals(START + SPEED * STEP, transformables.get(id).getX(), EPSILON);
        assertEquals(List.of(), crushed);
    }

    /**
     * An object whose bottom is under the top of a floor by more than the tolerance is still stopped by it, and one
     * that walks into a wall is too.
     */
    @Test
    void testStopped()
    {
        collision.setTiles(new TileGrid(16, 4).fill(6, 0, 10, 1));
        final double y = FLOOR + HALF - 2.0 * SolidPass.TOLERANCE;
        final long id = object(6.0 - WIDTH * HALF, y, WIDTH, 1.0, CollisionRole.NONE);
        movables.get(id).setVelocity(SPEED, 0.0);

        world.update(STEP);

        assertEquals(6.0 - WIDTH * HALF, transformables.get(id).getX());
        assertEquals(0.0, movables.get(id).getVelocityX());
    }
}
