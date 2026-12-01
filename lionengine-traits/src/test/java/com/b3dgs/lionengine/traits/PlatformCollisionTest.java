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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.ShapeQuery;

/**
 * Tests of the one-way platforms of {@link CollisionSystem}: landing from above at steps of 1/30, 1/60 and 1/120 s,
 * jumping through from below, walking through from the sides, an object under the top never lifted, the highest of a
 * platform and a solid tile, platforms without solid shapes, the accessors, and no allocation (REQ-STD-010,
 * REQ-MAP-009, ADR-0083, ADR-0130).
 */
final class PlatformCollisionTest
{
    /** Gravity, in meters per second squared. */
    private static final double GRAVITY = -9.81;
    /** The step of the single-rate tests, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Size of the object boxes, in meters. */
    private static final double SIZE = 0.5;
    /** Half of {@link #SIZE}. */
    private static final double HALF = SIZE / 2.0;
    /** Top of the floor, in meters. */
    private static final double FLOOR = 1.0;
    /** Top of the platform, in meters. */
    private static final double PLATFORM = 4.0;
    /** Bytes tolerated by the allocation measure. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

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
    /** The solid tiles: a floor of 16 tiles on row 0, a block at column 12 on row 4. */
    private final TileGrid solids = new TileGrid(16, 8).fill(0, 0, 16, 1).fill(12, 4, 1, 1);
    /** The platforms: columns 2 to 12 on row 3, the last one under the solid block. */
    private final TileGrid platforms = new TileGrid(16, 8).fill(2, 3, 11, 1);

    /**
     * Creates the test.
     */
    PlatformCollisionTest()
    {
        super();
    }

    /**
     * Adds the standard pipeline: capture, gravity, movement and collision with the solid tiles and the platforms.
     *
     * @param tiles The solid shapes, {@code null} for none.
     * @return The collision system.
     */
    private CollisionSystem pipeline(ShapeQuery tiles)
    {
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        final CollisionSystem collision = new CollisionSystem(world,
                                                              transformables,
                                                              collidables,
                                                              movables,
                                                              jumpables,
                                                              tiles);
        collision.setPlatformQuery(platforms);
        world.addSystem(collision, CollisionSystem.SLOT);
        return collision;
    }

    /**
     * Creates a falling jumper of {@link #SIZE}, flushed.
     *
     * @param x The center X, in meters.
     * @param y The center Y, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     * @return The object.
     */
    private long jumper(double x, double y, double velocityX, double velocityY)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        transformable.setSize(SIZE, SIZE);
        movables.add(id).setVelocity(velocityX, velocityY);
        gravities.add(id).setAcceleration(GRAVITY);
        collidables.add(id).setSize(SIZE, SIZE);
        jumpables.add(id);
        world.flush();
        return id;
    }

    /**
     * Runs steps.
     *
     * @param steps The steps.
     * @param stepSeconds The step, in seconds.
     */
    private void run(int steps, double stepSeconds)
    {
        for (int i = 0; i < steps; i++)
        {
            world.update(stepSeconds);
        }
    }

    /**
     * Returns the vertical position of an object.
     *
     * @param id The object.
     * @return The position, in meters.
     */
    private double y(long id)
    {
        return transformables.get(id).getY();
    }

    /**
     * An object falling onto a platform lands on its top, grounded, its vertical velocity zeroed, and stays on it, at
     * each step duration.
     *
     * @param updatesPerSecond The step rate.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testLand(int updatesPerSecond)
    {
        final double step = 1.0 / updatesPerSecond;
        pipeline(solids);
        final long id = jumper(5.5, 6.0, 0.0, 0.0);

        run(updatesPerSecond * 2, step);

        assertEquals(PLATFORM + HALF, y(id));
        assertEquals(0.0, movables.get(id).getVelocityY());
        assertTrue(jumpables.get(id).isGrounded());

        run(updatesPerSecond, step);

        assertEquals(PLATFORM + HALF, y(id));
        assertTrue(jumpables.get(id).isGrounded());
    }

    /**
     * An object jumping from the floor passes through the platform from below without being stopped or grounded, then
     * falls back onto its top.
     */
    @Test
    void testJumpThrough()
    {
        pipeline(solids);
        final long id = jumper(5.5, FLOOR + HALF, 0.0, 9.0);

        double highest = y(id);
        boolean groundedOnTheWay = false;
        while (movables.get(id).getVelocityY() > 0.0)
        {
            world.update(STEP);
            highest = Math.max(highest, y(id));
            groundedOnTheWay |= jumpables.get(id).isGrounded();
        }
        final double peak = highest;
        assertTrue(peak > PLATFORM + HALF, () -> "Highest: " + peak);
        assertFalse(groundedOnTheWay);

        run(120, STEP);

        assertEquals(PLATFORM + HALF, y(id));
        assertTrue(jumpables.get(id).isGrounded());
    }

    /**
     * An object rising into a platform and falling back before its bottom clears the top falls through it, never lifted
     * up onto it: only a box entirely above the top at the previous step lands.
     */
    @Test
    void testUnderTopFallsThrough()
    {
        pipeline(solids);
        final long id = jumper(5.5, FLOOR + HALF, 0.0, 6.5);

        run(120, STEP);

        assertEquals(FLOOR + HALF, y(id));
        assertTrue(jumpables.get(id).isGrounded());
    }

    /**
     * An object walking through a platform from the side, its box overlapping it, is neither stopped nor lifted.
     */
    @Test
    void testWalkThrough()
    {
        pipeline(solids);
        final long id = jumper(1.0, PLATFORM - 0.1, 3.0, 0.0);
        gravities.get(id).setAcceleration(0.0);

        run(60, STEP);

        assertEquals(4.0, transformables.get(id).getX(), 1e-9);
        assertEquals(PLATFORM - 0.1, y(id));
        assertEquals(3.0, movables.get(id).getVelocityX());
    }

    /**
     * An object walking on a platform at the edge of a solid block is stopped by the block, which is solid on X, and
     * stays on the platforms.
     */
    @Test
    void testPlatformBesideSolid()
    {
        pipeline(solids);
        final long id = jumper(10.0, PLATFORM + 1.0, 2.0, 0.0);

        run(120, STEP);

        assertEquals(PLATFORM + HALF, y(id));
        assertEquals(12.0 - HALF, transformables.get(id).getX());
        assertEquals(0.0, movables.get(id).getVelocityX());
        assertTrue(jumpables.get(id).isGrounded());
    }

    /**
     * Without solid shapes, the platforms alone land the objects; with neither, the objects fall and their grounded
     * flags are not written; the accessors give what was set.
     */
    @Test
    void testPlatformsAlone()
    {
        final CollisionSystem collision = pipeline(null);
        final long id = jumper(5.5, 6.0, 0.0, 0.0);

        run(120, STEP);

        assertEquals(PLATFORM + HALF, y(id));
        assertTrue(jumpables.get(id).isGrounded());
        assertSame(platforms, collision.getPlatformQuery());
        assertNull(collision.getShapeQuery());

        collision.setPlatformQuery(null);
        run(30, STEP);

        assertNull(collision.getPlatformQuery());
        assertTrue(y(id) < PLATFORM);
        assertTrue(jumpables.get(id).isGrounded());
    }

    /**
     * A system created without the tile storages refuses the platform query.
     */
    @Test
    void testWithoutTileStorages()
    {
        final CollisionSystem collision = new CollisionSystem(world, transformables, collidables);

        assertThrows(IllegalStateException.class, collision::getPlatformQuery);
        assertThrows(IllegalStateException.class, () -> collision.setPlatformQuery(platforms));
    }

    /**
     * Objects bouncing on the platforms, landing again and again, allocate nothing once warmed up.
     */
    @Test
    void testNoAllocation()
    {
        pipeline(solids);
        for (int i = 0; i < 16; i++)
        {
            jumper(2.5 + i * 0.5, 6.0 + i * 0.1, 0.0, 0.0);
        }
        final Query bouncing = world.createQuery(movables, jumpables);
        world.addSystem(stepSeconds -> bounce(bouncing), 4500);
        world.flush();
        run(600, STEP);

        final long allocated = AllocationMeasure.steadyState(() -> run(600, STEP), ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * Throws the grounded objects up again.
     *
     * @param bouncing The objects.
     */
    private void bounce(Query bouncing)
    {
        for (int i = 0; i < bouncing.getCount(); i++)
        {
            final long id = bouncing.getId(i);
            if (jumpables.get(id).isGrounded())
            {
                movables.get(id).setVelocity(0.0, 4.0);
            }
        }
    }
}
