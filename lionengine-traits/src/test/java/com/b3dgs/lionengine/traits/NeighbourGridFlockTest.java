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

import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.World;

/**
 * Test the neighbour grid in a world: seeded flocks of 200 and 1,000 objects crossing a room with pillars, steered by
 * {@link FlockSystem} once over the whole query, through a {@link NeighbourGrid} of one cell, and once through a grid
 * of many cells, give equal velocities, bit for bit, at every one of 600 steps, the objects leaving the rectangle of
 * the grid included (REQ-STD-021, ADR-0272, ADR-0279). {@link NeighbourGridTest} checks each behavior against a
 * reference walk of the whole query.
 */
final class NeighbourGridFlockTest
{
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Ten seconds of steps. */
    private static final int STEPS = 600;
    /** The radius of a pillar, in meters. */
    private static final double PILLAR_RADIUS = 0.6;
    /** The spacing of the pillars, in meters. */
    private static final double PILLAR_SPACING = 6.0;
    /** The width of the start area, from the left wall, in meters. */
    private static final double START_WIDTH = 16.0;

    /**
     * 200 objects in a room of 40 by 16 meters, the grid covering its left half only, so that the objects flying right
     * leave it for its border cells.
     */
    @Test
    void testSmallFlockOutsideTheGrid()
    {
        assertSameVelocities(200, 40.0, 16.0, new NeighbourGrid(0.0, 0.0, 20.0, 12.0, FlockSystem.NEIGHBOUR_RADIUS, 200));
    }

    /**
     * 1,000 objects in a room of 60 by 40 meters, the grid covering the room.
     */
    @Test
    void testLargeFlock()
    {
        assertSameVelocities(1000,
                             60.0,
                             40.0,
                             new NeighbourGrid(0.0, 0.0, 60.0, 40.0, FlockSystem.NEIGHBOUR_RADIUS, 1000));
    }

    /**
     * Steps two worlds of the same seeded flock, one over the whole query, one through the grid, and checks every
     * velocity at every step.
     *
     * @param objects The number of objects.
     * @param width The width of the room, in meters.
     * @param height The height of the room, in meters.
     * @param grid The grid of the second world.
     */
    private static void assertSameVelocities(int objects, double width, double height, NeighbourGrid grid)
    {
        final World whole = new World();
        final FlockScene wholeScene = new FlockScene(whole, FlockWalls.room(width, height));
        final long[] wholeIds = populate(wholeScene, objects, width, height);
        final World gridded = new World();
        final FlockScene gridScene = new FlockScene(gridded, FlockWalls.room(width, height), grid);
        final long[] gridIds = populate(gridScene, objects, width, height);

        for (int step = 0; step < STEPS; step++)
        {
            whole.update(STEP);
            gridded.update(STEP);
            for (int i = 0; i < objects; i++)
            {
                final Movable expected = wholeScene.getMovable(wholeIds[i]);
                final Movable movable = gridScene.getMovable(gridIds[i]);
                final int index = i;
                final int at = step;
                assertEquals(expected.getVelocityX(), movable.getVelocityX(), () -> "Object " + index + ", " + at);
                assertEquals(expected.getVelocityY(), movable.getVelocityY(), () -> "Object " + index + ", " + at);
            }
        }
        assertEquals(objects, grid.getCount());
    }

    /**
     * Adds the pillars and a seeded flock to a scene, then flushes its world.
     *
     * @param scene The scene.
     * @param objects The number of objects.
     * @param width The width of the room, in meters.
     * @param height The height of the room, in meters.
     * @return The ids of the objects of the flock.
     */
    private static long[] populate(FlockScene scene, int objects, double width, double height)
    {
        for (double x = START_WIDTH + PILLAR_SPACING; x < width - 3.0; x += PILLAR_SPACING)
        {
            for (double y = 3.0; y < height - 2.0; y += PILLAR_SPACING)
            {
                scene.addPillar(x, y, PILLAR_RADIUS);
            }
        }
        final SplittableRandom random = new SplittableRandom(objects);
        final long[] ids = new long[objects];
        for (int i = 0; i < objects; i++)
        {
            ids[i] = scene.add(random.nextDouble(1.0, START_WIDTH), random.nextDouble(1.0, height - 1.0));
        }
        scene.getWorld().flush();
        return ids;
    }
}
