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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.ComposedTiles;
import com.b3dgs.lionengine.physics.SideListQuery;
import com.b3dgs.lionengine.physics.SideQuery;
import com.b3dgs.lionengine.physics.SidedBox;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.SlopeListQuery;
import com.b3dgs.lionengine.physics.TileSides;

/**
 * Tests of the sided cells of {@link CollisionSystem}: a wall on the left only stops a mover from the left and lets it
 * through from the right; a ceiling only stops a jump from below and lets a mover fall through it from above; a slope
 * tile with a wall; landing on a sided top, walking along a row of them and jumping through them from below; a mover
 * inside a cell is not pushed by a side it was not beyond; swept or not; the same results with the IDs reversed
 * (REQ-MAP-021, REQ-STD-023, ADR-0424).
 */
final class SideCollisionTest
{
    /** Gravity, in meters per second squared. */
    private static final double GRAVITY = -9.81;
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** The size of the boxes, in meters. */
    private static final double SIZE = 0.5;
    /** Half a size. */
    private static final double HALF = 0.5;
    /** The tolerance on a position, in meters. */
    private static final double SURFACE = 1.0E-9;
    /** The tolerance on a horizontal move, in meters. */
    private static final double MOVE = 1.0E-12;
    /** The top of the floor, in meters. */
    private static final double FLOOR = 1.0;
    /** The walking speed, in meters per second. */
    private static final double SPEED = 3.0;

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
    /** The solid tiles: a floor of 32 tiles on row 0. */
    private final TileGrid solids = new TileGrid(32, 8).fill(0, 0, 32, 1);
    /**
     * The sided cells: a wall on the left at column 10, a ceiling at column 5 row 3, three tops at columns 20 to 22 of
     * row 3, the wall of the slope at column 14 and a cell solid on its four sides at column 25.
     */
    private final SideQuery sides = new SideListQuery(cell(10, 1, TileSides.LEFT),
                                                      cell(5, 3, TileSides.BOTTOM),
                                                      cell(20, 3, TileSides.TOP),
                                                      cell(21, 3, TileSides.TOP),
                                                      cell(22, 3, TileSides.TOP),
                                                      cell(14, 1, TileSides.LEFT),
                                                      cell(25, 1, TileSides.ALL));
    /** The slope with a wall on its left at column 14. */
    private final Slope slope = new Slope(14.5, 1.5, 1.0, 1.0, 0.0, 1.0);
    /** The contacts reported. */
    private final List<String> contacts = new ArrayList<>();

    /**
     * Creates the test.
     */
    SideCollisionTest()
    {
        super();
    }

    /**
     * Returns a sided cell of 1 m.
     *
     * @param column The column.
     * @param row The row.
     * @param solid The solid sides.
     * @return The cell.
     */
    private static SidedBox cell(int column, int row, int solid)
    {
        return new SidedBox(column + HALF, row + HALF, 1.0, 1.0, solid);
    }

    /**
     * Adds the standard pipeline: capture, gravity, movement and collision with the floor, the sided cells and the
     * slope.
     *
     * @return The collision system.
     */
    private CollisionSystem pipeline()
    {
        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(new GravitySystem(world));
        world.addSystem(new MovementSystem(world));
        final CollisionSystem collision = new CollisionSystem(world);
        collision.setTiles(new ComposedTiles(solids, null, new SlopeListQuery(slope), sides));
        collision.addTileContactListener((object, side, shape) -> contacts.add(object
                                                                              + " "
                                                                              + side
                                                                              + " "
                                                                              + shape.getX()
                                                                              + " "
                                                                              + shape.getY()));
        world.addSystem(collision);
        return collision;
    }

    /**
     * Creates a jumper with gravity, its point (the middle of the bottom of its box) at a position, flushed.
     *
     * @param x The X of its point, in meters.
     * @param bottom The Y of its point, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     * @param swept {@code true} for a swept jumper.
     * @return The object.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private long jumper(double x, double bottom, double velocityX, double velocityY, boolean swept)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, bottom + SIZE * HALF);
        transformable.setPreviousPosition(x, bottom + SIZE * HALF);
        transformable.setSize(SIZE, SIZE);
        movables.add(id).setVelocity(velocityX, velocityY);
        gravities.add(id).setAcceleration(GRAVITY);
        final Collidable collidable = collidables.add(id);
        collidable.setSize(SIZE, SIZE);
        collidable.setSwept(swept);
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
     * Returns the Y of the point of an object, the bottom of its box.
     *
     * @param id The object.
     * @return The Y, in meters.
     */
    private double pointY(long id)
    {
        return transformables.get(id).getY() - SIZE * HALF;
    }

    /**
     * A wall on the left only stops a mover walking right into it, against its left edge, its velocity to the right
     * set to {@code 0}, the contact reported with the box of the cell; a mover walking left goes through the cell and
     * out of its left side, never stopped.
     *
     * @param swept {@code true} for swept movers.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        false, true
    })
    void testWallOnOneSide(boolean swept)
    {
        pipeline();
        final long right = jumper(8.0, FLOOR, SPEED, 0.0, swept);
        final long left = jumper(12.0, FLOOR, -SPEED, 0.0, swept);

        for (int i = 0; i < 60; i++)
        {
            final double before = transformables.get(left).getX();
            world.update(STEP);
            assertEquals(-SPEED * STEP, transformables.get(left).getX() - before, MOVE);
            assertTrue(jumpables.get(left).isGrounded());
        }

        assertEquals(10.0 - SIZE * HALF, transformables.get(right).getX(), SURFACE);
        assertEquals(0.0, movables.get(right).getVelocityX());
        assertEquals(FLOOR, pointY(right), SURFACE);
        assertTrue(contacts.contains(right + " RIGHT 10.5 1.5"), contacts::toString);
        assertFalse(contacts.contains(left + " LEFT 10.5 1.5"), contacts::toString);
        assertEquals(12.0 - SPEED, transformables.get(left).getX(), SURFACE);
    }

    /**
     * A ceiling only stops a jump from below, the top of the box against the bottom of the cell, the contact reported;
     * a mover falling onto it from above goes through it and lands on the floor.
     *
     * @param swept {@code true} for swept movers.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        false, true
    })
    void testCeilingOnly(boolean swept)
    {
        pipeline();
        final long jumping = jumper(5.5, FLOOR, 0.0, 9.0, swept);
        final long falling = jumper(5.25, 5.0, 0.0, 0.0, swept);
        double highest = FLOOR;

        for (int i = 0; i < 120; i++)
        {
            world.update(STEP);
            highest = Math.max(highest, pointY(jumping));
        }

        assertEquals(3.0 - SIZE, highest, SURFACE);
        assertTrue(contacts.contains(jumping + " CEILING 5.5 3.5"), contacts::toString);
        assertEquals(FLOOR, pointY(jumping), SURFACE);
        assertEquals(FLOOR, pointY(falling), SURFACE);
        assertTrue(jumpables.get(falling).isGrounded());
        assertFalse(contacts.contains(falling + " FLOOR 5.5 3.5"), contacts::toString);
    }

    /**
     * A mover lands on a sided top, walks along a row of them without catching on their seams, and another jumps
     * through them from below and lands on them.
     *
     * @param swept {@code true} for swept movers.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        false, true
    })
    void testTop(boolean swept)
    {
        pipeline();
        final long landing = jumper(20.5, 6.0, 0.0, 0.0, swept);
        final long jumping = jumper(21.5, FLOOR, 0.0, 8.5, swept);
        run(120);

        assertEquals(4.0, pointY(landing), SURFACE);
        assertEquals(4.0, pointY(jumping), SURFACE);
        assertTrue(jumpables.get(landing).isGrounded());
        assertTrue(contacts.contains(landing + " FLOOR 20.5 3.5"), contacts::toString);
        assertTrue(contacts.contains(jumping + " FLOOR 21.5 3.5"), contacts::toString);

        movables.get(landing).setVelocity(2.0, 0.0);
        for (int i = 0; i < 60; i++)
        {
            final double before = transformables.get(landing).getX();
            world.update(STEP);
            assertEquals(2.0 * STEP, transformables.get(landing).getX() - before, MOVE);
            assertEquals(4.0, pointY(landing), SURFACE);
            assertTrue(jumpables.get(landing).isGrounded());
        }
    }

    /**
     * A slope tile with a wall on its left stops a mover walking right into it on the floor; a mover descending the
     * slope to the left goes out of its left side onto the floor, never stopped.
     *
     * @param swept {@code true} for swept movers.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        false, true
    })
    void testSlopeWithWall(boolean swept)
    {
        pipeline();
        final long walking = jumper(12.0, FLOOR, SPEED, 0.0, swept);
        final long descending = jumper(14.75, slope.getSurfaceY(14.75), 0.0, 0.0, swept);
        world.update(STEP);
        movables.get(descending).setVelocity(-2.0, 0.0);
        for (int i = 0; i < 59; i++)
        {
            final double before = transformables.get(descending).getX();
            world.update(STEP);
            assertEquals(-2.0 * STEP, transformables.get(descending).getX() - before, MOVE);
            assertTrue(jumpables.get(descending).isGrounded());
        }

        assertEquals(14.0 - SIZE * HALF, transformables.get(walking).getX(), SURFACE);
        assertEquals(FLOOR, pointY(walking), SURFACE);
        assertTrue(contacts.contains(walking + " RIGHT 14.5 1.5"), contacts::toString);
        assertEquals(FLOOR, pointY(descending), SURFACE);
        assertEquals(14.75 - 2.0 * 59 * STEP, transformables.get(descending).getX(), SURFACE);
    }

    /**
     * A mover inside a cell solid on its four sides is not pushed by them, walks out of it, then is stopped by its
     * right side when it walks back.
     *
     * @param swept {@code true} for a swept mover.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        false, true
    })
    void testInside(boolean swept)
    {
        pipeline();
        final long id = jumper(25.5, FLOOR, 1.5, 0.0, swept);

        for (int i = 0; i < 60; i++)
        {
            final double before = transformables.get(id).getX();
            world.update(STEP);
            assertEquals(1.5 * STEP, transformables.get(id).getX() - before, MOVE);
        }
        movables.get(id).setVelocity(-1.5, 0.0);
        run(60);

        assertEquals(26.0 + SIZE * HALF, transformables.get(id).getX(), SURFACE);
        assertTrue(contacts.contains(id + " LEFT 25.5 1.5"), contacts::toString);
    }

    /**
     * Runs the movers of the walls, the ceiling and the tops, created in an order.
     *
     * @param reversed {@code true} to create them in the reverse order.
     * @return Their final positions and velocities, in the order of the scenario.
     */
    private List<String> scenario(boolean reversed)
    {
        pipeline();
        final double[][] starts =
        {
            {
                8.0, FLOOR, SPEED, 0.0
            },
            {
                12.0, FLOOR, -SPEED, 0.0
            },
            {
                5.5, FLOOR, 0.0, 9.0
            },
            {
                21.5, FLOOR, 0.0, 8.5
            },
            {
                12.0, FLOOR, SPEED, 0.0
            }
        };
        final long[] ids = new long[starts.length];
        for (int i = 0; i < starts.length; i++)
        {
            final int index = reversed ? starts.length - 1 - i : i;
            final double[] start = starts[index];
            ids[index] = jumper(start[0], start[1], start[2], start[3], index % 2 == 0);
        }
        run(120);
        final List<String> states = new ArrayList<>();
        for (final long id : ids)
        {
            states.add(transformables.get(id).getX()
                       + " "
                       + transformables.get(id).getY()
                       + " "
                       + movables.get(id).getVelocityX()
                       + " "
                       + movables.get(id).getVelocityY());
        }
        return states;
    }

    /**
     * The same movers created in the reverse order end in the same states.
     */
    @Test
    void testIdsReversed()
    {
        final List<String> states = scenario(false);

        assertEquals(states, new SideCollisionTest().scenario(true));
    }

    /**
     * A mover landing on the seam of two sided tops reports the cell nearest to its center, as for two solid tiles, not
     * the first one found (REQ-STD-010, ADR-0476).
     *
     * @param swept {@code true} for a swept mover.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        false, true
    })
    void testNearestCellReported(boolean swept)
    {
        pipeline();
        final long id = jumper(21.1, 4.5, 0.0, 0.0, swept);

        run(60);

        assertEquals(4.0, pointY(id), SURFACE);
        assertTrue(contacts.contains(id + " FLOOR 21.5 3.5"), contacts::toString);
        assertFalse(contacts.contains(id + " FLOOR 20.5 3.5"), contacts::toString);
    }

    /**
     * Without marks by default; a system given solid shapes alone has no side left, which blocks nothing more than
     * before.
     */
    @Test
    void testAccessors()
    {
        final CollisionSystem collision = pipeline();

        assertNull(collision.getMarkQuery());
        collision.setTiles(solids);
        assertSame(solids, collision.getTiles());
        final long id = jumper(8.0, FLOOR, SPEED, 0.0, false);
        run(60);

        assertEquals(8.0 + SPEED, transformables.get(id).getX(), SURFACE);
    }
}
