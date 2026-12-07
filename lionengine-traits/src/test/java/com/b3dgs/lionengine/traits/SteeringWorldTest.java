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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.ecs.WorldConfig;

/**
 * Integration of {@link Steering} with {@link MovementSystem} in a world: objects steered by a game system come to
 * rest at their point, follow a path to its end, and wander the same way from the same seed (REQ-STD-019, ADR-0080,
 * ADR-0255).
 */
final class SteeringWorldTest
{
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps of ten seconds. */
    private static final int STEPS = 600;
    /** The maximum speed, in meters per second. */
    private static final double SPEED = 3.0;
    /** The maximum acceleration, in meters per second squared. */
    private static final double ACCELERATION = 6.0;
    /** The point of the arrival. */
    private static final double TARGET_X = 10.0;
    /** The point of the arrival. */
    private static final double TARGET_Y = 5.0;
    /** The path: an L of three points. */
    private static final double[] PATH =
    {
        2.0, 0.0, 6.0, 0.0, 6.0, 4.0
    };
    /** A seed of the world. */
    private static final long SEED = 7L;

    /**
     * Objects arriving at a point from three places come to rest within 0.01 m of it; the movement moves them, never
     * faster than their maximum speed.
     */
    @Test
    void testArrival()
    {
        final SteeringScene scene = new SteeringScene(new World(),
                                                      (steering, position) -> steering.arrive(TARGET_X,
                                                                                              TARGET_Y,
                                                                                              2.0,
                                                                                              1.0));
        final long[] ids =
        {
            scene.add(0.0, 0.0, SPEED, ACCELERATION),
            scene.add(20.0, 5.0, SPEED, ACCELERATION),
            scene.add(10.0, -3.0, SPEED, ACCELERATION)
        };
        scene.getWorld().flush();

        for (int step = 0; step < STEPS; step++)
        {
            scene.getWorld().update(STEP);
            for (final long id : ids)
            {
                final Movable movable = scene.getMovable(id);
                assertTrue(Math.hypot(movable.getVelocityX(), movable.getVelocityY()) <= SPEED + 1.0E-9);
            }
        }
        for (final long id : ids)
        {
            final Transformable transformable = scene.getTransformable(id);
            final Movable movable = scene.getMovable(id);
            assertTrue(Math.hypot(TARGET_X - transformable.getX(), TARGET_Y - transformable.getY()) < 0.01);
            assertTrue(Math.hypot(movable.getVelocityX(), movable.getVelocityY()) < 0.01);
        }
    }

    /**
     * An object following a path moves its index on to the last point and comes to rest at it.
     */
    @Test
    void testFollowPath()
    {
        final boolean[] reached = new boolean[1];
        final SteeringScene scene = new SteeringScene(new World(), (steering, position) ->
        {
            reached[0] = steering.follow(PATH, 3, 0.5, 1.5, 1.0);
        });
        final long id = scene.add(0.0, 0.0, SPEED, ACCELERATION);
        scene.getWorld().flush();

        for (int step = 0; step < STEPS; step++)
        {
            scene.getWorld().update(STEP);
        }

        assertTrue(reached[0]);
        assertEquals(2, scene.getSteerer(id).getPathIndex());
        final Transformable transformable = scene.getTransformable(id);
        assertTrue(Math.hypot(6.0 - transformable.getX(), 4.0 - transformable.getY()) < 0.01);
    }

    /**
     * Two worlds of the same seed, whose objects wander from the random source of their world, give the same
     * positions; another seed gives others.
     */
    @Test
    void testWanderDeterministic()
    {
        final Wanderers first = createWanderers(SEED);
        final Wanderers second = createWanderers(SEED);
        final Wanderers other = createWanderers(SEED + 1L);

        for (int step = 0; step < STEPS; step++)
        {
            first.scene().getWorld().update(STEP);
            second.scene().getWorld().update(STEP);
            other.scene().getWorld().update(STEP);
        }

        final Transformable a = first.scene().getTransformable(first.id());
        final Transformable b = second.scene().getTransformable(second.id());
        assertEquals(a.getX(), b.getX());
        assertEquals(a.getY(), b.getY());
        assertEquals(first.scene().getSteerer(first.id()).getWanderAngle(),
                     second.scene().getSteerer(second.id()).getWanderAngle());
        assertNotEquals(a.getX(), other.scene().getTransformable(other.id()).getX());
    }

    /**
     * Creates a world of two wanderers.
     *
     * @param seed The seed of the world.
     * @return The scene, flushed, and the id of its second wanderer.
     */
    private static Wanderers createWanderers(long seed)
    {
        final World world = new World(new WorldConfig(WorldConfig.DEFAULT_OBJECT_CAPACITY,
                                                       WorldConfig.DEFAULT_TRAIT_CAPACITY,
                                                       seed));
        final SteeringScene scene = new SteeringScene(world,
                                                      (steering, position) -> steering.wander(2.0,
                                                                                              1.0,
                                                                                              90.0,
                                                                                              world.getRandomSource(),
                                                                                              1.0));
        scene.add(0.0, 0.0, SPEED, ACCELERATION);
        final long id = scene.add(5.0, 5.0, SPEED, ACCELERATION);
        world.flush();
        return new Wanderers(scene, id);
    }

    /**
     * A scene of wanderers and the id of one of them.
     *
     * @param scene The scene.
     * @param id The id of the second wanderer.
     */
    private record Wanderers(SteeringScene scene, long id)
    {
        // Value type of the test.
    }
}
