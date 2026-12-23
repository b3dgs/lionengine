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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.ComposedTiles;
import com.b3dgs.lionengine.physics.SideListQuery;
import com.b3dgs.lionengine.physics.SidedBox;
import com.b3dgs.lionengine.physics.TileShapes;
import com.b3dgs.lionengine.physics.TileSides;

/**
 * Regression tests of the rounding of the push-out of {@link CollisionSystem}, for the objects placed by a sum that
 * rounds one unit in the last place into a shape: on X, an object placed on a floor or under a ceiling does not take it
 * for a wall at its first horizontal move; on Y, one placed against a wall does not take it for a floor nor a ceiling
 * when it falls or rises, and one placed on a one-way platform or on a sided top lands on it. A shape entered by more
 * than the tolerance is met as before (REQ-STD-010, REQ-MAP-009, REQ-MAP-021, ADR-0476, ADR-0489).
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
    /** The right side of the wall on the left of the objects, in meters. */
    private static final double WALL = 4.0;
    /** The height of the walls, in cells. */
    private static final int WALL_HEIGHT = 4;
    /** A width whose half, added to the side of a wall, rounds into it. */
    private static final double NARROW = 0.7;
    /** The start of the objects on Y along a wall, in meters. */
    private static final double MIDDLE = 3.4;
    /** A height whose half, added to the top of a floor, rounds under it. */
    private static final double TALL = 1.8;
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

    /**
     * Creates an object against the right side of a wall at {@link #WALL}, placed by the sum of this side and of half
     * the width, and checks that its left is rounded into the wall.
     *
     * @param velocity The vertical velocity, in meters per second.
     * @return The object, nothing pulling it.
     */
    private long beside(double velocity)
    {
        final double x = WALL + NARROW * HALF;
        assertTrue(x - NARROW * HALF < WALL, "The case must round into the wall");
        final long id = object(x, MIDDLE, NARROW, 1.0, CollisionRole.NONE);
        movables.get(id).setVelocity(0.0, velocity);
        return id;
    }

    /**
     * Checks that an object against a wall moves along it for its first steps, touching neither a floor nor a ceiling.
     *
     * @param id The object.
     * @param velocity Its vertical velocity, in meters per second.
     */
    private void assertPasses(long id, double velocity)
    {
        final double x = transformables.get(id).getX();
        for (int i = 1; i <= 10; i++)
        {
            world.update(STEP);

            assertEquals(MIDDLE + i * velocity * STEP, transformables.get(id).getY(), EPSILON);
            assertEquals(velocity, movables.get(id).getVelocityY());
            assertFalse(jumpables.get(id).isGrounded());
        }
        assertEquals(x, transformables.get(id).getX());
    }

    /**
     * Returns the solid cells of a wall whose right side is at {@link #WALL}.
     *
     * @return The wall.
     */
    private static TileGrid wall()
    {
        return new TileGrid(16, 8).fill(3, 0, 1, WALL_HEIGHT);
    }

    /**
     * An object placed against a wall of solid tiles falls and rises along it: it is neither put on top of the wall nor
     * under it.
     *
     * @param velocity The vertical velocity, in meters per second.
     * @param swept {@code true} for a swept object.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-3.0, false", "3.0, false", "-3.0, true", "3.0, true"
    })
    void testAlongTiles(double velocity, boolean swept)
    {
        collision.setTiles(wall());
        final long id = beside(velocity);
        collidables.get(id).setSwept(swept);

        assertPasses(id, velocity);
    }

    /**
     * An object placed against a wall on its right, its right rounded into it, falls along it.
     */
    @Test
    void testAlongRightWall()
    {
        final double side = 3.0;
        final double x = side - WIDTH * HALF + Math.ulp(side);
        assertTrue(x + WIDTH * HALF > side, "The case must round into the wall");
        collision.setTiles(wall());
        final long id = object(x, MIDDLE, WIDTH, 1.0, CollisionRole.NONE);
        movables.get(id).setVelocity(0.0, -SPEED);

        assertPasses(id, -SPEED);
    }

    /**
     * An object placed against the side of a solid object, a crate or a platform object, over its top, falls along it.
     *
     * @param role The role of the object beside it.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "SOLID", "PUSHABLE", "PLATFORM"
    })
    void testAlongObjects(String role)
    {
        final double height = 2.8;
        object(WALL - 1.0, height * HALF, 2.0, height, CollisionRole.valueOf(role));

        assertPasses(beside(-SPEED), -SPEED);
    }

    /**
     * An object placed over the end of a one-way platform falls along it.
     */
    @Test
    void testAlongPlatform()
    {
        collision.setTiles(new ComposedTiles(null, new TileGrid(16, 8).fill(3, 0, 1, 2)));
        final double velocity = -10.0;

        assertPasses(beside(velocity), velocity);
    }

    /**
     * An object placed against a wall of sided cells falls along it: it does not land on the top of the next cell.
     */
    @Test
    void testAlongSides()
    {
        final int sides = TileSides.RIGHT | TileSides.TOP;
        final SideListQuery cells = new SideListQuery(new SidedBox(3.5, 1.5, 1.0, 1.0, sides),
                                                      new SidedBox(3.5, 2.5, 1.0, 1.0, sides),
                                                      new SidedBox(3.5, 3.5, 1.0, 1.0, sides));
        collision.setTiles(new ComposedTiles(null, null, null, cells));
        final double velocity = -10.0;

        assertPasses(beside(velocity), velocity);
    }

    /**
     * An object placed against a wall and standing on a lift that goes down follows it along the wall, not crushed
     * by it.
     */
    @Test
    void testLoweredAlongWall()
    {
        final List<Long> crushed = new ArrayList<>();
        collision.setTiles(wall());
        collision.addSolidContactListener(new SolidContactListener()
        {
            @Override
            public void onSolidContact(long object, long solid, MoverSide side)
            {
                assertEquals(MoverSide.FLOOR, side);
            }

            @Override
            public void onCrushed(long object, long solid)
            {
                crushed.add(Long.valueOf(object));
            }
        });
        final double half = NARROW * HALF;
        final long lift = object(WALL + half, WALL_HEIGHT - HALF, HALF, 1.0, CollisionRole.SOLID);
        final long id = object(WALL + half, WALL_HEIGHT + HALF, NARROW, 1.0, CollisionRole.NONE);
        gravities.add(id).setAcceleration(GRAVITY);
        world.flush();
        movables.get(lift).setVelocity(0.0, -SPEED);

        for (int i = 1; i <= 10; i++)
        {
            world.update(STEP);

            assertEquals(WALL_HEIGHT + HALF - i * SPEED * STEP, transformables.get(id).getY(), EPSILON);
        }
        assertEquals(List.of(), crushed);
    }

    /**
     * An object deeper in a wall than the tolerance is still put on top of it when it falls, and one over the end of a
     * floor by more than the tolerance still lands on it.
     */
    @Test
    void testDeeperThanColumns()
    {
        collision.setTiles(wall());
        final double x = WALL + WIDTH * HALF - 2.0 * SolidPass.TOLERANCE;
        final long inside = object(x, MIDDLE, WIDTH, 1.0, CollisionRole.NONE);
        final long over = object(x, WALL_HEIGHT + HALF, WIDTH, 1.0, CollisionRole.NONE);
        movables.get(inside).setVelocity(0.0, -SPEED);
        movables.get(over).setVelocity(0.0, -SPEED);

        world.update(STEP);

        assertEquals(WALL_HEIGHT + HALF, transformables.get(inside).getY(), EPSILON);
        assertEquals(WALL_HEIGHT + HALF, transformables.get(over).getY(), EPSILON);
        assertTrue(jumpables.get(inside).isGrounded());
        assertTrue(jumpables.get(over).isGrounded());
    }

    /**
     * Returns floors whose top is at {@link #FLOOR}.
     *
     * @param kind The kind: {@code "platform"}, {@code "side"}, or {@code "object"} for a platform object, created.
     * @return The tiles, empty for an object.
     */
    private TileShapes floors(String kind)
    {
        return switch (kind)
        {
            case "platform" -> new ComposedTiles(null, new TileGrid(16, 4).fill(0, 0, 16, 1));
            case "side" -> new ComposedTiles(null, null, null, new SideListQuery(new SidedBox(START,
                                                                                              HALF,
                                                                                              4.0,
                                                                                              1.0,
                                                                                              TileSides.TOP)));
            default ->
            {
                object(START, FLOOR - HALF, 4.0, 1.0, CollisionRole.PLATFORM);
                yield new ComposedTiles(null, null);
            }
        };
    }

    /**
     * An object placed on a one-way platform, a sided top or a platform object stays on it and walks, swept or not.
     *
     * @param kind The kind of floor.
     * @param swept {@code true} for a swept object.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "platform, false", "platform, true", "side, false", "side, true", "object, false", "object, true"
    })
    void testOneWay(String kind, boolean swept)
    {
        collision.setTiles(floors(kind));
        final long id = walker(TALL, SPEED);
        collidables.get(id).setSwept(swept);

        assertWalks(id, TALL, SPEED);
    }

    /**
     * An object under the top of a one-way platform, a sided top or a platform object by less than the tolerance lands
     * on it, and the contact is reported; by more than the tolerance, it falls through it.
     *
     * @param kind The kind of floor.
     * @param swept {@code true} for a swept object.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "platform, false", "platform, true", "side, false", "side, true", "object, false", "object, true"
    })
    void testOneWayTolerance(String kind, boolean swept)
    {
        collision.setTiles(floors(kind));
        final List<Long> landed = new ArrayList<>();
        collision.addTileContactListener((id, side, shape) -> landed.add(Long.valueOf(id)));
        final double y = FLOOR + HALF;
        final double deep = y - 2.0 * SolidPass.TOLERANCE;
        final long above = object(START - 1.0, y - SolidPass.TOLERANCE * HALF, WIDTH, 1.0, CollisionRole.NONE);
        final long under = object(START + 1.0, deep, WIDTH, 1.0, CollisionRole.NONE);
        collidables.get(above).setSwept(swept);
        collidables.get(under).setSwept(swept);
        movables.get(above).setVelocity(0.0, -SPEED);
        movables.get(under).setVelocity(0.0, -SPEED);

        world.update(STEP);

        assertEquals(y, transformables.get(above).getY(), EPSILON);
        assertEquals(0.0, movables.get(above).getVelocityY());
        assertTrue(jumpables.get(above).isGrounded());
        assertEquals(deep - SPEED * STEP, transformables.get(under).getY(), EPSILON);
        assertFalse(jumpables.get(under).isGrounded());
        assertEquals("object".equals(kind) ? List.of() : List.of(Long.valueOf(above)), landed);
    }

    /**
     * A swept object placed on a one-way platform does not cross it, however fast it falls.
     */
    @Test
    void testSweptFastOnPlatform()
    {
        collision.setTiles(floors("platform"));
        final double y = FLOOR + TALL * HALF;
        final long id = object(START, y, WIDTH, TALL, CollisionRole.NONE);
        collidables.get(id).setSwept(true);
        movables.get(id).setVelocity(SPEED, -600.0);

        world.update(STEP);

        assertEquals(y, transformables.get(id).getY(), EPSILON);
        assertEquals(START + SPEED * STEP, transformables.get(id).getX(), EPSILON);
        assertTrue(jumpables.get(id).isGrounded());
    }
}
