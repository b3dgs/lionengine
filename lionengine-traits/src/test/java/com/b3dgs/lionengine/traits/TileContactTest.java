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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;

/**
 * Tests of the tile contacts of {@link CollisionSystem}: a wall on each side, a floor, a ceiling and its nearest cell
 * at a seam, a platform, nothing for a resting object, the listeners added and removed, the refused arguments, and no
 * allocation (REQ-STD-012, ADR-0136).
 */
final class TileContactTest
{
    /** Gravity, in meters per second squared. */
    private static final double GRAVITY = -9.81;
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Size of the object boxes, in meters. */
    private static final double SIZE = 0.5;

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
    /** The grid: a floor on row 0, a wall at column 10 on rows 1 and 2, a ceiling on row 4 from column 3 to 6. */
    private final TileGrid grid = new TileGrid(16, 8).fill(0, 0, 16, 1).fill(10, 1, 1, 2).fill(3, 4, 4, 1);
    /** The platforms: column 12 to 14 on row 2. */
    private final TileGrid platforms = new TileGrid(16, 8).fill(12, 2, 3, 1);
    /** The contacts received: object, side, shape center X and Y. */
    private final List<String> contacts = new ArrayList<>();
    /** The listener recording the contacts. */
    private final TileContactListener recorder = (object, side, shape) -> contacts.add(side + " " + shape.getX() + " "
                                                                                       + shape.getY());
    /** The collision system. */
    private final CollisionSystem collision;

    /**
     * Creates the test: the standard pipeline with the tiles and the platforms, the recorder registered.
     */
    TileContactTest()
    {
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        collision = new CollisionSystem(world, transformables, collidables, movables, jumpables, grid);
        collision.setPlatformQuery(platforms);
        collision.addTileContactListener(recorder);
        world.addSystem(collision, CollisionSystem.SLOT);
    }

    /**
     * Creates an object, flushed.
     *
     * @param x The center X, in meters.
     * @param y The center Y, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     * @param gravity The gravity, in meters per second squared.
     * @return The object.
     */
    private long body(double x, double y, double velocityX, double velocityY, double gravity)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        movables.add(id).setVelocity(velocityX, velocityY);
        gravities.add(id).setAcceleration(gravity);
        collidables.add(id).setSize(SIZE, SIZE);
        jumpables.add(id);
        world.flush();
        return id;
    }

    /**
     * Runs steps.
     *
     * @param steps The steps.
     */
    private void run(int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            world.update(STEP);
        }
    }

    /**
     * An object falling onto the floor reports its floor cell once, then each step gravity pushes it into it.
     */
    @Test
    void testFloor()
    {
        body(2.5, 3.0, 0.0, 0.0, GRAVITY);
        run(60);

        assertTrue(contacts.size() > 1);
        assertEquals("FLOOR 2.5 0.5", contacts.get(0));
        assertTrue(contacts.stream().allMatch("FLOOR 2.5 0.5"::equals));
    }

    /**
     * An object between two floor cells reports the cell nearest to its center, the first one found on a tie.
     */
    @Test
    void testSeam()
    {
        final long first = body(2.1, 1.5, 0.0, 0.0, GRAVITY);
        run(30);
        assertEquals("FLOOR 2.5 0.5", contacts.get(0));

        world.remove(first);
        world.flush();
        contacts.clear();
        body(5.0, 1.5, 0.0, 0.0, GRAVITY);
        run(30);
        assertEquals("FLOOR 4.5 0.5", contacts.get(0));
    }

    /**
     * Walking into the wall reports the right side, then walking back into it from the right reports the left side.
     */
    @Test
    void testWalls()
    {
        body(9.0, 1.25, 2.0, 0.0, 0.0);
        run(60);
        assertTrue(contacts.contains("RIGHT 10.5 1.5"), contacts::toString);

        contacts.clear();
        body(12.0, 1.25, -2.0, 0.0, 0.0);
        run(60);
        assertTrue(contacts.contains("LEFT 10.5 1.5"), contacts::toString);
    }

    /**
     * Rising into the ceiling reports the cell over the head, the nearest to the center at a seam.
     */
    @Test
    void testCeiling()
    {
        body(4.9, 2.0, 0.0, 6.0, 0.0);
        run(30);

        assertEquals("CEILING 4.5 4.5", contacts.get(0));
        assertEquals(1, contacts.size());
    }

    /**
     * Landing on a platform reports the platform cell as the floor.
     */
    @Test
    void testPlatform()
    {
        body(13.5, 5.0, 0.0, 0.0, GRAVITY);
        run(60);

        assertEquals("FLOOR 13.5 2.5", contacts.get(0));
    }

    /**
     * An object resting without gravity reports nothing; a removed listener receives nothing more; listeners are
     * refused twice, {@code null} or unknown, and on a system without the tile storages.
     */
    @Test
    void testListeners()
    {
        body(2.5, 1.25, 0.0, 0.0, 0.0);
        run(10);
        assertTrue(contacts.isEmpty());

        collision.removeTileContactListener(recorder);
        body(5.5, 3.0, 0.0, 0.0, GRAVITY);
        run(60);
        assertTrue(contacts.isEmpty());

        collision.addTileContactListener(recorder);
        assertThrows(IllegalArgumentException.class, () -> collision.addTileContactListener(recorder));
        assertThrows(IllegalArgumentException.class, () -> collision.addTileContactListener(null));
        final TileContactListener other = (object, side, shape) -> contacts.add("other");
        assertThrows(IllegalArgumentException.class, () -> collision.removeTileContactListener(other));
        final CollisionSystem plain = new CollisionSystem(world, transformables, collidables);
        assertThrows(IllegalStateException.class, () -> plain.addTileContactListener(other));
        assertThrows(IllegalStateException.class, () -> plain.removeTileContactListener(other));
    }

    /**
     * Objects landing again and again, reported to a listener, allocate nothing once warmed up.
     */
    @Test
    void testNoAllocation()
    {
        collision.removeTileContactListener(recorder);
        final int[] count = new int[1];
        final Box[] kept = new Box[1];
        collision.addTileContactListener((object, side, shape) ->
        {
            count[0]++;
            kept[0] = shape;
            if (side == TileSide.FLOOR)
            {
                movables.get(object).setVelocity(0.0, 4.0);
            }
        });
        for (int i = 0; i < 8; i++)
        {
            body(1.5 + i, 2.0, 0.0, 0.0, GRAVITY);
        }
        run(300);

        final long allocated = AllocationMeasure.steadyState(() -> run(300), 1024L);

        assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
        assertTrue(count[0] > 0);
        assertEquals(1.0, kept[0].getWidth());
    }
}
