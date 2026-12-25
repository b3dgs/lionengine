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

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.ComposedTiles;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.SlopeListQuery;

/**
 * Tests of {@link HangSystem} in a world of one meter per pixel, with cells of 16 m, a box of 8 by 48 m and steps of
 * 1 s: a rope that goes down a cell at each cell, the end of a line with a margin, and a climb stopped (REQ-STD-024,
 * ADR-0517).
 */
final class HangLargeCellsTest
{
    /** The tolerance on a position, in meters. */
    private static final double EPSILON = 1.0E-9;
    /** The side of a cell, in meters. */
    private static final double SIZE = 16.0;
    /** Width of the box, in meters. */
    private static final double WIDTH = 8.0;
    /** Height of the box, in meters. */
    private static final double HEIGHT = 48.0;

    /** The world. */
    private final World world = new World();
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The movables. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The collidables. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The hangers. */
    private final TraitStorage<Hanger> hangers = world.register(Hanger.TYPE);
    /** The marks. */
    private final MarkCells marks = new MarkCells(4, 5, SIZE);
    /** The system, one kind that follows its cells. */
    private final HangSystem system = new HangSystem(world, new HangKind[]
    {
        HangKind.surface(1, true, true)
    });

    /**
     * Adds the box over the line and catches it.
     *
     * @param x The horizontal center of the box, in meters.
     * @param y The height of the line there, in meters.
     * @param slopes The slopes of the cells.
     * @return The ID of the box, hanging.
     */
    private long hang(double x, double y, Slope... slopes)
    {
        system.setMarkQuery(marks);
        system.setTiles(new ComposedTiles(null, null, new SlopeListQuery(slopes), null));
        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(new MovementSystem(world));
        world.addSystem(system);
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setSize(WIDTH, HEIGHT);
        transformable.place(x, y + 1.0 - HEIGHT / 2.0);
        movables.add(id).setVelocity(0.0, -4.0);
        collidables.add(id).setSize(WIDTH, HEIGHT);
        hangers.add(id);
        world.flush();
        world.update(1.0);
        assertTrue(hangers.get(id).isHanging());
        assertEquals(y, getHands(id), EPSILON);
        return id;
    }

    /**
     * Returns the height of the hands of the box.
     *
     * @param id The box.
     * @return The height, in meters.
     */
    private double getHands(long id)
    {
        return transformables.get(id).getY() + HEIGHT / 2.0;
    }

    /**
     * The hands follow a rope of 45 degrees from cell to cell.
     */
    @Test
    void testSlope()
    {
        marks.set(0, 3, 1, 1).set(1, 2, 1, 1).set(2, 1, 1, 1);
        final long id = hang(8.0,
                             56.0,
                             new Slope(8.0, 56.0, SIZE, SIZE, 1.0, 0.0),
                             new Slope(24.0, 40.0, SIZE, SIZE, 1.0, 0.0),
                             new Slope(40.0, 24.0, SIZE, SIZE, 1.0, 0.0));
        movables.get(id).setVelocity(1.0, 0.0);

        for (int x = 9; x <= 48; x++)
        {
            world.update(1.0);

            assertEquals(x, transformables.get(id).getX(), EPSILON);
            assertEquals(64.0 - x, getHands(id), EPSILON);
            assertEquals(-1.0, hangers.get(id).getLineGradient(), EPSILON);
        }
        assertEquals(0.0, hangers.get(id).getLineMinX());
        assertEquals(48.0, hangers.get(id).getLineMaxX());
    }

    /**
     * With a margin of 3.5 m the box is let go once its hands are past it.
     */
    @Test
    void testEnd()
    {
        marks.set(0, 3, 1, 1);
        final long id = hang(13.0, 64.0);
        hangers.get(id).setEndMargin(3.5);
        movables.get(id).setVelocity(1.0, 0.0);

        for (int x = 14; x <= 19; x++)
        {
            world.update(1.0);

            assertTrue(hangers.get(id).isHanging());
            assertEquals(x, transformables.get(id).getX());
        }
        world.update(1.0);

        assertFalse(hangers.get(id).isHanging());
        assertEquals(20.0, transformables.get(id).getX());
    }

    /**
     * A climb is stopped where a release and a jump are refused.
     */
    @Test
    void testClimb()
    {
        marks.set(0, 3, 1, 1);
        final long id = hang(8.0, 64.0);
        hangers.get(id).setClimbDuration(56.0);
        assertTrue(system.climb(id));
        world.update(1.0);

        assertFalse(system.release(id));
        assertFalse(system.jump(id, 0.0, 0.0));
        assertTrue(system.cancel(id));

        assertEquals(HangState.FREE, hangers.get(id).getState());
    }
}
