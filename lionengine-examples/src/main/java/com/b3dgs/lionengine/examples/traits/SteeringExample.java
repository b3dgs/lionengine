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

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.pathfinding.GridPath;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.Steerer;
import com.b3dgs.lionengine.traits.Steering;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Objects steered by a game system before the movement: a walker follows a path found by A* to rest at its end, and
 * a hunter pursues a runner that evades it (REQ-STD-019, ADR-0080, ADR-0230, ADR-0240).
 *
 * <p>
 * Each object has a {@link Transformable}, a {@link Movable} with a finite maximum speed and a {@link Steerer} with a
 * maximum acceleration. The game system at slot {@value #SLOT} owns one {@link Steering}; for each object it starts
 * the steering, gives its behaviors and applies them, which writes the velocity that {@link MovementSystem} then
 * integrates. {@code traits} knows nothing of the grid: the example turns the cells of the path, one meter wide, into
 * the world points of their centers, for instance those of the path of the pathfinding example with eight moves. The
 * walker seeks each point in turn, its path index moving on within {@link #REACH} of a point, and arrives at the last
 * one, slowing within {@link #SLOWING}. The runner stands until the hunter, which it sees ahead by its velocity, comes
 * within {@link #FLIGHT_RADIUS}, then flees at a lower maximum speed than the hunter's, which pursues the point where
 * the runner will be: the hunter catches it within {@link #CATCH_DISTANCE}. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class SteeringExample
{
    /** The constant step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** Steps of the run: fifteen seconds. */
    public static final int STEPS = 900;
    /** The slot of the steering system: a game decision before the movement (ADR-0034). */
    public static final int SLOT = 1500;
    /** Width of a cell of the grid, in meters. */
    public static final double CELL = 1.0;
    /** The center of a cell, in cells from its corner. */
    public static final double CENTER = 0.5;
    /** Maximum acceleration of every object, in meters per second squared. */
    public static final double ACCELERATION = 8.0;
    /** Maximum speed of the walker, in meters per second. */
    public static final double WALKER_SPEED = 2.0;
    /** Radius within which the walker has reached a point of its path, in meters. */
    public static final double REACH = 0.5;
    /** Radius within which the walker slows down at the end of its path, in meters. */
    public static final double SLOWING = 1.5;
    /** Maximum speed of the hunter, in meters per second. */
    public static final double HUNTER_SPEED = 3.0;
    /** Maximum speed of the runner, in meters per second. */
    public static final double RUNNER_SPEED = 2.0;
    /** Maximum prediction time of the pursuit and the evasion, in seconds. */
    public static final double PREDICTION = 1.0;
    /** Radius within which the runner flees the hunter, in meters. */
    public static final double FLIGHT_RADIUS = 4.0;
    /** Distance at which the hunter catches the runner, in meters. */
    public static final double CATCH_DISTANCE = 0.25;
    /** Start of the hunter, in meters. */
    public static final double HUNTER_X = 0.0;
    /** Start of the hunter and the runner, in meters. */
    public static final double CHASE_Y = 10.0;
    /** Start of the runner, in meters. */
    public static final double RUNNER_X = 6.0;

    /**
     * Private constructor.
     */
    private SteeringExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the world points of a path: the centers of its cells.
     *
     * @param path The path of cells.
     * @return The points, {@code x, y} pairs, in meters.
     */
    public static double[] toPoints(GridPath path)
    {
        final int length = path.getLength();
        final double[] points = new double[length * 2];
        for (int i = 0; i < length; i++)
        {
            points[i * 2] = (path.getX(i) + CENTER) * CELL;
            points[i * 2 + 1] = (path.getY(i) + CENTER) * CELL;
        }
        return points;
    }

    /**
     * Runs the example: {@link #STEPS} steps of the world.
     *
     * @param path The path of the walker, of at least one cell.
     * @return The end of the walker and the step of the catch.
     */
    public static Result run(GridPath path)
    {
        final double[] points = toPoints(path);
        final int count = points.length / 2;
        final World world = new World();
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        final TraitStorage<Steerer> steerers = world.register(Steerer.TYPE);
        final Steered walker = Steered.add(world, transformables, movables, steerers, points[0], points[1]);
        walker.movable.setMaxSpeed(WALKER_SPEED);
        final Steered hunter = Steered.add(world, transformables, movables, steerers, HUNTER_X, CHASE_Y);
        hunter.movable.setMaxSpeed(HUNTER_SPEED);
        final Steered runner = Steered.add(world, transformables, movables, steerers, RUNNER_X, CHASE_Y);
        runner.movable.setMaxSpeed(RUNNER_SPEED);
        final Chase chase = new Chase(walker, hunter, runner, points, count);
        world.addSystem(chase, SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        world.flush();

        int reachedStep = 0;
        int caughtStep = 0;
        for (int step = 1; step <= STEPS; step++)
        {
            world.update(STEP_SECONDS);
            if (reachedStep == 0 && chase.reached)
            {
                reachedStep = step;
            }
            if (caughtStep == 0 && hunter.distance(runner) <= CATCH_DISTANCE)
            {
                caughtStep = step;
            }
        }
        return new Result(walker.transformable.getX(),
                          walker.transformable.getY(),
                          Math.hypot(walker.movable.getVelocityX(), walker.movable.getVelocityY()),
                          reachedStep,
                          caughtStep,
                          runner.transformable.getX() - RUNNER_X);
    }

    /**
     * Result of the example.
     *
     * @param walkerX The horizontal position of the walker at the end, in meters.
     * @param walkerY The vertical position of the walker at the end, in meters.
     * @param walkerSpeed The speed of the walker at the end, in meters per second.
     * @param reachedStep The first step at which the walker was within {@link #REACH} of the last point, {@code 0} if
     *            never.
     * @param caughtStep The first step at which the hunter was within {@link #CATCH_DISTANCE} of the runner, {@code 0}
     *            if never.
     * @param runnerFlight The distance the runner fled along {@code +X} from its start, in meters, at the end.
     * @since 11.0.0
     */
    public record Result(double walkerX,
                         double walkerY,
                         double walkerSpeed,
                         int reachedStep,
                         int caughtStep,
                         double runnerFlight)
    {
        // Value type of the example.
    }

    /**
     * The traits of an object steered.
     *
     * @param transformable The transformable.
     * @param movable The movable.
     * @param steerer The steerer.
     */
    private record Steered(Transformable transformable, Movable movable, Steerer steerer)
    {
        /**
         * Creates an object steered, pending until the flush, with the maximum acceleration of the example.
         *
         * @param world The world.
         * @param transformables The transformables.
         * @param movables The movables.
         * @param steerers The steerers.
         * @param x The horizontal position, in meters.
         * @param y The vertical position, in meters.
         * @return The traits of the object.
         */
        static Steered add(World world,
                           TraitStorage<Transformable> transformables,
                           TraitStorage<Movable> movables,
                           TraitStorage<Steerer> steerers,
                           double x,
                           double y)
        {
            final long id = world.create();
            final Transformable transformable = transformables.add(id);
            transformable.setPosition(x, y);
            final Steerer steerer = steerers.add(id);
            steerer.setMaxAcceleration(ACCELERATION);
            return new Steered(transformable, movables.add(id), steerer);
        }

        /**
         * Starts the steering of the object.
         *
         * @param steering The steering.
         * @param stepSeconds The step, in seconds.
         */
        void start(Steering steering, double stepSeconds)
        {
            steering.start(transformable, movable, steerer, stepSeconds);
        }

        /**
         * Returns the distance to another object.
         *
         * @param other The other object.
         * @return The distance, in meters.
         */
        double distance(Steered other)
        {
            return Math.hypot(other.transformable.getX() - transformable.getX(),
                              other.transformable.getY() - transformable.getY());
        }
    }

    /**
     * The game system that steers the walker, the hunter and the runner, before the movement.
     */
    private static final class Chase implements GameSystem
    {
        /** The steering, one for the system. */
        private final Steering steering = new Steering();
        /** The walker. */
        private final Steered walker;
        /** The hunter. */
        private final Steered hunter;
        /** The runner. */
        private final Steered runner;
        /** The points of the path of the walker. */
        private final double[] points;
        /** The number of points. */
        private final int count;
        /** {@code true} once the walker is within reach of its last point. */
        private boolean reached;

        /**
         * Creates the system.
         *
         * @param walker The walker.
         * @param hunter The hunter.
         * @param runner The runner.
         * @param points The points of the path of the walker.
         * @param count The number of points.
         */
        Chase(Steered walker, Steered hunter, Steered runner, double[] points, int count)
        {
            this.walker = walker;
            this.hunter = hunter;
            this.runner = runner;
            this.points = points;
            this.count = count;
        }

        @Override
        public void update(double stepSeconds)
        {
            walker.start(steering, stepSeconds);
            reached = steering.follow(points, count, REACH, SLOWING, 1.0);
            steering.apply();

            hunter.start(steering, stepSeconds);
            steering.pursue(runner.transformable.getX(),
                            runner.transformable.getY(),
                            runner.movable.getVelocityX(),
                            runner.movable.getVelocityY(),
                            PREDICTION,
                            1.0);
            steering.apply();

            runner.start(steering, stepSeconds);
            steering.evade(hunter.transformable.getX(),
                           hunter.transformable.getY(),
                           hunter.movable.getVelocityX(),
                           hunter.movable.getVelocityY(),
                           PREDICTION,
                           FLIGHT_RADIUS,
                           1.0);
            steering.apply();
        }
    }
}
