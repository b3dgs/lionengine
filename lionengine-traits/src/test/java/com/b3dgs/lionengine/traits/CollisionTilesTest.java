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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BoxListQuery;
import com.b3dgs.lionengine.physics.ComposedTiles;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.physics.SideListQuery;
import com.b3dgs.lionengine.physics.SidedBox;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.SlopeListQuery;
import com.b3dgs.lionengine.physics.TileShapes;
import com.b3dgs.lionengine.physics.TileSides;

/**
 * Tests of the tiles of a {@link CollisionSystem} set in one call: every kind of a {@link TileShapes} acts, whatever
 * the type of the variable that holds it, and all of them leave with it (ADR-0463).
 */
final class CollisionTilesTest
{
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** The speed of the fall, in meters per second. */
    private static final double FALL = -6.0;
    /** Columns of the kinds: the solid one, the platform, the slope and the sided cell. */
    private static final int KINDS = 4;
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** Tolerance of a position, in meters. */
    private static final double EPSILON = 1.0E-9;

    /** The world. */
    private final World world = new World();
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The collidables. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The movables. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** One cell of each kind on the row 0, two columns apart, the slope at 0.5 m under its center. */
    private final TileShapes tiles = new ComposedTiles(new BoxListQuery(new Box(HALF, HALF, 1.0, 1.0)),
                                                       new BoxListQuery(new Box(2.5, HALF, 1.0, 1.0)),
                                                       new SlopeListQuery(new Slope(4.5, HALF, 1.0, 1.0, 0.0, 1.0)),
                                                       new SideListQuery(new SidedBox(6.5,
                                                                                      HALF,
                                                                                      1.0,
                                                                                      1.0,
                                                                                      TileSides.TOP)));
    /** The falling objects, one over each cell. */
    private final long[] ids = new long[KINDS];
    /** The system, in a world without {@link Jumpable}. */
    private final CollisionSystem collision = new CollisionSystem(world);

    /**
     * Creates an object of 1 m over each cell.
     */
    @BeforeEach
    void create()
    {
        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(new MovementSystem(world));
        world.addSystem(collision);
        for (int i = 0; i < KINDS; i++)
        {
            ids[i] = world.create();
            transformables.add(ids[i]).place(2.0 * i + HALF, 2.0);
            collidables.add(ids[i]).setSize(HALF, 1.0);
            movables.add(ids[i]);
        }
        world.flush();
    }

    /**
     * Lets the objects fall for half a second.
     */
    private void fall()
    {
        for (final long id : ids)
        {
            transformables.get(id).place(transformables.get(id).getX(), 2.0);
        }
        for (int i = 0; i < 30; i++)
        {
            for (final long id : ids)
            {
                movables.get(id).setVelocity(0.0, FALL);
            }
            world.update(STEP);
        }
    }

    /**
     * Tells whether an object fell under the cells.
     *
     * @param index The object.
     * @return {@code true} if no cell held it.
     */
    private boolean isFallen(int index)
    {
        return transformables.get(ids[index]).getY() < 0.0;
    }

    /**
     * Checks that each object stands on its cell.
     */
    private void assertHeld()
    {
        assertEquals(1.5, transformables.get(ids[0]).getY(), EPSILON);
        assertEquals(1.5, transformables.get(ids[1]).getY(), EPSILON);
        assertEquals(1.0, transformables.get(ids[2]).getY(), EPSILON);
        assertEquals(1.5, transformables.get(ids[3]).getY(), EPSILON);
    }

    /**
     * Every kind holds what falls on it, then nothing does once the tiles are removed.
     */
    @Test
    void testEveryKind()
    {
        collision.setTiles(tiles);
        fall();

        assertSame(tiles, collision.getTiles());
        assertHeld();

        collision.setTiles(null);
        fall();

        assertNull(collision.getTiles());
        for (int i = 0; i < KINDS; i++)
        {
            assertTrue(isFallen(i));
        }
    }

    /**
     * Tiles held by a variable of the type of the solid shapes keep every kind.
     */
    @Test
    void testDeclaredAsShapes()
    {
        final ShapeQuery shapes = tiles;
        collision.setTiles(shapes);
        fall();

        assertSame(tiles, collision.getTiles());
        assertHeld();
    }

    /**
     * Plain solid shapes replace every kind of the tiles before them.
     */
    @Test
    void testSolidOnly()
    {
        collision.setTiles(tiles);
        final ShapeQuery solids = new BoxListQuery(new Box(HALF, HALF, 1.0, 1.0));
        collision.setTiles(solids);
        fall();

        assertSame(solids, collision.getTiles());
        assertFalse(isFallen(0));
        for (int i = 1; i < KINDS; i++)
        {
            assertTrue(isFallen(i));
        }
    }
}
