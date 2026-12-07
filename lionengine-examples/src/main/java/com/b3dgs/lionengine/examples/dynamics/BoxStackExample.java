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
package com.b3dgs.lionengine.examples.dynamics;

import com.b3dgs.lionengine.dynamics.BodyType;
import com.b3dgs.lionengine.dynamics.DynamicsSystem;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.ecs.WorldConfig;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A stack of ten boxes, a bouncing ball and a crate on a ramp, stepped by the rigid bodies of {@code dynamics}
 * (REQ-DYN-001, REQ-DYN-002, ADR-0221, ADR-0227).
 *
 * <p>
 * The game registers {@link Transformable} and {@link RigidBody} with their {@code TYPE} constants, adds
 * {@link TransformCaptureSystem} first and the {@link DynamicsSystem} at {@value DynamicsSystem#SLOT}, and gives each
 * object a body: its type, its shape in body coordinates and its materials; the {@link Transformable} holds the center
 * of mass, in meters with Y up. The ground is a row of solid tiles of one meter, the top at {@code y = 0}, from
 * {@code x = -}{@value #GROUND_HALF_WIDTH} to {@value #GROUND_HALF_WIDTH}: the game adapts its tiles to a
 * {@link ShapeQuery} with a few lines (a tile map is one already) and the system meets them as static boxes. Then:
 * </p>
 * <ul>
 * <li>{@value #BOXES} dynamic boxes of one meter stacked on the ground at {@code x = }{@value #STACK_X} stay at rest;
 * </li>
 * <li>a ball of radius {@value #BALL_RADIUS} m and restitution {@value #BALL_RESTITUTION}, dropped from
 * {@value #BALL_HEIGHT} m above the ground at {@code x = }{@value #BALL_X}, bounces to a quarter of that height (the
 * square of its restitution);</li>
 * <li>a crate of one meter on a static ramp of {@value #RAMP_ANGLE} degrees centered at
 * {@code x = }{@value #RAMP_X} slides down when the friction of the crate and the ramp is under the tangent of the
 * ramp angle, and stays otherwise.</li>
 * </ul>
 *
 * <p>
 * Each {@link #step()} is one {@code World.update} with the constant step. Everything is reused: no allocation per
 * step. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class BoxStackExample
{
    /** The constant step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** Boxes of the stack. */
    public static final int BOXES = 10;
    /** Horizontal coordinate of the stack, in meters. */
    public static final double STACK_X = 0.5;
    /** Radius of the ball, in meters. */
    public static final double BALL_RADIUS = 0.5;
    /** Height of the bottom of the ball above the ground at the start, in meters. */
    public static final double BALL_HEIGHT = 4.0;
    /** Restitution of the ball. */
    public static final double BALL_RESTITUTION = 0.5;
    /** Horizontal coordinate of the ball, in meters. */
    public static final double BALL_X = 4.5;
    /** Angle of the ramp, in degrees. */
    public static final double RAMP_ANGLE = 30.0;
    /** Horizontal coordinate of the center of the ramp, in meters. */
    public static final double RAMP_X = -8.0;
    /** Half width of the ground, in meters. */
    public static final int GROUND_HALF_WIDTH = 16;
    /** Half side of a box and of the crate, in meters. */
    private static final double HALF_SIDE = 0.5;
    /** Height of the center of the ramp, in meters. */
    private static final double RAMP_Y = 2.0;
    /** Half length of the ramp, in meters. */
    private static final double RAMP_HALF_LENGTH = 4.0;
    /** Half thickness of the ramp, in meters. */
    private static final double RAMP_HALF_THICKNESS = 0.25;

    /** The world. */
    private final World world = new World(new WorldConfig(16, 16));
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The rigid bodies. */
    private final TraitStorage<RigidBody> bodies = world.register(RigidBody.TYPE);
    /** The boxes of the stack, the lowest first. */
    private final long[] stack = new long[BOXES];
    /** The ball. */
    private final long ball;
    /** The crate. */
    private final long crate;
    /** The start of the crate along the ramp, in meters. */
    private final double crateStart;

    /**
     * Creates the world, the ground, the bodies and the systems, and flushes.
     *
     * @param crateFriction The friction of the crate and of the ramp, positive or zero.
     * @throws IllegalArgumentException If the friction is negative or not finite.
     */
    public BoxStackExample(double crateFriction)
    {
        super();
        final DynamicsSystem dynamics = new DynamicsSystem(world, transformables, bodies);
        final ShapeQuery ground = BoxStackExample::ground;
        dynamics.setShapeQuery(ground);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(dynamics, DynamicsSystem.SLOT);
        for (int i = 0; i < BOXES; i++)
        {
            stack[i] = create(STACK_X, HALF_SIDE + i);
            bodies.add(stack[i]).setShape(new OrientedBox(0.0, 0.0, HALF_SIDE, HALF_SIDE, 0.0));
        }
        ball = create(BALL_X, BALL_HEIGHT + BALL_RADIUS);
        final RigidBody bouncing = bodies.add(ball);
        bouncing.setShape(new Circle(0.0, 0.0, BALL_RADIUS));
        bouncing.setRestitution(BALL_RESTITUTION);
        final double cos = Math.cos(Math.toRadians(RAMP_ANGLE));
        final double sin = Math.sin(Math.toRadians(RAMP_ANGLE));
        final long ramp = create(RAMP_X, RAMP_Y);
        final RigidBody slope = bodies.add(ramp);
        slope.setShape(new OrientedBox(0.0, 0.0, RAMP_HALF_LENGTH, RAMP_HALF_THICKNESS, 0.0));
        slope.setType(BodyType.STATIC);
        slope.setAngle(RAMP_ANGLE);
        slope.setFriction(crateFriction);
        final double lift = RAMP_HALF_THICKNESS + HALF_SIDE;
        crate = create(RAMP_X - sin * lift, RAMP_Y + cos * lift);
        final RigidBody sliding = bodies.add(crate);
        sliding.setShape(new OrientedBox(0.0, 0.0, HALF_SIDE, HALF_SIDE, 0.0));
        sliding.setAngle(RAMP_ANGLE);
        sliding.setFriction(crateFriction);
        crateStart = along(RAMP_X - sin * lift, RAMP_Y + cos * lift);
        world.flush();
    }

    /**
     * Plays one step: capture, then the dynamics step.
     */
    public void step()
    {
        world.update(STEP_SECONDS);
    }

    /**
     * Returns the center of a box of the stack.
     *
     * @param index The box, {@code 0} for the lowest.
     * @return The position, reused by the world.
     * @throws ArrayIndexOutOfBoundsException If the index is outside {@code [0, BOXES)}.
     */
    public Transformable getBox(int index)
    {
        return transformables.get(stack[index]);
    }

    /**
     * Returns the height of the bottom of the ball above the ground.
     *
     * @return The height, in meters.
     */
    public double getBallHeight()
    {
        return transformables.get(ball).getY() - BALL_RADIUS;
    }

    /**
     * Returns the vertical velocity of the ball.
     *
     * @return The velocity, in meters per second, upward positive.
     */
    public double getBallVelocity()
    {
        return bodies.get(ball).getVelocityY();
    }

    /**
     * Returns how far the crate moved along the ramp since the start.
     *
     * @return The distance, in meters, up the ramp positive, down negative.
     */
    public double getCrateMove()
    {
        final Transformable center = transformables.get(crate);
        return along(center.getX(), center.getY()) - crateStart;
    }

    /**
     * Returns the angle of the crate.
     *
     * @return The angle, in degrees, in {@code [0, 360)}.
     */
    public double getCrateAngle()
    {
        return bodies.get(crate).getAngle();
    }

    /**
     * Creates an object with a position and a body of a type.
     *
     * @param x The center of mass horizontal coordinate, in meters.
     * @param y The center of mass vertical coordinate, in meters.
     * @return The object ID.
     */
    private long create(double x, double y)
    {
        final long id = world.create();
        final Transformable center = transformables.add(id);
        center.setPosition(x, y);
        center.setPreviousPosition(x, y);
        return id;
    }

    /**
     * Returns the coordinate of a point along the ramp, up the ramp positive.
     *
     * @param x The point horizontal coordinate, in meters.
     * @param y The point vertical coordinate, in meters.
     * @return The coordinate, in meters.
     */
    private static double along(double x, double y)
    {
        final double radians = Math.toRadians(RAMP_ANGLE);
        return x * Math.cos(radians) + y * Math.sin(radians);
    }

    /**
     * Finds the ground tiles overlapping an area, edges excluded: the cells of one meter of the row under
     * {@code y = 0}.
     *
     * @param area The area.
     * @param results The boxes receiving the tiles.
     * @return The number of tiles overlapping the area.
     */
    private static int ground(Box area, Box[] results)
    {
        int count = 0;
        if (Box.overlaps(-1.0, 0.0, area.getMinY(), area.getMaxY()))
        {
            final int first = Math.max(-GROUND_HALF_WIDTH, (int) Math.floor(area.getMinX()));
            final int last = Math.min(GROUND_HALF_WIDTH - 1, (int) Math.floor(area.getMaxX()));
            for (int column = first; column <= last; column++)
            {
                count += tile(column, area, results, count);
            }
        }
        return count;
    }

    /**
     * Writes a ground tile into the results if it overlaps an area horizontally, edges excluded.
     *
     * @param column The column of the tile, its left edge in meters.
     * @param area The area.
     * @param results The boxes receiving the tiles.
     * @param count The tiles already found.
     * @return {@code 1} if the tile overlaps the area, {@code 0} otherwise.
     */
    private static int tile(int column, Box area, Box[] results, int count)
    {
        final boolean found = Box.overlaps(column, column + 1.0, area.getMinX(), area.getMaxX());
        if (found && count < results.length)
        {
            results[count].set(column + HALF_SIDE, -HALF_SIDE, 1.0, 1.0);
        }
        return found ? 1 : 0;
    }
}
