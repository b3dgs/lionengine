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
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.physics.RayHit;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A guard who looks for an intruder hidden behind a plank: the line of sight over the objects of the kinematic
 * collision and the rigid bodies, and a shot that crosses no wall (REQ-DYN-001, REQ-STD-015, ADR-0476).
 *
 * <p>
 * The eye of the guard is at {@code (0, }{@value #EYE_Y}{@code )}. The intruder, at {@code x = }{@value #INTRUDER_X},
 * has a {@link Collidable}: {@link CollisionSystem#castRay(double, double, double, double, int, RayHit)} meets it. The
 * plank at {@code x = }{@value #PLANK_X}, standing on its end, and the wall behind the intruder, at {@code x =
 * }{@value #WALL_X}, are rigid bodies only: {@link DynamicsSystem#castRay(double, double, double, double, int, RayHit)}
 * meets them, by their real shape. {@link #look()} casts the same ray with both and keeps the lowest fraction, so the
 * plank hides the intruder until {@link #push()} makes it fall.
 * </p>
 *
 * <p>
 * {@link #shoot()} fires a ball at {@value #SHOT_SPEED} m/s, two meters per step, over the intruder at the thin wall: a
 * body made swept by {@link RigidBody#setSwept(boolean)}, which stops at the wall instead of passing through it.
 * Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class PlankCoverExample
{
    /** The constant step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** Height of the eye of the guard, in meters. */
    public static final double EYE_Y = 1.0;
    /** Horizontal coordinate of the plank, in meters. */
    public static final double PLANK_X = 3.0;
    /** Horizontal coordinate of the intruder, in meters. */
    public static final double INTRUDER_X = 7.0;
    /** Horizontal coordinate of the wall, in meters. */
    public static final double WALL_X = 9.0;
    /** Speed of the shot, in meters per second. */
    public static final double SHOT_SPEED = 120.0;
    /** Radius of the shot, in meters. */
    public static final double SHOT_RADIUS = 0.05;
    /** Half thickness of the plank and of the wall, in meters. */
    public static final double HALF_THICKNESS = 0.05;
    /** Half height of the plank, in meters. */
    private static final double PLANK_HALF_HEIGHT = 0.8;
    /** Half height of the wall, in meters. */
    private static final double WALL_HALF_HEIGHT = 3.0;
    /** Size of the intruder, in meters. */
    private static final double INTRUDER_SIZE = 1.5;
    /** Impulse that makes the plank fall, in newton seconds. */
    private static final double PUSH_IMPULSE = 0.5;
    /** Height of the shot, in meters, over the intruder. */
    private static final double SHOT_Y = 2.5;
    /** Half width of the ground, in meters. */
    private static final double FLOOR_HALF_WIDTH = 20.0;
    /** The ground, a solid tile whose top is at zero. */
    private static final Box FLOOR = new Box(0.0, -0.5, FLOOR_HALF_WIDTH * 2.0, 1.0);

    /** The world. */
    private final World world = new World();
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The collidables. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The rigid bodies. */
    private final TraitStorage<RigidBody> bodies = world.register(RigidBody.TYPE);
    /** The dynamics. */
    private final DynamicsSystem dynamics = new DynamicsSystem(world);
    /** The collision. */
    private final CollisionSystem collision = new CollisionSystem(world);
    /** The nearest object. */
    private final RayHit hit = new RayHit();
    /** The nearest body. */
    private final RayHit bodyHit = new RayHit();
    /** The plank. */
    private final long plank;
    /** The intruder. */
    private final long intruder;
    /** The wall. */
    private final long wall;

    /**
     * Creates the ground, the plank, the intruder and the wall, and plays the first step.
     */
    public PlankCoverExample()
    {
        super();
        dynamics.setTiles(PlankCoverExample::ground);
        world.addSystem(dynamics);
        world.addSystem(collision);
        plank = create(PLANK_X, PLANK_HALF_HEIGHT);
        bodies.add(plank).setShape(new OrientedBox(0.0, 0.0, HALF_THICKNESS, PLANK_HALF_HEIGHT, 0.0));
        wall = create(WALL_X, WALL_HALF_HEIGHT);
        final RigidBody wallBody = bodies.add(wall);
        wallBody.setShape(new OrientedBox(0.0, 0.0, HALF_THICKNESS, WALL_HALF_HEIGHT, 0.0));
        wallBody.setType(BodyType.STATIC);
        intruder = create(INTRUDER_X, INTRUDER_SIZE / 2.0);
        collidables.add(intruder).setSize(INTRUDER_SIZE, INTRUDER_SIZE);
        world.flush();
        step();
    }

    /**
     * Plays one step.
     */
    public void step()
    {
        world.update(STEP_SECONDS);
    }

    /**
     * Looks to the right, up to the wall: casts the ray against the objects and against the bodies of the last step.
     *
     * @return The nearest of the two, {@link World#NO_OBJECT} if none; {@link #getHit()} tells where.
     */
    public long look()
    {
        final long object = collision.castRay(0.0, EYE_Y, WALL_X, 0.0, Collidable.ALL_LAYERS, hit);
        final long body = dynamics.castRay(0.0, EYE_Y, WALL_X, 0.0, Collidable.ALL_LAYERS, bodyHit);
        if (body != World.NO_OBJECT && (object == World.NO_OBJECT || bodyHit.getFraction() < hit.getFraction()))
        {
            hit.set(bodyHit);
            return body;
        }
        return object;
    }

    /**
     * Pushes the top of the plank to the left, where it falls.
     */
    public void push()
    {
        bodies.get(plank).applyImpulseAt(-PUSH_IMPULSE, 0.0, PLANK_X, PLANK_HALF_HEIGHT * 2.0);
    }

    /**
     * Fires a ball at the wall, over the intruder.
     *
     * @return The ball, whose position is given by {@link #getPosition(long)}.
     */
    public long shoot()
    {
        final long ball = create(0.0, SHOT_Y);
        final RigidBody body = bodies.add(ball);
        body.setShape(new Circle(0.0, 0.0, SHOT_RADIUS));
        body.setVelocity(SHOT_SPEED, 0.0);
        body.setSwept(true);
        world.flush();
        return ball;
    }

    /**
     * Returns the contact of the last look that met something.
     *
     * @return The contact, reused.
     */
    public RayHit getHit()
    {
        return hit;
    }

    /**
     * Returns the position of an object.
     *
     * @param id The object.
     * @return The position, reused by the world.
     */
    public Transformable getPosition(long id)
    {
        return transformables.get(id);
    }

    /**
     * Returns the plank.
     *
     * @return The object ID.
     */
    public long getPlank()
    {
        return plank;
    }

    /**
     * Returns the intruder.
     *
     * @return The object ID.
     */
    public long getIntruder()
    {
        return intruder;
    }

    /**
     * Returns the wall.
     *
     * @return The object ID.
     */
    public long getWall()
    {
        return wall;
    }

    /**
     * Creates an object at a place.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @return The object ID, pending until the flush.
     */
    private long create(double x, double y)
    {
        final long id = world.create();
        transformables.add(id).place(x, y);
        return id;
    }

    /**
     * Finds the ground if it overlaps an area.
     *
     * @param area The area.
     * @param results The boxes receiving the ground.
     * @return The number of shapes overlapping the area.
     */
    private static int ground(Box area, Box[] results)
    {
        final int count = FLOOR.overlaps(area) ? 1 : 0;
        if (count > 0 && results.length > 0)
        {
            results[0].set(FLOOR);
        }
        return count;
    }
}
