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
package com.b3dgs.lionengine.examples.traits;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionRole;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.SolidContactListener;
import com.b3dgs.lionengine.traits.TileSide;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Crates pushed, stacked on and carried with the pushable objects of the standard {@code Collidable} trait and
 * {@code Collision} system (REQ-STD-017, ADR-0210).
 *
 * <p>
 * On a ground of tiles with a wall (a {@code ShapeQuery} of the example; a game gives its tile map), with gravity:
 * </p>
 * <ul>
 * <li>a pusher walking right at {@value #WALK_SPEED} m/s pushes a {@link CollisionRole#PUSHABLE} crate along the
 * ground, keeping its speed, until the wall at {@value #WALL_LEFT} m stops the crate, which then stops the pusher;</li>
 * <li>a second pusher pushes a crate into another one: the first crate stops against the second, which does not move
 * (no chain);</li>
 * <li>a climber falls onto the second crate and stands on it;</li>
 * <li>a crate stands on a moving plank, a {@link CollisionRole#PLATFORM} object going right at {@value #PLANK_SPEED}
 * m/s, and is carried with it.</li>
 * </ul>
 *
 * <p>
 * The contacts with the crates go to a {@link SolidContactListener}, the side of the mover that touches them. The
 * crates keep their own velocity, {@code 0}: they move only when pushed or carried. Headless; {@link #run(Log)} logs
 * where each one ends.
 * </p>
 *
 * @since 11.0.0
 */
public final class CrateExample
{
    /** The step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** The steps of {@link #run(Log)}: four seconds. */
    public static final int STEPS = 240;
    /** The gravity, in meters per second squared. */
    public static final double GRAVITY = -9.81;
    /** The size of a mover, in meters. */
    public static final double SIZE = 0.5;
    /** The size of a crate, in meters. */
    public static final double CRATE_SIZE = 1.0;
    /** The walking speed, in meters per second. */
    public static final double WALK_SPEED = 2.0;
    /** The left side of the wall, in meters. */
    public static final double WALL_LEFT = 8.0;
    /** The center X of the crate the second pusher pushes into the other one, in meters. */
    public static final double PUSHED_X = 13.0;
    /** The center X of the crate that is not pushed, in meters. */
    public static final double STILL_X = 15.0;
    /** The speed of the plank, in meters per second. */
    public static final double PLANK_SPEED = 1.0;
    /** The starting center X of the plank, in meters. */
    public static final double PLANK_X = 20.0;

    /** The starting center X of the crate pushed to the wall, in meters. */
    private static final double CRATE_X = 3.0;
    /** The starting center Y of the climber, in meters. */
    private static final double CLIMBER_Y = 3.0;
    /** The height of the plank center, in meters. */
    private static final double PLANK_Y = 1.0;
    /** The width of the plank, in meters. */
    private static final double PLANK_WIDTH = 2.0;
    /** The thickness of the plank, in meters. */
    private static final double THICKNESS = 0.25;
    /** The ground: its top at {@code y = 0}. */
    private static final Box GROUND = new Box(15.0, -0.5, 50.0, 1.0);
    /** The wall, three meters high. */
    private static final Box WALL = new Box(WALL_LEFT + 0.5, 1.5, 1.0, 3.0);
    /** The solid shapes. */
    private static final Box[] SHAPES =
    {
        GROUND, WALL
    };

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
    /** The jumpables, whose grounded flags the collision writes. */
    private final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
    /** The crate pushed to the wall. */
    private final long crate;
    /** The pusher of {@link #crate}. */
    private final long pusher;
    /** The crate pushed into the still one. */
    private final long pushed;
    /** The crate that is not pushed. */
    private final long still;
    /** The pusher of {@link #pushed}. */
    private final long second;
    /** The climber standing on {@link #still}. */
    private final long climber;
    /** The plank. */
    private final long plank;
    /** The crate on the plank. */
    private final long carried;
    /** The contacts of the pusher with its crate. */
    private int pushContacts;
    /** The contacts of the climber standing on its crate. */
    private int standContacts;

    /**
     * Creates the objects and the systems.
     */
    public CrateExample()
    {
        pusher = object(1.0, SIZE / 2.0, SIZE, CollisionRole.NONE);
        movables.get(pusher).setVelocity(WALK_SPEED, 0.0);
        crate = object(CRATE_X, CRATE_SIZE / 2.0, CRATE_SIZE, CollisionRole.PUSHABLE);
        second = object(PUSHED_X - 2.0, SIZE / 2.0, SIZE, CollisionRole.NONE);
        movables.get(second).setVelocity(WALK_SPEED, 0.0);
        pushed = object(PUSHED_X, CRATE_SIZE / 2.0, CRATE_SIZE, CollisionRole.PUSHABLE);
        still = object(STILL_X, CRATE_SIZE / 2.0, CRATE_SIZE, CollisionRole.PUSHABLE);
        climber = object(STILL_X, CLIMBER_Y, SIZE, CollisionRole.NONE);
        plank = object(PLANK_X, PLANK_Y, PLANK_WIDTH, CollisionRole.PLATFORM);
        collidables.get(plank).setSize(PLANK_WIDTH, THICKNESS);
        gravities.remove(plank);
        movables.get(plank).setVelocity(PLANK_SPEED, 0.0);
        carried = object(PLANK_X, PLANK_Y + THICKNESS / 2.0 + CRATE_SIZE / 2.0, CRATE_SIZE, CollisionRole.PUSHABLE);
        world.flush();
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        final CollisionSystem collision = new CollisionSystem(world,
                                                              transformables,
                                                              collidables,
                                                              movables,
                                                              jumpables,
                                                              CrateExample::queryLevel);
        collision.addSolidContactListener(new SolidContactListener()
        {
            @Override
            public void onSolidContact(long object, long solid, TileSide side)
            {
                count(object, solid, side);
            }
        });
        world.addSystem(collision, CollisionSystem.SLOT);
    }

    /**
     * Runs the example: {@link #STEPS} steps, then logs where each crate and mover ends.
     *
     * @param log The log, at level {@link LogLevel#INFO} or finer to see the objects.
     * @return The example after the steps.
     */
    public static CrateExample run(Log log)
    {
        final CrateExample level = new CrateExample();
        for (int i = 0; i < STEPS; i++)
        {
            level.step();
        }
        log.log(LogLevel.INFO, "Crate stopped at:", level.getX(level.getCrate()));
        log.log(LogLevel.INFO, "Pusher stopped at:", level.getX(level.getPusher()));
        log.log(LogLevel.INFO, "Pushed crate stopped at:", level.getX(level.getPushed()));
        log.log(LogLevel.INFO, "Still crate at:", level.getX(level.getStill()));
        log.log(LogLevel.INFO, "Climber standing at:", level.getY(level.getClimber()));
        log.log(LogLevel.INFO, "Carried crate at:", level.getX(level.getCarried()));
        return level;
    }

    /**
     * Plays one step: capture, gravity, movement, then the collision.
     */
    public void step()
    {
        world.update(STEP_SECONDS);
    }

    /**
     * Returns the crate pushed to the wall.
     *
     * @return The object ID.
     */
    public long getCrate()
    {
        return crate;
    }

    /**
     * Returns the pusher of the crate pushed to the wall.
     *
     * @return The object ID.
     */
    public long getPusher()
    {
        return pusher;
    }

    /**
     * Returns the crate pushed into the still one.
     *
     * @return The object ID.
     */
    public long getPushed()
    {
        return pushed;
    }

    /**
     * Returns the crate that is not pushed.
     *
     * @return The object ID.
     */
    public long getStill()
    {
        return still;
    }

    /**
     * Returns the pusher of the crate pushed into the still one.
     *
     * @return The object ID.
     */
    public long getSecond()
    {
        return second;
    }

    /**
     * Returns the climber standing on the still crate.
     *
     * @return The object ID.
     */
    public long getClimber()
    {
        return climber;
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
     * Returns the crate on the plank.
     *
     * @return The object ID.
     */
    public long getCarried()
    {
        return carried;
    }

    /**
     * Returns the center X of an object.
     *
     * @param id The object.
     * @return The position, in meters.
     */
    public double getX(long id)
    {
        return transformables.get(id).getX();
    }

    /**
     * Returns the center Y of an object.
     *
     * @param id The object.
     * @return The position, in meters.
     */
    public double getY(long id)
    {
        return transformables.get(id).getY();
    }

    /**
     * Returns the horizontal velocity of an object.
     *
     * @param id The object.
     * @return The velocity, in meters per second.
     */
    public double getVelocityX(long id)
    {
        return movables.get(id).getVelocityX();
    }

    /**
     * Tells whether a mover stands on something.
     *
     * @param id The mover.
     * @return {@code true} if the last step grounded it.
     */
    public boolean isGrounded(long id)
    {
        return jumpables.get(id).isGrounded();
    }

    /**
     * Returns the contacts of the pusher with the crate it pushes.
     *
     * @return The contacts of its right side, one per step while it pushes.
     */
    public int getPushContacts()
    {
        return pushContacts;
    }

    /**
     * Returns the contacts of the climber standing on the still crate.
     *
     * @return The floor contacts, one per step while it stands.
     */
    public int getStandContacts()
    {
        return standContacts;
    }

    /**
     * Counts a contact of a mover with an object.
     *
     * @param object The mover.
     * @param solid The object.
     * @param side The side of the mover.
     */
    private void count(long object, long solid, TileSide side)
    {
        if (object == pusher && solid == crate && side == TileSide.RIGHT)
        {
            pushContacts++;
        }
        else if (object == climber && solid == still && side == TileSide.FLOOR)
        {
            standContacts++;
        }
    }

    /**
     * Creates an object pulled by gravity, still until its velocity is set, not flushed.
     *
     * @param x The center X, in meters.
     * @param y The center Y, in meters.
     * @param size The width and the height, in meters.
     * @param role The role.
     * @return The object ID.
     */
    private long object(double x, double y, double size, CollisionRole role)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        movables.add(id);
        gravities.add(id).setAcceleration(GRAVITY);
        final Collidable collidable = collidables.add(id);
        collidable.setSize(size, size);
        collidable.setRole(role);
        jumpables.add(id);
        world.flush();
        return id;
    }

    /**
     * The solid shapes of the example: the ground and the wall.
     *
     * @param area The queried area.
     * @param results The boxes receiving the shapes overlapping the area.
     * @return The number of shapes overlapping the area, from {@code 0} to {@code 2}.
     */
    private static int queryLevel(Box area, Box[] results)
    {
        int count = 0;
        for (final Box shape : SHAPES)
        {
            if (shape.overlaps(area))
            {
                if (count < results.length)
                {
                    results[count].set(shape);
                }
                count++;
            }
        }
        return count;
    }
}
