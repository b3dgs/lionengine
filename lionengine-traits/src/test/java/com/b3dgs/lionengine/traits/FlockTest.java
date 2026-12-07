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

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;

/**
 * Test the flocking and the avoidance in a world, with {@link MovementSystem} and {@link CollisionSystem}: a flock
 * crossing a room with pillars never enters a pillar or a wall over ten seconds, and the same world and calls give the
 * same velocities (REQ-STD-020, ADR-0262).
 */
final class FlockTest
{
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Ten seconds of steps. */
    private static final int STEPS = 600;
    /** The width of the room, in meters. */
    private static final double WIDTH = 20.0;
    /** The height of the room, in meters. */
    private static final double HEIGHT = 10.0;
    /** The radius of a pillar, in meters. */
    private static final double PILLAR_RADIUS = 0.6;
    /** The pillars, {@code x, y} pairs, in meters. */
    private static final double[] PILLARS =
    {
        8.0, 3.0, 8.0, 7.0, 12.0, 5.0, 16.0, 3.0, 16.0, 7.0
    };
    /** The objects of the flock. */
    private static final int OBJECTS = 20;
    /** The columns of the flock at the start. */
    private static final int COLUMNS = 5;
    /** The horizontal spacing of the flock at the start, in meters. */
    private static final double SPACING_X = 0.7;
    /** The vertical spacing of the flock at the start, in meters. */
    private static final double SPACING_Y = 5.0 / 3.0;

    /**
     * The flock crosses the room: at every step no object is inside a pillar or overlaps a wall, and at the end every
     * object has passed the last pillars.
     */
    @Test
    void testRoom()
    {
        final World world = new World();
        final FlockWalls walls = FlockWalls.room(WIDTH, HEIGHT);
        final FlockScene scene = new FlockScene(world, walls);
        final long[] flock = populate(scene);
        final Box box = new Box();
        for (int step = 0; step < STEPS; step++)
        {
            world.update(STEP);
            for (final long id : flock)
            {
                final Transformable transformable = scene.getTransformable(id);
                box.set(transformable.getX(), transformable.getY(), FlockScene.SIZE, FlockScene.SIZE);
                assertFalse(walls.overlaps(box), () -> "In a wall: " + transformable.getX());
                assertOutsidePillars(transformable);
            }
        }
        for (final long id : flock)
        {
            assertTrue(scene.getTransformable(id).getX() > PILLARS[PILLARS.length - 2] + PILLAR_RADIUS);
        }
    }

    /**
     * Two worlds built and stepped the same way give the same positions and velocities, bit for bit.
     */
    @Test
    void testSameVelocities()
    {
        final World first = new World();
        final FlockScene one = new FlockScene(first, FlockWalls.room(WIDTH, HEIGHT));
        final long[] ones = populate(one);
        final World second = new World();
        final FlockScene other = new FlockScene(second, FlockWalls.room(WIDTH, HEIGHT));
        final long[] others = populate(other);
        for (int step = 0; step < STEPS / 2; step++)
        {
            first.update(STEP);
            second.update(STEP);
        }
        for (int i = 0; i < OBJECTS; i++)
        {
            final Movable movable = one.getMovable(ones[i]);
            final Movable same = other.getMovable(others[i]);
            assertEquals(movable.getVelocityX(), same.getVelocityX());
            assertEquals(movable.getVelocityY(), same.getVelocityY());
            assertEquals(one.getTransformable(ones[i]).getX(), other.getTransformable(others[i]).getX());
            assertEquals(one.getTransformable(ones[i]).getY(), other.getTransformable(others[i]).getY());
        }
    }

    /**
     * Adds the pillars and the flock to a scene, then flushes its world.
     *
     * @param scene The scene.
     * @return The ids of the objects of the flock.
     */
    private static long[] populate(FlockScene scene)
    {
        for (int i = 0; i < PILLARS.length; i += 2)
        {
            scene.addPillar(PILLARS[i], PILLARS[i + 1], PILLAR_RADIUS);
        }
        final long[] flock = scene.addGrid(OBJECTS, COLUMNS, 1.0, 2.5, SPACING_X, SPACING_Y);
        scene.getWorld().flush();
        return flock;
    }

    /**
     * Checks that the position of an object is outside every pillar.
     *
     * @param transformable The transformable of the object.
     */
    private static void assertOutsidePillars(Transformable transformable)
    {
        for (int i = 0; i < PILLARS.length; i += 2)
        {
            final double dx = transformable.getX() - PILLARS[i];
            final double dy = transformable.getY() - PILLARS[i + 1];
            assertTrue(dx * dx + dy * dy > PILLAR_RADIUS * PILLAR_RADIUS,
                       () -> "In a pillar: " + transformable.getX() + ", " + transformable.getY());
        }
    }
}
