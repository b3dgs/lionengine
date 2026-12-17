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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.MarkGridQuery;
import com.b3dgs.lionengine.physics.SideListQuery;
import com.b3dgs.lionengine.physics.SidedBox;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.SlopeListQuery;
import com.b3dgs.lionengine.physics.TileSides;

/**
 * Tests of the steep slopes of {@link CollisionSystem}: a box walks up and down hills of 2 for 1, 1 for 1 and 1 for 2
 * in both directions, from a flat floor onto each, over every change of slope (2 for 1 to 1 for 1, 1 for 1 to 1 for
 * 2, a slope to a flat top, a top that ends inside a cell, a fall that stops inside a cell, a peak), at 1, 2, 3 and 4
 * pixels per step of tiles of 16 pixels drawn as cells of 1 m, never leaving the ground (grounded at each step, never
 * stopped, its point on the surface within {@code 1e-9} m), and comes back; a jumper lands on a steep slope and on its
 * flat top (REQ-MAP-022, REQ-STD-023, ADR-0424).
 */
final class SteepSlopeCollisionTest
{
    /** Gravity, in meters per second squared. */
    private static final double GRAVITY = -9.81;
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** The pixels of the side of a tile. */
    private static final double TILE_PIXELS = 16.0;
    /** The tolerance on a surface, in meters. */
    private static final double SURFACE = 1.0E-9;
    /** The tolerance on a horizontal move, in meters. */
    private static final double MOVE = 1.0E-12;
    /** The top of the floor, in meters. */
    private static final double FLOOR = 1.0;
    /** The start of the walks, in meters. */
    private static final double START = 1.0;
    /** The turn of the walks, in meters. */
    private static final double TURN = 31.0;
    /** Half a size. */
    private static final double HALF = 0.5;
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
    /** The solid tiles: a floor of 34 tiles on row 0. */
    private final TileGrid solids = new TileGrid(34, 8).fill(0, 0, 34, 1);
    /**
     * The slopes of the hills: at column 4 a rise of 2 for 1 (two cells), then 1 for 1, 1 for 2, a flat top, a fall of
     * 2 for 1, then 1 for 1 and 1 for 2; at column 16 a rise of 2 for 1 whose top ends inside its cell, a flat top and a fall of 2 for 1 that
     * stops inside its cell; at column 22 a peak of 1 for 1; at column 25 a hill of 1 for 2.
     */
    private final Slope[] hills =
    {
        cell(4, 1, 0.0, 2.0), cell(4, 2, -1.0, 1.0), cell(5, 3, 0.0, 1.0), cell(6, 4, 0.0, 0.5), cell(7, 4, 0.5, 1.0),
        cell(8, 4, 1.0, 1.0), cell(9, 4, 1.0, 1.0), cell(10, 4, 1.0, -1.0), cell(10, 3, 2.0, 0.0), cell(11, 2, 1.0, 0.0),
        cell(12, 1, 1.0, 0.5), cell(13, 1, 0.5, 0.0), cell(16, 1, 0.0, 2.0), cell(17, 1, 1.0, 1.0),
        cell(18, 1, 1.0, -1.0), cell(22, 1, 0.0, 1.0), cell(23, 1, 1.0, 0.0), cell(25, 1, 0.0, 0.5),
        cell(26, 1, 0.5, 1.0), cell(27, 1, 1.0, 0.5), cell(28, 1, 0.5, 0.0)
    };
    /** The contacts reported. */
    private final List<String> contacts = new ArrayList<>();
    /** The tile contact listener recording the contacts. */
    private final TileContactListener recorder = (object, side, shape) -> contacts.add(object
                                                                                     + " "
                                                                                     + side
                                                                                     + " "
                                                                                     + shape.getX()
                                                                                     + " "
                                                                                     + shape.getY());

    /**
     * Creates the test.
     */
    SteepSlopeCollisionTest()
    {
        super();
    }

    /**
     * Returns a slope cell of 1 m.
     *
     * @param column The column.
     * @param row The row.
     * @param left The left height.
     * @param right The right height.
     * @return The slope.
     */
    private static Slope cell(int column, int row, double left, double right)
    {
        return new Slope(column + HALF, row + HALF, 1.0, 1.0, left, right);
    }

    /**
     * Adds the standard pipeline: capture, gravity, movement and collision with the solid tiles and the slopes.
     *
     * @return The collision system.
     */
    private CollisionSystem pipeline()
    {
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        final CollisionSystem collision = new CollisionSystem(world,
                                                              transformables,
                                                              collidables,
                                                              movables,
                                                              jumpables,
                                                              solids);
        collision.setSlopeQuery(new SlopeListQuery(hills));
        collision.addTileContactListener(recorder);
        world.addSystem(collision, CollisionSystem.SLOT);
        return collision;
    }

    /**
     * Creates a jumper with gravity, its point (the middle of the bottom of its box) at a position, flushed.
     *
     * @param x The X of its point, in meters.
     * @param bottom The Y of its point, in meters.
     * @param size The size of its square box, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     * @return The object.
     */
    private long jumper(double x, double bottom, double size, double velocityX)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, bottom + size * HALF);
        transformable.setPreviousPosition(x, bottom + size * HALF);
        transformable.setSize(size, size);
        movables.add(id).setVelocity(velocityX, 0.0);
        gravities.add(id).setAcceleration(GRAVITY);
        collidables.add(id).setSize(size, size);
        jumpables.add(id);
        world.flush();
        return id;
    }

    /**
     * Returns the X of the point of an object.
     *
     * @param id The object.
     * @return The X, in meters.
     */
    private double pointX(long id)
    {
        return transformables.get(id).getX();
    }

    /**
     * Returns the Y of the point of an object, the bottom of its box.
     *
     * @param id The object.
     * @return The Y, in meters.
     */
    private double pointY(long id)
    {
        return transformables.get(id).getY() - collidables.get(id).getHeight() * HALF;
    }

    /**
     * Returns the floor under a point: the highest floor of the slopes at its X, the floor of the solids under them.
     *
     * @param x The X of the point, in meters.
     * @return The floor, in meters.
     */
    private double expected(double x)
    {
        double floor = FLOOR;
        for (final Slope slope : hills)
        {
            if (x >= slope.getMinX() && x <= slope.getMaxX() && slope.hasFloor(x))
            {
                floor = Math.max(floor, slope.getSurfaceY(x));
            }
        }
        return floor;
    }

    /**
     * Walks a jumper over the hills and back: never stopped on X, grounded at each step, its point on the floor under
     * it within {@code 1e-9} m.
     *
     * @param pixels The pixels per step of tiles of 16 pixels.
     * @param size The size of its box, in meters.
     * @param swept {@code true} for a swept jumper.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "1, 0.5, false", "2, 0.5, false", "3, 0.5, false", "4, 0.5, false", "1, 1.5, false", "2, 1.5, false",
        "3, 1.5, false", "4, 1.5, false", "1, 0.5, true", "2, 0.5, true", "3, 0.5, true", "4, 0.5, true",
        "1, 1.5, true", "2, 1.5, true", "3, 1.5, true", "4, 1.5, true"
    })
    void testWalk(int pixels, double size, boolean swept)
    {
        pipeline();
        final double speed = pixels / TILE_PIXELS / STEP;
        final long id = jumper(START, FLOOR, size, speed);
        collidables.get(id).setSwept(swept);

        final int forward = walk(id, speed, TURN);
        final Movable movable = movables.get(id);
        movable.setVelocity(-speed, movable.getVelocityY());
        final int backward = walk(id, -speed, START);

        final int least = (int) ((TURN - START) / (speed * STEP));
        assertTrue(forward >= least, () -> "Steps: " + forward);
        assertTrue(backward >= least, () -> "Steps: " + backward);
    }

    /**
     * Walks a jumper to a limit: at each step, never stopped on X, grounded, its point on the floor within
     * {@code 1e-9} m.
     *
     * @param id The jumper.
     * @param velocity Its horizontal velocity, in meters per second.
     * @param limit The X of its point to pass, in meters.
     * @return The steps walked.
     */
    private int walk(long id, double velocity, double limit)
    {
        int steps = 0;
        while (velocity > 0.0 ? pointX(id) < limit : pointX(id) > limit)
        {
            final double before = pointX(id);
            world.update(STEP);
            final double x = pointX(id);
            final int at = steps;
            assertTrue(jumpables.get(id).isGrounded(), () -> "Not grounded at step " + at + ", x " + x);
            assertEquals(velocity, movables.get(id).getVelocityX(), () -> "Stopped at step " + at);
            assertEquals(velocity * STEP, x - before, MOVE, () -> "Stopped at step " + at);
            assertEquals(expected(x), pointY(id), SURFACE, () -> "Off the floor at step " + at + ", x " + x);
            steps++;
        }
        return steps;
    }

    /**
     * A jumper falling onto a steep slope, its sloped part, its flat top or the upper cell of a rise of 2 for 1, lands
     * with its point on the surface, grounded, the contact below reported with the box of the cell it stands on.
     *
     * @param swept {@code true} for a swept jumper.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        false, true
    })
    void testLand(boolean swept)
    {
        pipeline();
        final long sloped = jumper(4.25, 6.0, HALF, 0.0);
        final long flat = jumper(16.75, 6.0, HALF, 0.0);
        final long upper = jumper(4.75, 6.0, HALF, 0.0);
        collidables.get(sloped).setSwept(swept);
        collidables.get(flat).setSwept(swept);
        collidables.get(upper).setSwept(swept);

        for (int i = 0; i < 120; i++)
        {
            world.update(STEP);
        }

        assertEquals(1.5, pointY(sloped), SURFACE);
        assertEquals(2.0, pointY(flat), SURFACE);
        assertEquals(2.5, pointY(upper), SURFACE);
        assertTrue(jumpables.get(sloped).isGrounded());
        assertTrue(jumpables.get(flat).isGrounded());
        assertTrue(jumpables.get(upper).isGrounded());
        assertTrue(contacts.contains(sloped + " FLOOR 4.5 1.5"), contacts::toString);
        assertTrue(contacts.contains(flat + " FLOOR 16.5 1.5"), contacts::toString);
        assertTrue(contacts.contains(upper + " FLOOR 4.5 2.5"), contacts::toString);
    }

    /**
     * Walkers crossing the steep hills back and forth over sided cells, probed at each step with the marks of the
     * cells, allocate nothing once warmed up.
     */
    @Test
    void testNoAllocation()
    {
        final CollisionSystem collision = pipeline();
        collision.removeTileContactListener(recorder);
        collision.setSideQuery(new SideListQuery(new SidedBox(2.5, 1.5, 1.0, 1.0, TileSides.TOP),
                                                 new SidedBox(3.5, 2.5, 1.0, 1.0, TileSides.BOTTOM),
                                                 new SidedBox(20.5, 1.5, 1.0, 1.0, TileSides.ALL)));
        collision.setMarkQuery(new MarkGridQuery(34, 8, new int[34 * 8]));
        final GroundProbe probe = new GroundProbe(collision);
        final GroundContact contact = new GroundContact();
        for (int i = 0; i < 8; i++)
        {
            final double x = 2.0 + i * 3.5;
            final long id = jumper(x, expected(x) + HALF, i % 2 == 0 ? HALF : 1.5, i % 3 == 0 ? -2.0 : 2.0);
            collidables.get(id).setSwept(i % 4 == 1);
        }
        final Query walking = world.createQuery(movables, jumpables);
        world.addSystem(stepSeconds -> bounce(walking, probe, contact), 4500);
        world.flush();
        for (int i = 0; i < 600; i++)
        {
            world.update(STEP);
        }

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 600; i++)
            {
                world.update(STEP);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * Turns the walkers back at the ends of the walks and probes the ground under them.
     *
     * @param walking The walkers.
     * @param probe The probe.
     * @param contact The contact written.
     */
    private void bounce(Query walking, GroundProbe probe, GroundContact contact)
    {
        for (int i = 0; i < walking.getCount(); i++)
        {
            final long id = walking.getId(i);
            final double x = pointX(id);
            final Movable movable = movables.get(id);
            if (x > TURN && movable.getVelocityX() > 0.0 || x < START && movable.getVelocityX() < 0.0)
            {
                movable.setVelocity(-movable.getVelocityX(), movable.getVelocityY());
            }
            probe.probe(x, pointY(id), collidables.get(id).getWidth(), HALF, HALF, contact);
        }
    }
}
