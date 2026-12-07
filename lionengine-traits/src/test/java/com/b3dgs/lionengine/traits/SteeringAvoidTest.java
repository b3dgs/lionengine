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

import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.RayCaster;
import com.b3dgs.lionengine.physics.ShapeQuery;

/**
 * Test {@link Steering#avoid(RayCaster, ShapeQuery, CollisionSystem, int, double, double, double)}: the change of
 * velocity at the nearest hit of the solid shapes and the objects, the heading and the length of the ray, nothing on a
 * miss or a normal of {@code (0, 0)}, the ray starting outside the box of the object, and the refusals (REQ-STD-020,
 * ADR-0210, ADR-0262).
 */
final class SteeringAvoidTest
{
    /** Tolerance of the checks of a {@code double}. */
    private static final double EPSILON = 1.0E-9;
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** The maximum speed of the object, in meters per second. */
    private static final double SPEED = 2.0;
    /** The layer of the steered object. */
    private static final int OBJECT_LAYER = 1;
    /** The layer of the obstacles. */
    private static final int OBSTACLE_LAYER = 2;
    /** The seed of the random places. */
    private static final long SEED = 42L;
    /** The random places of an object. */
    private static final int RANDOM_PLACES = 50;
    /** The gap between the box of the object and its ring of walls, in meters. */
    private static final double GAP = 1.0;
    /** Shapes that are never met. */
    private static final ShapeQuery NO_SHAPES = (area, results) -> 0;

    /** The world. */
    private final World world = new World();
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The movables. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The steerers. */
    private final TraitStorage<Steerer> steerers = world.register(Steerer.TYPE);
    /** The collidables. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The collision system, holding the objects the rays meet. */
    private final CollisionSystem collision = new CollisionSystem(world, transformables, collidables);
    /** The caster of the solid shapes. */
    private final RayCaster caster = new RayCaster();
    /** The steering under test. */
    private final Steering steering = new Steering();

    /**
     * Creates the test: the collision system is added to the world.
     */
    SteeringAvoidTest()
    {
        world.addSystem(collision, CollisionSystem.SLOT);
    }

    /**
     * A solid shape ahead: {@code Δv = s * (1 - f) * n}, the ray from the edge of the box of the object, of length
     * {@code |v| * lookAhead} above the minimum.
     */
    @Test
    void testShape()
    {
        final long object = add(0.0, 0.0, SPEED, 0.0);
        step();

        avoid(object, new Walls(new Box(2.0, 0.0, 1.0, 4.0)), 1.0, 0.5);

        assertVelocity(object, SPEED - SPEED * 0.5, 0.0);
    }

    /**
     * An object ahead in the mask: the same change; the steered object, in the mask too, is never met.
     */
    @Test
    void testObject()
    {
        final long object = add(0.0, 0.0, SPEED, 0.0);
        obstacle(2.0, 0.0, 1.0, 4.0);
        step();

        avoid(object, NO_SHAPES, 1.0, 0.5);

        assertVelocity(object, SPEED - SPEED * 0.5, 0.0);
    }

    /**
     * The nearest of the shape and the object is avoided, with its own normal.
     */
    @Test
    void testNearest()
    {
        final long object = add(0.0, 0.0, SPEED, 0.0);
        circle(1.5, 0.25, 0.5);
        step();

        avoid(object, new Walls(new Box(2.0, 0.0, 1.0, 4.0)), 1.0, 0.5);

        final double offset = Math.sqrt(0.5 * 0.5 - 0.25 * 0.25);
        final double fraction = (1.5 - offset - 0.5) / 2.0;
        assertVelocity(object, SPEED + SPEED * (1.0 - fraction) * -offset / 0.5, SPEED * (1.0 - fraction) * -0.5);

        movables.get(object).setVelocity(SPEED, 0.0);
        avoid(object, new Walls(new Box(1.25, 0.0, 0.5, 4.0)), 1.0, 0.5);

        assertVelocity(object, SPEED - SPEED * 0.75, 0.0);
    }

    /**
     * Nothing ahead within the length, or an object out of the mask: nothing changes.
     */
    @Test
    void testMiss()
    {
        final long object = add(0.0, 0.0, SPEED, 0.0);
        obstacle(2.0, 0.0, 1.0, 4.0);
        step();

        avoid(object, new Walls(new Box(3.5, 0.0, 1.0, 4.0)), 1.0, 0.5, OBJECT_LAYER);
        assertVelocity(object, SPEED, 0.0);

        avoid(object, new Walls(new Box(-2.0, 0.0, 1.0, 4.0)), 1.0, 0.5, OBJECT_LAYER);
        assertVelocity(object, SPEED, 0.0);
    }

    /**
     * A shape or an object that touches the box of the object contains the origin of the ray: it is met at
     * {@code 0} with a normal of {@code (0, 0)}, and nothing changes.
     */
    @Test
    void testZeroNormal()
    {
        final long object = add(0.0, 0.0, SPEED, 0.0);
        step();

        avoid(object, new Walls(new Box(1.0, 0.0, 1.0, 4.0)), 1.0, 0.5);
        assertVelocity(object, SPEED, 0.0);

        obstacle(1.0, 0.0, 1.0, 4.0);
        step();
        avoid(object, new Walls(new Box(2.0, 0.0, 1.0, 4.0)), 1.0, 0.5);
        assertVelocity(object, SPEED, 0.0);
    }

    /**
     * At rest the heading is {@code +X} and the ray has the minimum length; the length is {@code |v| * lookAhead}
     * above it.
     */
    @Test
    void testHeadingAndLength()
    {
        final long object = add(0.0, 0.0, 0.0, 0.0);
        step();
        final Walls walls = new Walls(new Box(2.0, 0.0, 1.0, 4.0), new Box(-2.0, 0.0, 1.0, 4.0));

        avoid(object, walls, 1.0, 2.0);
        assertVelocity(object, -SPEED * 0.5, 0.0);

        movables.get(object).setVelocity(1.0, 0.0);
        avoid(object, walls, 0.5, 0.0);
        assertVelocity(object, 1.0, 0.0);

        avoid(object, walls, 2.0, 0.0);
        assertVelocity(object, 1.0 - SPEED * 0.5, 0.0);

        movables.get(object).setVelocity(0.0, -1.0);
        avoid(object, new Walls(new Box(0.0, -2.0, 4.0, 1.0)), 2.0, 0.0);
        assertVelocity(object, 0.0, -1.0 + SPEED * 0.5);
    }

    /**
     * The ray starts outside the box of the object: an object whose box or circle collidable fills its box, in the
     * mask, never meets itself, whatever its place, size and heading, so the wall it heads to is avoided (from the
     * exact edge, the rounding of the place puts the origin inside the circle for about two in five headings along an
     * axis).
     */
    @Test
    void testNeverItself()
    {
        final long object = add(0.0, 0.0, 0.0, 0.0);
        world.flush();
        final double[] places =
        {
            0.0, 0.0, 0.1, 0.7, -0.3, 1234.567, 98_765.4321, -0.001, -7.3, -11.9
        };
        final double[] sizes =
        {
            1.0, 1.0, 0.3, 0.3, 2.0, 0.5, 0.1, 1.7
        };
        for (int place = 0; place < places.length; place += 2)
        {
            for (int size = 0; size < sizes.length; size += 2)
            {
                checkNeverItself(object, places[place], places[place + 1], sizes[size], sizes[size + 1]);
            }
        }
        final SplittableRandom random = new SplittableRandom(SEED);
        for (int i = 0; i < RANDOM_PLACES; i++)
        {
            final double x = (random.nextDouble() - 0.5) * Math.pow(10.0, random.nextInt(6));
            final double y = (random.nextDouble() - 0.5) * Math.pow(10.0, random.nextInt(6));
            final double size = 0.05 + random.nextDouble() * 3.0;
            checkNeverItself(object, x, y, size, size);
        }
    }

    /**
     * The arguments are checked before the state, and nothing changes on a refusal.
     */
    @Test
    void testRefusals()
    {
        final long object = add(0.0, 0.0, SPEED, 0.0);
        step();
        final int mask = Collidable.ALL_LAYERS;

        assertThrows(IllegalArgumentException.class,
                     () -> steering.avoid(null, NO_SHAPES, collision, mask, 1.0, 0.5, 1.0));
        assertThrows(IllegalStateException.class,
                     () -> steering.avoid(caster, NO_SHAPES, collision, mask, 1.0, 0.5, 1.0));

        start(object);
        assertThrows(IllegalArgumentException.class,
                     () -> steering.avoid(null, NO_SHAPES, collision, mask, 1.0, 0.5, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.avoid(caster, null, collision, mask, 1.0, 0.5, 1.0));
        assertThrows(IllegalArgumentException.class, () -> steering.avoid(caster, NO_SHAPES, null, mask, 1.0, 0.5, 1.0));
        assertThrows(IllegalArgumentException.class,
                     () -> steering.avoid(caster, NO_SHAPES, collision, mask, -1.0, 0.5, 1.0));
        assertThrows(IllegalArgumentException.class,
                     () -> steering.avoid(caster, NO_SHAPES, collision, mask, Double.NaN, 0.5, 1.0));
        assertThrows(IllegalArgumentException.class,
                     () -> steering.avoid(caster, NO_SHAPES, collision, mask, 1.0, -0.5, 1.0));
        assertThrows(IllegalArgumentException.class,
                     () -> steering.avoid(caster, NO_SHAPES, collision, mask, 1.0, Double.POSITIVE_INFINITY, 1.0));
        assertThrows(IllegalArgumentException.class,
                     () -> steering.avoid(caster, NO_SHAPES, collision, mask, 1.0, 0.5, -1.0));
        steering.apply();
        assertVelocity(object, SPEED, 0.0);

        movables.get(object).setMaxSpeed(Double.POSITIVE_INFINITY);
        start(object);
        assertThrows(IllegalStateException.class,
                     () -> steering.avoid(caster, NO_SHAPES, collision, mask, 1.0, 0.5, 1.0));
    }

    /**
     * Places the object in a ring of walls, its collidable a box then a circle filling its box, and checks that every
     * heading meets a wall: had the ray met the object itself, at {@code 0} with a normal of {@code (0, 0)}, it would
     * hide the wall and change nothing.
     *
     * @param object The id of the object, flushed.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param width The width of its box, in meters.
     * @param height The height of its box, in meters.
     */
    private void checkNeverItself(long object, double x, double y, double width, double height)
    {
        final Transformable transformable = transformables.get(object);
        transformable.setPosition(x, y);
        transformable.setSize(width, height);
        final Collidable collidable = collidables.get(object);
        collidable.setSize(width, height);
        final double ringX = width * 0.5 + GAP + 0.5;
        final double ringY = height * 0.5 + GAP + 0.5;
        final Walls ring = new Walls(new Box(x - ringX, y, 1.0, ringY * 2.0 + 1.0),
                                     new Box(x + ringX, y, 1.0, ringY * 2.0 + 1.0),
                                     new Box(x, y - ringY, ringX * 2.0 + 1.0, 1.0),
                                     new Box(x, y + ringY, ringX * 2.0 + 1.0, 1.0));
        step();
        checkHeadings(object, ring);
        collidable.setRadius(Math.min(width, height) * 0.5);
        step();
        checkHeadings(object, ring);
    }

    /**
     * Checks that the avoidance turns the object from a wall of its ring for headings all around, the axes and the
     * diagonals included.
     *
     * @param object The id of the object, flushed, alone.
     * @param ring The walls around the object, within the length of the ray.
     */
    private void checkHeadings(long object, Walls ring)
    {
        final Movable movable = movables.get(object);
        final Transformable transformable = transformables.get(object);
        for (int degrees = 0; degrees < 360; degrees += 5)
        {
            final double angle = Math.toRadians(degrees);
            final double velocityX = Math.cos(angle) * 1.5;
            final double velocityY = Math.sin(angle) * 1.5;
            movable.setVelocity(velocityX, velocityY);
            avoid(object, ring, 2.0, 1.0);
            final double changeX = movable.getVelocityX() - velocityX;
            final double changeY = movable.getVelocityY() - velocityY;
            final int heading = degrees;
            assertTrue(changeX * changeX + changeY * changeY > 0.0,
                       () -> "Met itself at " + transformable.getX() + ", " + transformable.getY() + " heading " + heading);
        }
    }

    /**
     * Adds the steered object: a box of 1 meter, its collidable of the same size in {@link #OBJECT_LAYER}, pending
     * until the next flush.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     * @return The id of the object.
     */
    private long add(double x, double y, double velocityX, double velocityY)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setSize(1.0, 1.0);
        final Movable movable = movables.add(id);
        movable.setMaxSpeed(SPEED);
        movable.setVelocity(velocityX, velocityY);
        steerers.add(id);
        final Collidable collidable = collidables.add(id);
        collidable.setSize(1.0, 1.0);
        collidable.setLayer(OBJECT_LAYER);
        return id;
    }

    /**
     * Adds an obstacle: a box collidable in {@link #OBSTACLE_LAYER}, pending until the next flush.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param width The width, in meters.
     * @param height The height, in meters.
     * @return The id of the obstacle.
     */
    private long obstacle(double x, double y, double width, double height)
    {
        final long id = world.create();
        transformables.add(id).setPosition(x, y);
        final Collidable collidable = collidables.add(id);
        collidable.setSize(width, height);
        collidable.setLayer(OBSTACLE_LAYER);
        return id;
    }

    /**
     * Adds a round obstacle: a circle collidable in {@link #OBSTACLE_LAYER}, pending until the next flush.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param radius The radius, in meters.
     */
    private void circle(double x, double y, double radius)
    {
        final long id = world.create();
        transformables.add(id).setPosition(x, y);
        final Collidable collidable = collidables.add(id);
        collidable.setRadius(radius);
        collidable.setLayer(OBSTACLE_LAYER);
    }

    /**
     * Flushes the pending objects and plays a step: the collision system keeps the shapes of the objects, which do not
     * move.
     */
    private void step()
    {
        world.flush();
        world.update(STEP);
    }

    /**
     * Starts the steering of an object.
     *
     * @param id The id of the object, flushed.
     */
    private void start(long id)
    {
        steering.start(transformables.get(id), movables.get(id), steerers.get(id), STEP);
    }

    /**
     * Steers an object with the avoidance alone, every layer in the mask, then applies it.
     *
     * @param id The id of the object, flushed.
     * @param shapes The solid shapes.
     * @param lookAhead The time ahead, in seconds.
     * @param minimum The minimum length, in meters.
     */
    private void avoid(long id, ShapeQuery shapes, double lookAhead, double minimum)
    {
        avoid(id, shapes, lookAhead, minimum, Collidable.ALL_LAYERS);
    }

    /**
     * Steers an object with the avoidance alone, then applies it.
     *
     * @param id The id of the object, flushed.
     * @param shapes The solid shapes.
     * @param lookAhead The time ahead, in seconds.
     * @param minimum The minimum length, in meters.
     * @param mask The layers of the objects met.
     */
    private void avoid(long id, ShapeQuery shapes, double lookAhead, double minimum, int mask)
    {
        start(id);
        steering.avoid(caster, shapes, collision, mask, lookAhead, minimum, 1.0);
        steering.apply();
    }

    /**
     * Checks the velocity of an object.
     *
     * @param id The id of the object, flushed.
     * @param velocityX The expected horizontal velocity, in meters per second.
     * @param velocityY The expected vertical velocity, in meters per second.
     */
    private void assertVelocity(long id, double velocityX, double velocityY)
    {
        final Movable movable = movables.get(id);
        assertEquals(velocityX, movable.getVelocityX(), EPSILON);
        assertEquals(velocityY, movable.getVelocityY(), EPSILON);
    }

    /**
     * Solid shapes: the boxes overlapping the queried area, in their order.
     */
    private static final class Walls implements ShapeQuery
    {
        /** The boxes. */
        private final Box[] boxes;

        /**
         * Creates the shapes.
         *
         * @param boxes The boxes, kept.
         */
        Walls(Box... boxes)
        {
            this.boxes = boxes;
        }

        @Override
        public int query(Box area, Box[] results)
        {
            int count = 0;
            for (final Box box : boxes)
            {
                if (box.overlaps(area))
                {
                    if (count < results.length)
                    {
                        results[count].set(box);
                    }
                    count++;
                }
            }
            return count;
        }
    }
}
