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
package com.b3dgs.lionengine.showcase.demos.physics;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionRole;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.JumpSystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * What moves on the platforms: a runner, two crates, a lift and a plank.
 *
 * @since 11.0.0
 */
final class Course
{
    /** Number of crates. */
    static final int CRATE_COUNT = 2;
    /** Size of a crate, in meters. */
    static final double CRATE = 0.875;
    /** Width of a lift, in meters. */
    static final double LIFT_WIDTH = 2.0;
    /** Thickness of a lift, in meters. */
    static final double LIFT_HEIGHT = 0.3125;
    /** Width of the runner, in meters. */
    static final double WIDTH = 0.5;
    /** Height of the runner, in meters. */
    static final double HEIGHT = 0.85;

    /** Width of the map, in meters. */
    private static final double END = 20.0;
    /** Slot of what drives the lifts, before the movements. */
    private static final int SLOT = 2500;
    /** Speed of the runner, in meters per second. */
    private static final double SPEED = 5.0;
    /** Speed of a jump, in meters per second. */
    private static final double JUMP = 10.5;
    /** Gravity, in meters per second for each second. */
    private static final double GRAVITY = -24.0;
    /** Gravity of the Moon, in parts of the other. */
    private static final double MOON_GRAVITY = 0.35;
    /** First place of the runner, in meters. */
    private static final double START = 3.5;
    /** First place of the crates, in meters. */
    private static final double CRATE_X = 11.5;
    /** Distance between the crates, in meters. */
    private static final double APART = 1.6;
    /** Place of the lift, in meters. */
    private static final double LIFT_X = 16.0;
    /** Lowest place of the lift, in meters. */
    private static final double LOW = 1.2;
    /** Highest place of the lift, in meters. */
    private static final double HIGH = 4.85;
    /** Height of the plank, in meters. */
    private static final double PLANK_Y = 4.4;
    /** Left end of the way of the plank, in meters. */
    private static final double LEFT = 9.0;
    /** Right end of the way of the plank, in meters. */
    private static final double RIGHT = 13.5;
    /** Speed of the lifts, in meters per second. */
    private static final double SLOW = 1.5;

    /** The objects. */
    private final World world = new World();
    /** The places. */
    private final TraitStorage<Transformable> places = world.register(Transformable.TYPE);
    /** The speeds. */
    private final TraitStorage<Movable> speeds = world.register(Movable.TYPE);
    /** The weights. */
    private final TraitStorage<Gravity> weights = world.register(Gravity.TYPE);
    /** The shapes. */
    private final TraitStorage<Collidable> shapes = world.register(Collidable.TYPE);
    /** The jumps. */
    private final TraitStorage<Jumpable> jumps = world.register(Jumpable.TYPE);
    /** The crates. */
    private final long[] crates = new long[CRATE_COUNT];
    /** The runner. */
    private final long runner;
    /** The lift, solid on every side. */
    private final long lift;
    /** The plank, solid from above only. */
    private final long plank;
    /** Whether the gravity is the one of the Moon. */
    private boolean moon;

    /**
     * Creates what moves.
     *
     * @param map The ground.
     */
    Course(TileMap map)
    {
        super();

        lift = createLift(LIFT_X, LOW, CollisionRole.SOLID);
        speeds.get(lift).setVelocity(0.0, SLOW);
        plank = createLift(LEFT, PLANK_Y, CollisionRole.PLATFORM);
        speeds.get(plank).setVelocity(SLOW, 0.0);
        for (int i = 0; i < CRATE_COUNT; i++)
        {
            crates[i] = createBody(CRATE_X + i * APART, 2.0, CRATE, CRATE);
            shapes.get(crates[i]).setRole(CollisionRole.PUSHABLE);
        }
        runner = createBody(START, 2.0, WIDTH, HEIGHT);
        jumps.add(runner).setImpulse(JUMP);
        jumps.getStaged(runner).setVariableHeight(true);
        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(new GravitySystem(world));
        world.addSystem(new JumpSystem(world));
        world.addSystem(seconds -> drive(), SLOT);
        world.addSystem(new MovementSystem(world));
        final CollisionSystem collisions = new CollisionSystem(world);
        collisions.setTiles(map);
        world.addSystem(collisions);
        world.flush();
    }

    /**
     * Creates a lift.
     *
     * @param x The place, in meters.
     * @param y The place, in meters, up.
     * @param role The sides that stop.
     * @return The object.
     */
    private long createLift(double x, double y, CollisionRole role)
    {
        final long id = world.create();
        places.add(id).place(x, y);
        speeds.add(id);
        final Collidable shape = shapes.add(id);
        shape.setSize(LIFT_WIDTH, LIFT_HEIGHT);
        shape.setRole(role);
        world.flush();
        return id;
    }

    /**
     * Creates an object that falls.
     *
     * @param x The place, in meters.
     * @param y The place, in meters, up.
     * @param width The width, in meters.
     * @param height The height, in meters.
     * @return The object.
     */
    private long createBody(double x, double y, double width, double height)
    {
        final long id = world.create();
        places.add(id).place(x, y);
        speeds.add(id);
        weights.add(id).setAcceleration(GRAVITY);
        shapes.add(id).setSize(width, height);
        world.flush();
        return id;
    }

    /**
     * Turns the lifts at the ends of their ways.
     */
    private void drive()
    {
        final double y = places.get(lift).getY();
        final Movable up = speeds.get(lift);
        if (y >= HIGH && up.getVelocityY() > 0.0 || y <= LOW && up.getVelocityY() < 0.0)
        {
            up.setVelocity(0.0, -up.getVelocityY());
        }
        final double x = places.get(plank).getX();
        final Movable along = speeds.get(plank);
        if (x >= RIGHT && along.getVelocityX() > 0.0 || x <= LEFT && along.getVelocityX() < 0.0)
        {
            along.setVelocity(-along.getVelocityX(), 0.0);
        }
    }

    /**
     * Changes the gravity: the one of the game, or the one of the Moon.
     */
    void changeGravity()
    {
        moon = !moon;
        final double gravity = moon ? GRAVITY * MOON_GRAVITY : GRAVITY;
        weights.get(runner).setAcceleration(gravity);
        for (final long crate : crates)
        {
            weights.get(crate).setAcceleration(gravity);
        }
    }

    /**
     * Returns whether the gravity is the one of the Moon.
     *
     * @return {@code true} on the Moon.
     */
    boolean isMoon()
    {
        return moon;
    }

    /**
     * Moves everything.
     *
     * @param seconds The time of the step, in seconds.
     * @param run The run to the right, from {@code -1} to {@code 1}.
     * @param jumping Whether the jump is held.
     */
    void update(double seconds, double run, boolean jumping)
    {
        final Movable speed = speeds.get(runner);
        speed.setVelocity(run * SPEED, speed.getVelocityY());
        jumps.get(runner).setJumpHeld(jumping);
        world.update(seconds);
        final Transformable place = places.get(runner);
        place.setPosition(Math.clamp(place.getX(), WIDTH / 2.0, END - WIDTH / 2.0), place.getY());
    }

    /**
     * Returns the place of the runner.
     *
     * @return The place of its center.
     */
    Transformable getRunner()
    {
        return places.get(runner);
    }

    /**
     * Returns the speed of the runner.
     *
     * @return The speed.
     */
    Movable getSpeed()
    {
        return speeds.get(runner);
    }

    /**
     * Returns whether the runner stands on something.
     *
     * @return {@code true} if it does.
     */
    boolean isGrounded()
    {
        return jumps.get(runner).isGrounded();
    }

    /**
     * Returns the place of a crate.
     *
     * @param index The index of the crate.
     * @return The place of its center.
     */
    Transformable getCrate(int index)
    {
        return places.get(crates[index]);
    }

    /**
     * Returns the place of the lift.
     *
     * @return The place of its center.
     */
    Transformable getLift()
    {
        return places.get(lift);
    }

    /**
     * Returns the place of the plank.
     *
     * @return The place of its center.
     */
    Transformable getPlank()
    {
        return places.get(plank);
    }
}
