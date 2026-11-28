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

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionListener;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.JumpSystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Lifetime;
import com.b3dgs.lionengine.traits.LifetimeSystem;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The world of {@link PipelineExample}: the five standard systems together, at their slots, with game systems between
 * them (REQ-STD-001 to REQ-STD-008, REQ-STD-010, ADR-0030, ADR-0034, ADR-0080 to ADR-0085).
 *
 * <p>
 * The game registers the six standard trait types and adds, in slot order: {@link TransformCaptureSystem} first, its
 * own pad system at {@value #PAD_SLOT} (input and intent, below 1000), {@link JumpSystem} at
 * {@value JumpSystem#SLOT}, {@link GravitySystem} at {@value GravitySystem#SLOT}, {@link MovementSystem} at
 * {@value MovementSystem#SLOT}, {@link CollisionSystem} at {@value CollisionSystem#SLOT} with the tiles given at
 * creation, its own spark system at {@value #SPARK_SLOT} (a reaction to collisions, between 4000 and 5000) and
 * {@link LifetimeSystem} at {@value LifetimeSystem#SLOT}. The flush ending each step applies the structural changes.
 * </p>
 *
 * <p>
 * The scene, on a floor whose top is at {@value Ground#FLOOR_TOP} m: a crate falls from {@value #CRATE_Y} m and lands;
 * a hero standing under a sensor (a trigger box, without {@link Movable}) jumps once the pad holds the jump, from
 * {@value #PRESS_SECONDS} s to {@value #RELEASE_SECONDS} s of simulated time; its box enters the sensor while
 * ascending and exits it while falling back, and the collision reports both events to this world, a
 * {@link CollisionListener}; at the enter, the spark system creates a spark at the sensor, with a {@link Lifetime} of
 * {@value #SPARK_SECONDS} s, removed at the flush of the step it expires. Meters, Y up, meters per second, seconds; the
 * steps are given by the caller, constant ({@link #update(double)}), so the scene runs the same with
 * {@code World.update} or a game loop.
 * </p>
 *
 * @since 11.0.0
 */
public final class Pipeline implements CollisionListener
{
    /** The constant step of {@link #step()}, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** The slot of the pad system. */
    public static final int PAD_SLOT = 500;
    /** The slot of the spark system. */
    public static final int SPARK_SLOT = 4500;
    /** Box size of every object, in meters. */
    public static final double SIZE = 0.5;
    /** Center Y of an object standing on the floor, in meters. */
    public static final double STANDING_Y = Ground.FLOOR_TOP + SIZE / 2.0;
    /** Hero center X, in meters. */
    public static final double HERO_X = 1.0;
    /** Sensor center Y, in meters: above the hero, within its jump. */
    public static final double SENSOR_Y = 2.5;
    /** Crate center X, in meters. */
    public static final double CRATE_X = 4.0;
    /** Crate starting center Y, in meters. */
    public static final double CRATE_Y = 3.0;
    /** Gravity, in meters per second squared, negative pulls down. */
    public static final double ACCELERATION = -10.0;
    /** Terminal velocity, in meters per second: under half of a box per step at 1/30 s. */
    public static final double TERMINAL_VELOCITY = 7.0;
    /** Jump impulse, in meters per second. */
    public static final double IMPULSE = 5.0;
    /** Simulated time the pad starts holding the jump, in seconds. */
    public static final double PRESS_SECONDS = 0.51;
    /** Simulated time the pad releases the jump, in seconds. */
    public static final double RELEASE_SECONDS = 1.51;
    /** Spark lifetime, in seconds. */
    public static final double SPARK_SECONDS = 0.25;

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
    /** The lifetimes. */
    private final TraitStorage<Lifetime> lifetimes = world.register(Lifetime.TYPE);
    /** The hero. */
    private final long hero = world.create();
    /** The sensor. */
    private final long sensor = world.create();
    /** The crate. */
    private final long crate = world.create();
    /** The collision system. */
    private final CollisionSystem collision;
    /** The spark, {@code 0} before the hero enters the sensor. */
    private long spark;
    /** Steps played. */
    private int steps;
    /** Simulated time, in seconds. */
    private double seconds;
    /** Enter events of the hero and the sensor. */
    private int enters;
    /** Exit events of the hero and the sensor. */
    private int exits;
    /** Step of the last enter, {@code 0} for none. */
    private int enterStep;
    /** Step of the last exit, {@code 0} for none. */
    private int exitStep;

    /**
     * Creates the pipeline: the world, the hero, the sensor, the crate and the systems, flushed, with this world
     * listening to the collision events.
     *
     * @param tiles The solid tiles, a floor whose top is at {@value Ground#FLOOR_TOP} m under the objects, such as
     *            {@link Ground}.
     * @return The pipeline, before its first step.
     * @throws IllegalArgumentException If the tiles are {@code null}.
     */
    public static Pipeline create(ShapeQuery tiles)
    {
        if (tiles == null)
        {
            throw new IllegalArgumentException("Tiles are null");
        }
        final Pipeline pipeline = new Pipeline(tiles);
        pipeline.collision.addListener(pipeline);
        return pipeline;
    }

    /**
     * Creates the world, the hero, the sensor, the crate and the systems, and flushes.
     *
     * @param tiles The solid tiles.
     */
    private Pipeline(ShapeQuery tiles)
    {
        place(hero, HERO_X, STANDING_Y);
        fall(hero);
        collidables.add(hero).setSize(SIZE, SIZE);
        jumpables.add(hero).setImpulse(IMPULSE);
        place(sensor, HERO_X, SENSOR_Y);
        final Collidable box = collidables.add(sensor);
        box.setSize(SIZE, SIZE);
        box.setTrigger(true);
        place(crate, CRATE_X, CRATE_Y);
        fall(crate);
        collidables.add(crate).setSize(SIZE, SIZE);
        collision = new CollisionSystem(world, transformables, collidables, movables, jumpables, tiles);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(this::pad, PAD_SLOT);
        world.addSystem(new JumpSystem(world, movables, jumpables), JumpSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        world.addSystem(collision, CollisionSystem.SLOT);
        world.addSystem(stepSeconds -> sparkOnEnter(), SPARK_SLOT);
        world.addSystem(new LifetimeSystem(world, lifetimes), LifetimeSystem.SLOT);
        world.flush();
    }

    /**
     * Plays one step of {@link #STEP_SECONDS}.
     */
    public void step()
    {
        update(STEP_SECONDS);
    }

    /**
     * Plays one step: capture, pad, jump, gravity, movement, collision, spark, lifetime, flush. A game loop calls it
     * as its update callback, with its constant step.
     *
     * @param stepSeconds The constant step, in seconds, positive and finite (ADR-0017); at most 1/30 s, to keep the
     *            displacement per step under half of a box.
     */
    public void update(double stepSeconds)
    {
        world.update(stepSeconds);
    }

    @Override
    public void onEnter(long objectA, long objectB)
    {
        if (isSensorPair(objectA, objectB))
        {
            enters++;
            enterStep = steps;
        }
    }

    @Override
    public void onExit(long objectA, long objectB)
    {
        if (isSensorPair(objectA, objectB))
        {
            exits++;
            exitStep = steps;
        }
    }

    /**
     * Returns the world, for a game system or a probe added at another slot.
     *
     * @return The world.
     */
    public World getWorld()
    {
        return world;
    }

    /**
     * Returns the collision system.
     *
     * @return The collision system, with its pairs of the last step.
     */
    public CollisionSystem getCollision()
    {
        return collision;
    }

    /**
     * Returns the steps played.
     *
     * @return The steps played, from {@code 0}, counted by the pad system.
     */
    public int getSteps()
    {
        return steps;
    }

    /**
     * Returns the hero position.
     *
     * @return The hero transformable.
     */
    public Transformable getHero()
    {
        return transformables.get(hero);
    }

    /**
     * Returns the hero velocity.
     *
     * @return The hero movable.
     */
    public Movable getHeroMovable()
    {
        return movables.get(hero);
    }

    /**
     * Returns the hero jump.
     *
     * @return The hero jumpable, with its grounded flag.
     */
    public Jumpable getHeroJumpable()
    {
        return jumpables.get(hero);
    }

    /**
     * Returns the crate position.
     *
     * @return The crate transformable.
     */
    public Transformable getCrate()
    {
        return transformables.get(crate);
    }

    /**
     * Returns the crate velocity.
     *
     * @return The crate movable.
     */
    public Movable getCrateMovable()
    {
        return movables.get(crate);
    }

    /**
     * Returns the spark.
     *
     * @return The spark ID, {@code 0} before the hero enters the sensor; stale once the spark expired.
     */
    public long getSpark()
    {
        return spark;
    }

    /**
     * Tells whether the spark is alive.
     *
     * @return {@code true} from the step after its creation to the step it expires, included.
     */
    public boolean isSparkAlive()
    {
        return spark != 0L && world.isAlive(spark);
    }

    /**
     * Returns the enter events of the hero and the sensor.
     *
     * @return The number of enter events.
     */
    public int getEnters()
    {
        return enters;
    }

    /**
     * Returns the exit events of the hero and the sensor.
     *
     * @return The number of exit events.
     */
    public int getExits()
    {
        return exits;
    }

    /**
     * Returns the step of the last enter of the hero in the sensor.
     *
     * @return The step, {@code 0} for none.
     */
    public int getEnterStep()
    {
        return enterStep;
    }

    /**
     * Returns the step of the last exit of the hero from the sensor.
     *
     * @return The step, {@code 0} for none.
     */
    public int getExitStep()
    {
        return exitStep;
    }

    /**
     * Returns the number of objects.
     *
     * @return The live objects: the hero, the sensor, the crate and the spark while it lives.
     */
    public int getObjectCount()
    {
        return world.getObjectCount();
    }

    /**
     * Tells whether the pad holds the jump at a simulated time.
     *
     * @param time The simulated time at the end of the step, in seconds.
     * @return {@code true} from {@link #PRESS_SECONDS} included to {@link #RELEASE_SECONDS} excluded.
     */
    public static boolean isHeld(double time)
    {
        return time >= PRESS_SECONDS && time < RELEASE_SECONDS;
    }

    /**
     * Places an object, its previous position too, with the box size.
     *
     * @param id The object.
     * @param x The center X, in meters.
     * @param y The center Y, in meters.
     */
    private void place(long id, double x, double y)
    {
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        transformable.setSize(SIZE, SIZE);
    }

    /**
     * Gives an object a velocity and the gravity.
     *
     * @param id The object.
     */
    private void fall(long id)
    {
        movables.add(id);
        final Gravity gravity = gravities.add(id);
        gravity.setAcceleration(ACCELERATION);
        gravity.setTerminalVelocity(TERMINAL_VELOCITY);
    }

    /**
     * Counts the step and writes the jump held flag of the hero from the simulated time.
     *
     * @param stepSeconds The step, in seconds.
     */
    private void pad(double stepSeconds)
    {
        steps++;
        seconds += stepSeconds;
        jumpables.get(hero).setJumpHeld(isHeld(seconds));
    }

    /**
     * Creates the spark at the sensor at the step of an enter; the creation applies at the flush.
     */
    private void sparkOnEnter()
    {
        if (enterStep == steps)
        {
            spark = world.create();
            final Transformable transformable = transformables.add(spark);
            final Transformable at = transformables.get(sensor);
            transformable.setPosition(at.getX(), at.getY());
            transformable.setPreviousPosition(at.getX(), at.getY());
            lifetimes.add(spark).setDuration(SPARK_SECONDS);
        }
    }

    /**
     * Tells whether a pair is the hero and the sensor.
     *
     * @param objectA The lower object ID.
     * @param objectB The higher object ID.
     * @return {@code true} for the hero and the sensor.
     */
    private boolean isSensorPair(long objectA, long objectB)
    {
        return objectA == hero && objectB == sensor;
    }
}
