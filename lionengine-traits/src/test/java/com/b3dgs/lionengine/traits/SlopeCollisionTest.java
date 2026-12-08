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
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.SlopeListQuery;

/**
 * Tests of the floor slopes of {@link CollisionSystem}: walking up and down hills of 45 and 22.5 degrees from a flat
 * floor onto a plateau and back at steps of 1/30, 1/60 and 1/120 s, never stopped, grounded at each step, on the
 * highest floor within {@code 1e-9} m; landing from a jump; jumping through from below; walking through a high end;
 * boxes of 0.5 m and 1.5 m; swept, pushable and solid objects; the same result with the IDs reversed; and no
 * allocation (REQ-STD-018, ADR-0229 decision 3, ADR-0263).
 */
final class SlopeCollisionTest
{
    /** Gravity, in meters per second squared. */
    private static final double GRAVITY = -9.81;
    /** The step of the single-rate tests, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** The walking speed, in meters per second. */
    private static final double SPEED = 2.0;
    /** The small box size, in meters. */
    private static final double SMALL = 0.5;
    /** The large box size, in meters. */
    private static final double LARGE = 1.5;
    /** The tolerance on a surface, in meters. */
    private static final double SURFACE = 1.0E-9;
    /** The tolerance on a horizontal move, in meters. */
    private static final double MOVE = 1.0E-12;
    /** The top of the floor, in meters. */
    private static final double FLOOR = 1.0;
    /** The top of the plateaus, in meters. */
    private static final double PLATEAU = 2.0;
    /** The start of the walks, in meters. */
    private static final double START = 1.0;
    /** The turn of the walks, in meters. */
    private static final double TURN = 23.0;
    /** The left of the first plateau, in meters. */
    private static final double PLATEAU_45_MIN = 5.0;
    /** The right of the first plateau, in meters. */
    private static final double PLATEAU_45_MAX = 8.0;
    /** The left of the second plateau, in meters. */
    private static final double PLATEAU_22_MIN = 16.0;
    /** The right of the second plateau, in meters. */
    private static final double PLATEAU_22_MAX = 19.0;
    /** The center of the cells of row 1, in meters. */
    private static final double ROW_1 = 1.5;
    /** Half a height. */
    private static final double HALF_HEIGHT = 0.5;
    /** The X of the high end walked through, in meters. */
    private static final double HIGH_END = 26.0;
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
    /** The solid tiles: a floor of 32 tiles on row 0, a plateau at columns 5 to 7 and 16 to 18 on row 1. */
    private final TileGrid solids = new TileGrid(32, 8).fill(0, 0, 32, 1).fill(5, 1, 3, 1).fill(16, 1, 3, 1);
    /** The slopes of the hills, the suspended slope at column 10 of row 4 and the high end at column 26. */
    private final Slope[] hills =
    {
        new Slope(4.5, ROW_1, 1.0, 1.0, 0.0, 1.0), new Slope(8.5, ROW_1, 1.0, 1.0, 1.0, 0.0),
        new Slope(14.5, ROW_1, 1.0, 1.0, 0.0, 0.5), new Slope(15.5, ROW_1, 1.0, 1.0, 0.5, 1.0),
        new Slope(19.5, ROW_1, 1.0, 1.0, 1.0, 0.5), new Slope(20.5, ROW_1, 1.0, 1.0, 0.5, 0.0),
        new Slope(10.5, 4.5, 1.0, 1.0, 0.0, 1.0), new Slope(26.5, ROW_1, 1.0, 1.0, 1.0, 0.0)
    };
    /** The slope query. */
    private final SlopeListQuery slopes = new SlopeListQuery(hills);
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
    SlopeCollisionTest()
    {
        super();
    }

    /**
     * Adds the standard pipeline: capture, gravity, movement and collision with the solid tiles and the slopes.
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
        collision.setSlopeQuery(slopes);
        collision.addTileContactListener(recorder);
        world.addSystem(collision, CollisionSystem.SLOT);
        return collision;
    }

    /**
     * Creates a mover with gravity, its point (the middle of the bottom of its box) at a position, flushed.
     *
     * @param x The X of its point, in meters.
     * @param bottom The Y of its point, in meters.
     * @param size The size of its square box, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     * @return The object.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private long mover(double x, double bottom, double size, double velocityX, double velocityY)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, bottom + size * HALF_HEIGHT);
        transformable.setPreviousPosition(x, bottom + size * HALF_HEIGHT);
        transformable.setSize(size, size);
        movables.add(id).setVelocity(velocityX, velocityY);
        gravities.add(id).setAcceleration(GRAVITY);
        collidables.add(id).setSize(size, size);
        world.flush();
        return id;
    }

    /**
     * Creates a jumper: a mover with a {@link Jumpable}, flushed.
     *
     * @param x The X of its point, in meters.
     * @param bottom The Y of its point, in meters.
     * @param size The size of its square box, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     * @return The object.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private long jumper(double x, double bottom, double size, double velocityX, double velocityY)
    {
        final long id = mover(x, bottom, size, velocityX, velocityY);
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
     * Returns the X of the point of an object.
     *
     * @param id The object.
     * @return The X, in meters.
     */
    private double pointX(long id)
    {
        return transformables.get(id).getX() + collidables.get(id).getOffsetX();
    }

    /**
     * Returns the Y of the point of an object, the bottom of its box.
     *
     * @param id The object.
     * @return The Y, in meters.
     */
    private double pointY(long id)
    {
        final Collidable collidable = collidables.get(id);
        return transformables.get(id).getY() + collidable.getOffsetY() - collidable.getHeight() * HALF_HEIGHT;
    }

    /**
     * Returns the highest floor of the walks under a box: the floor, a plateau its box overlaps, the surface of a slope
     * of the hills under its point.
     *
     * @param x The X of its point, in meters.
     * @param size The width of its box, in meters.
     * @return The floor, in meters.
     */
    private double expected(double x, double size)
    {
        final double min = x - size * HALF_HEIGHT;
        final double max = x + size * HALF_HEIGHT;
        double floor = FLOOR;
        final boolean first = min < PLATEAU_45_MAX && max > PLATEAU_45_MIN;
        final boolean second = min < PLATEAU_22_MAX && max > PLATEAU_22_MIN;
        if (first || second)
        {
            floor = PLATEAU;
        }
        for (int i = 0; i < 6; i++)
        {
            final Slope slope = hills[i];
            if (x >= slope.getMinX() && x <= slope.getMaxX())
            {
                floor = Math.max(floor, slope.getSurfaceY(x));
            }
        }
        return floor;
    }

    /**
     * Walks a jumper over the two hills and back: never stopped on X, grounded at each step, its point on the highest
     * floor under it within {@code 1e-9} m (the slope surface under its point, a plateau its box overlaps).
     *
     * @param rate The steps per second.
     * @param size The size of its box, in meters.
     * @param swept {@code true} for a swept jumper.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "30, 0.5, false", "60, 0.5, false", "120, 0.5, false", "30, 1.5, false", "60, 1.5, false", "120, 1.5, false",
        "30, 0.5, true", "60, 0.5, true", "120, 0.5, true", "30, 1.5, true", "60, 1.5, true", "120, 1.5, true"
    })
    void testWalkOverHills(int rate, double size, boolean swept)
    {
        pipeline(solids);
        final long id = jumper(START, FLOOR, size, SPEED, 0.0);
        collidables.get(id).setSwept(swept);
        final double step = 1.0 / rate;

        final int forward = walk(id, step, SPEED, TURN);
        final Movable movable = movables.get(id);
        movable.setVelocity(-SPEED, movable.getVelocityY());
        final int backward = walk(id, step, -SPEED, START);

        assertTrue(forward > rate * 10, () -> "Steps: " + forward);
        assertTrue(backward > rate * 10, () -> "Steps: " + backward);
    }

    /**
     * Walks a jumper to a limit: at each step, never stopped on X, grounded, its point on the highest floor within
     * {@code 1e-9} m.
     *
     * @param id The jumper.
     * @param step The step, in seconds.
     * @param velocity Its horizontal velocity, in meters per second.
     * @param limit The X of its point to pass, in meters.
     * @return The steps walked.
     */
    private int walk(long id, double step, double velocity, double limit)
    {
        final double size = collidables.get(id).getWidth();
        int steps = 0;
        while (velocity > 0.0 ? pointX(id) < limit : pointX(id) > limit)
        {
            final double before = pointX(id);
            world.update(step);
            final double x = pointX(id);
            final int at = steps;
            assertTrue(jumpables.get(id).isGrounded(), () -> "Not grounded at step " + at + ", x " + x);
            assertEquals(velocity, movables.get(id).getVelocityX(), () -> "Stopped at step " + at);
            assertEquals(velocity * step, x - before, MOVE, () -> "Stopped at step " + at);
            assertEquals(expected(x, size), pointY(id), SURFACE, () -> "Off the floor at step " + at + ", x " + x);
            steps++;
        }
        return steps;
    }

    /**
     * A jumper falling onto a slope lands with its point on the surface, its vertical velocity set to {@code 0},
     * grounded, the contact below reported with the box of the slope.
     *
     * @param rate The steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testLand(int rate)
    {
        pipeline(solids);
        final long id = jumper(15.25, 4.0, SMALL, 0.0, 0.0);

        run(rate, 1.0 / rate);

        assertEquals(hills[3].getSurfaceY(15.25), pointY(id), SURFACE);
        assertEquals(0.0, movables.get(id).getVelocityY());
        assertTrue(jumpables.get(id).isGrounded());
        assertEquals(id + " FLOOR 15.5 1.5", contacts.get(contacts.size() - 1));
    }

    /**
     * A jumper jumping from the floor toward a hill lands on its slope, its path entering the surface from above while
     * it still rises (a jump shallower than the slope), then walks on, grounded.
     *
     * @param rate The steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testJumpOntoSlope(int rate)
    {
        pipeline(solids);
        final long id = jumper(3.5, FLOOR, SMALL, 6.0, 3.0);
        final double step = 1.0 / rate;
        boolean landed = false;
        for (int i = 0; i < rate && !landed; i++)
        {
            world.update(step);
            landed = jumpables.get(id).isGrounded();
        }
        final double x = pointX(id);

        assertTrue(landed);
        assertTrue(x > hills[0].getMinX() && x < hills[0].getMaxX(), () -> "x " + x);
        assertEquals(hills[0].getSurfaceY(x), pointY(id), SURFACE);
        assertTrue(movables.get(id).getVelocityY() >= 0.0);
    }

    /**
     * A jumper jumps through a slope from under it without being stopped, then lands on it from above.
     *
     * @param rate The steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testJumpThrough(int rate)
    {
        pipeline(solids);
        final long id = jumper(10.25, FLOOR, SMALL, 0.0, 9.0);
        final double step = 1.0 / rate;
        double highest = FLOOR;
        for (int i = 0; i < rate * 2; i++)
        {
            final double velocity = movables.get(id).getVelocityY();
            world.update(step);
            if (pointY(id) > highest)
            {
                assertEquals(velocity + GRAVITY * step, movables.get(id).getVelocityY(), MOVE);
                highest = pointY(id);
            }
        }
        final double surface = hills[6].getSurfaceY(10.25);
        final double apex = highest;

        assertTrue(apex > surface + SMALL, () -> "Highest: " + apex);
        assertEquals(surface, pointY(id), SURFACE);
        assertTrue(jumpables.get(id).isGrounded());
    }

    /**
     * A jumper walking on the floor into the high end of a slope walks through it, never stopped, standing on the floor
     * under the surface.
     */
    @Test
    void testWalkThroughHighEnd()
    {
        pipeline(solids);
        final long id = jumper(24.5, FLOOR, SMALL, SPEED, 0.0);
        boolean inside = false;
        for (int i = 0; i < 60; i++)
        {
            final double before = pointX(id);
            world.update(STEP);
            final double x = pointX(id);
            assertEquals(SPEED * STEP, x - before, MOVE);
            assertTrue(jumpables.get(id).isGrounded());
            if (x > HIGH_END && x < HIGH_END + HALF_HEIGHT)
            {
                assertEquals(FLOOR, pointY(id), SURFACE);
                inside = true;
            }
        }
        assertTrue(inside);
    }

    /**
     * A mover without {@link Jumpable} only lands on a slope: walking down it, it falls along it in small hops, never
     * under the surface, never stopped.
     */
    @Test
    void testWithoutJumpable()
    {
        pipeline(solids);
        final long id = mover(8.0, PLATEAU, SMALL, SPEED, 0.0);
        boolean above = false;
        for (int i = 0; i < 15; i++)
        {
            world.update(STEP);
            final double x = pointX(id);
            final double surface = expected(x, SMALL);
            assertTrue(pointY(id) >= surface - SURFACE, () -> "Under the surface at x " + x);
            above |= pointY(id) > surface + SURFACE;
        }
        assertTrue(above);
        assertEquals(SPEED, movables.get(id).getVelocityX());
    }

    /**
     * A swept mover falling too fast for the passes lands on the slope surface its point crosses, before the floor
     * under it.
     */
    @Test
    void testSweptFastFall()
    {
        pipeline(solids);
        final long id = jumper(15.5, 6.0, SMALL, 0.0, -100.0);
        collidables.get(id).setSwept(true);
        boolean landed = false;
        for (int i = 0; i < 10 && !landed; i++)
        {
            world.update(STEP);
            landed = jumpables.get(id).isGrounded();
        }

        assertTrue(landed);
        assertEquals(hills[3].getSurfaceY(15.5), pointY(id), SURFACE);
        assertEquals(0.0, movables.get(id).getVelocityY());
        assertEquals(id + " FLOOR 15.5 1.5", contacts.get(contacts.size() - 1));
    }

    /**
     * A pushable pushed up a slope by a walker follows the surface under its point.
     */
    @Test
    void testPushableFollows()
    {
        pipeline(solids);
        final long crate = mover(13.0, FLOOR, SMALL, 0.0, 0.0);
        collidables.get(crate).setRole(CollisionRole.PUSHABLE);
        final long walker = jumper(12.4, FLOOR, SMALL, SPEED, 0.0);
        world.flush();
        boolean climbed = false;
        for (int i = 0; i < 120 && pointX(crate) < 15.7; i++)
        {
            world.update(STEP);
            final double x = pointX(crate);
            assertEquals(expected(x, SMALL), pointY(crate), SURFACE, () -> "Crate off the floor at x " + x);
            climbed |= x > hills[3].getMinX();
        }

        assertTrue(climbed);
        assertEquals(SPEED, movables.get(walker).getVelocityX());
    }

    /**
     * The highest floor wins: a mover falls onto the top of a solid object above the slope surface, and onto the
     * surface above another one; a solid object is never moved by a slope.
     */
    @Test
    void testSolidObjects()
    {
        pipeline(solids);
        final long high = solidObject(4.25, 1.75);
        final long low = solidObject(15.25, 1.25);
        final long first = jumper(4.25, 4.0, SMALL, 0.0, 0.0);
        final long second = jumper(15.25, 4.0, SMALL, 0.0, 0.0);

        run(90, STEP);

        assertEquals(2.0, pointY(first), SURFACE);
        assertEquals(hills[3].getSurfaceY(15.25), pointY(second), SURFACE);
        assertEquals(1.75, transformables.get(high).getY());
        assertEquals(1.25, transformables.get(low).getY());
    }

    /**
     * Creates a solid object of 0.5 m with a {@link Movable} at rest, flushed.
     *
     * @param x The center X, in meters.
     * @param y The center Y, in meters.
     * @return The object.
     */
    private long solidObject(double x, double y)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        movables.add(id);
        final Collidable collidable = collidables.add(id);
        collidable.setSize(SMALL, SMALL);
        collidable.setRole(CollisionRole.SOLID);
        world.flush();
        return id;
    }

    /**
     * Slopes alone, without solid shapes, land a falling jumper.
     */
    @Test
    void testSlopesAlone()
    {
        pipeline(null);
        final long id = jumper(4.5, 4.0, SMALL, 0.0, 0.0);

        run(60, STEP);

        assertEquals(hills[0].getSurfaceY(4.5), pointY(id), SURFACE);
        assertTrue(jumpables.get(id).isGrounded());
    }

    /**
     * The walkers of a world give the same positions whatever the order of their IDs.
     */
    @Test
    void testIdsReversed()
    {
        final List<Double> forward = new SlopeCollisionTest().walk(false);
        final List<Double> reversed = new SlopeCollisionTest().walk(true);

        assertEquals(forward, reversed);
    }

    /**
     * Walks three jumpers of different sizes and directions for 3 s.
     *
     * @param reversed {@code true} to create them in the reverse order.
     * @return The positions of the walkers in the forward order, X then Y.
     */
    private List<Double> walk(boolean reversed)
    {
        pipeline(solids);
        final double[][] walkers =
        {
            {
                2.0, SMALL, SPEED
            },
            {
                12.0, LARGE, SPEED
            },
            {
                22.0, SMALL, -SPEED
            }
        };
        final long[] ids = new long[walkers.length];
        for (int i = 0; i < walkers.length; i++)
        {
            final int index = reversed ? walkers.length - 1 - i : i;
            ids[index] = jumper(walkers[index][0], FLOOR, walkers[index][1], walkers[index][2], 0.0);
        }
        run(180, STEP);
        final List<Double> positions = new ArrayList<>();
        for (final long id : ids)
        {
            positions.add(Double.valueOf(pointX(id)));
            positions.add(Double.valueOf(pointY(id)));
        }
        return positions;
    }

    /**
     * The slope query is {@code null} by default, then the one set; a system created without the tile storages
     * refuses it.
     */
    @Test
    void testAccessors()
    {
        final CollisionSystem collision = new CollisionSystem(world,
                                                              transformables,
                                                              collidables,
                                                              movables,
                                                              jumpables,
                                                              solids);
        assertNull(collision.getSlopeQuery());

        collision.setSlopeQuery(slopes);

        assertSame(slopes, collision.getSlopeQuery());

        collision.setSlopeQuery(null);

        assertNull(collision.getSlopeQuery());
        final CollisionSystem detection = new CollisionSystem(world, transformables, collidables);
        assertThrows(IllegalStateException.class, detection::getSlopeQuery);
        assertThrows(IllegalStateException.class, () -> detection.setSlopeQuery(slopes));
    }

    /**
     * Without slopes, a box under a slope cell is not lifted: the system meets the slopes only through its query.
     */
    @Test
    void testWithoutSlopes()
    {
        pipeline(solids).setSlopeQuery(null);
        final long id = jumper(4.5, 4.0, SMALL, 0.0, 0.0);

        run(90, STEP);

        assertEquals(FLOOR, pointY(id), SURFACE);
        assertFalse(contacts.isEmpty());
    }

    /**
     * Walkers crossing the hills back and forth allocate nothing once warmed up.
     */
    @Test
    void testNoAllocation()
    {
        pipeline(solids).removeTileContactListener(recorder);
        for (int i = 0; i < 8; i++)
        {
            final double x = 2.0 + i * 2.5;
            final double size = i % 2 == 0 ? SMALL : LARGE;
            final long id = jumper(x, expected(x, size), size, SPEED, 0.0);
            collidables.get(id).setSwept(i % 4 == 1);
        }
        final Query walking = world.createQuery(movables, jumpables);
        world.addSystem(stepSeconds -> bounce(walking), 4500);
        world.flush();
        run(600, STEP);

        final long allocated = AllocationMeasure.steadyState(() -> run(600, STEP), ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * Turns the walkers back at the ends of the walks.
     *
     * @param walking The walkers.
     */
    private void bounce(Query walking)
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
        }
    }

    /**
     * The contact below a slope is reported once per step with the box of its cell.
     */
    @Test
    void testContactBox()
    {
        pipeline(solids);
        final long id = jumper(8.5, 4.0, SMALL, 0.0, 0.0);
        run(60, STEP);
        contacts.clear();

        world.update(STEP);

        assertEquals(List.of(id + " FLOOR 8.5 1.5"), contacts);
        assertEquals(hills[1].getSurfaceY(8.5), pointY(id), SURFACE);
    }
}
