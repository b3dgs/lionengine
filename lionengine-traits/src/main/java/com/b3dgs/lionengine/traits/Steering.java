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

import com.b3dgs.lionengine.EighthTurn;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.RayCaster;
import com.b3dgs.lionengine.physics.RayHit;
import com.b3dgs.lionengine.physics.ShapeQuery;

/**
 * Steers objects: each behavior gives the change of velocity it wants, the weighted sum is applied as an acceleration
 * limited by the {@link Steerer}, and the velocity is written into the {@link Movable} (REQ-STD-019, REQ-STD-020,
 * REQ-STD-021, ADR-0230, ADR-0255, ADR-0262, ADR-0279).
 *
 * <p>
 * A game system of the decision band (slots 1000 to 2000, ADR-0034), before {@link MovementSystem}, owns one steering
 * and, for each object it steers:
 * </p>
 *
 * <ol>
 * <li>calls {@link #start(Transformable, Movable, Steerer, double)} with the traits of the object and the step;</li>
 * <li>calls its behaviors, each with a weight, in the order it chooses: {@link #seek(double, double, double)},
 * {@link #flee(double, double, double, double)}, {@link #arrive(double, double, double, double)},
 * {@link #pursue(double, double, double, double, double, double)},
 * {@link #evade(double, double, double, double, double, double, double)},
 * {@link #wander(double, double, double, RandomSource, double)},
 * {@link #follow(double[], int, double, double, double)}, {@link #separate(TraitReader, double, double)},
 * {@link #align(TraitReader, TraitReader, double, double)}, {@link #cohere(TraitReader, double, double)}, their forms
 * that read a {@link NeighbourGrid} ({@link #separate(NeighbourGrid, double, double)},
 * {@link #align(NeighbourGrid, TraitReader, double, double)}, {@link #cohere(NeighbourGrid, double, double)}),
 * {@link #avoid(RayCaster, ShapeQuery, CollisionSystem, int, double, double, double)};</li>
 * <li>calls {@link #apply()}: the weighted sum {@code ΣΔv} is turned into the acceleration {@code ΣΔv / step}, its
 * length limited to the maximum acceleration of the steerer, and the velocity becomes {@code v + a * step}, written
 * into the movable, whose maximum speed {@link MovementSystem} then applies (ADR-0080).</li>
 * </ol>
 *
 * <p>
 * Below, {@code p} is the position of the object, {@code v} its velocity, {@code s} the maximum speed of its movable,
 * {@code d} the distance to a point and {@code u} the unit vector toward it; a zero length gives no direction:
 * </p>
 *
 * <ul>
 * <li>seek: {@code Δv = s * u - v}; at the point, {@code Δv = -v};</li>
 * <li>flee within a radius: {@code Δv = -s * u - v} when {@code d} is under the radius, nothing otherwise or at the
 * point;</li>
 * <li>arrive with a slowing radius: {@code Δv = s * min(1, d / radius) * u - v}; at the point, {@code Δv = -v};</li>
 * <li>pursue and evade a moving point with a maximum prediction time {@code T}: seek or flee the point moved by its
 * velocity times {@code min(d / s, T)}, {@code 0} at the point;</li>
 * <li>wander: the wander angle of the steerer grows by {@code (2r - 1) * jitter * step}, {@code r} the next
 * {@link RandomSource#nextDouble()}, and is normalized to {@code [0, 360)}; the object seeks the point at the circle
 * distance ahead of it (along {@code v}, along {@code +X} when it does not move), plus the radius in the direction of
 * the wander angle turned counter-clockwise from that heading;</li>
 * <li>follow a path of world points: while the next point is not the last and is within the reach radius, the path
 * index of the steerer moves on; the object seeks the next point, or arrives at the last one;</li>
 * <li>separation from the neighbours, the objects of a query of the flock other than the steered one within a radius,
 * walked in the query order: {@code Δv = s * w}, {@code w} the sum of the unit vectors away from each neighbour scaled
 * by {@code 1 - d / radius}, its length limited to {@code 1}; alignment: {@code Δv = mean(v_j) - v}; cohesion: seek
 * the mean position of the neighbours; nothing without a neighbour (a flock of {@code n} costs {@code n²}; their
 * forms that read a {@link NeighbourGrid} built from the query give the same results, equal ({@code ==}), and cost
 * only the objects of the cells around the steered one);</li>
 * <li>obstacle avoidance: a ray from the edge of the box of the object along its heading, of length
 * {@code max(minimum, |v| * time)}, cast against solid shapes and the objects of a collision system; at the nearest
 * hit at the fraction {@code f} with the normal {@code n}, {@code Δv = s * (1 - f) * n}; nothing when nothing is hit
 * or the normal is {@code (0, 0)}.</li>
 * </ul>
 *
 * <p>
 * The velocity of the movable is written by {@link #apply()} only; the wander angle and the path index of the steerer
 * are changed by their behaviors. The behaviors are summed in the order of the calls, so the same world, seed and
 * calls give the same velocities on every platform ({@link EighthTurn} for the angles, within an eighth of a turn:
 * the bits of {@link StrictMath}, and it allocates nothing). Runtime thread only; nothing allocates once the buffer
 * of the caster of the avoidance fits (a warm-up cost of {@link RayCaster}).
 * </p>
 *
 * @since 11.0.0
 */
public final class Steering
{
    /** A full turn, in degrees. */
    private static final double FULL_TURN = 360.0;
    /** A quarter turn, in degrees. */
    private static final double QUARTER_TURN = 90.0;
    /** An eighth of a turn, in degrees. */
    private static final double EIGHTH_TURN = 45.0;
    /** The last quarter of a turn. */
    private static final int LAST_QUARTER = 3;
    /** Radians per degree. */
    private static final double RADIANS = Math.PI / 180.0;
    /** Name of the weight in messages. */
    private static final String NAME_WEIGHT = "Weight";
    /** Name of the radius in messages. */
    private static final String NAME_RADIUS = "Radius";
    /** Name of a point in messages. */
    private static final String NAME_POINT = "Point";
    /** Name of a velocity in messages. */
    private static final String NAME_VELOCITY = "Velocity";
    /** Name of the prediction time in messages. */
    private static final String NAME_PREDICTION = "Maximum prediction time";
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** Message of velocities that do not read the query of the positions. */
    private static final String MESSAGE_VELOCITIES = "Velocities must read the query of the positions";
    /** Ulps of the coordinates of the object added around its box before the start of the ray of the avoidance. */
    private static final double MARGIN_ULPS = 4.0;

    /** The hit of the solid shapes met by the ray of the avoidance. */
    private final RayHit shapeHit = new RayHit();
    /** The hit of the objects met by the ray of the avoidance. */
    private final RayHit objectHit = new RayHit();
    /** The solid shape met by the ray of the avoidance. */
    private final Box shapeMet = new Box();
    /** The transformable of the object steered, {@code null} when not started. */
    private Transformable transformable;
    /** The movable of the object steered. */
    private Movable movable;
    /** The steerer of the object steered. */
    private Steerer steerer;
    /** The step, in seconds. */
    private double step;
    /** Horizontal component of the weighted sum of the changes of velocity, in meters per second. */
    private double sumX;
    /** Vertical component of the weighted sum of the changes of velocity, in meters per second. */
    private double sumY;
    /** Horizontal sum over the neighbours of the behavior in progress. */
    private double totalX;
    /** Vertical sum over the neighbours of the behavior in progress. */
    private double totalY;
    /** Number of neighbours of the behavior in progress. */
    private int neighbours;
    /** Horizontal component of the unit vector of the last angle given to {@link #setDirection(double)}. */
    private double directionX;
    /** Vertical component of the unit vector of the last angle given to {@link #setDirection(double)}. */
    private double directionY;
    /** Horizontal component of the heading set by {@link #setHeading()}. */
    private double headingX;
    /** Vertical component of the heading set by {@link #setHeading()}. */
    private double headingY;
    /** Horizontal origin of the ray set by {@link #setRayStart()}, in meters. */
    private double rayX;
    /** Vertical origin of the ray set by {@link #setRayStart()}, in meters. */
    private double rayY;

    /**
     * Creates a steering, not started.
     */
    public Steering()
    {
        super();
    }

    /**
     * Checks that a value is finite.
     *
     * @param value The value.
     * @param name The name of the value, for the message.
     * @throws IllegalArgumentException If the value is infinite or not a number.
     */
    private static void checkFinite(double value, String name)
    {
        if (!Double.isFinite(value))
        {
            throw new IllegalArgumentException(name + " is not finite: " + value);
        }
    }

    /**
     * Checks that a length, a time or a weight is finite and positive or zero.
     *
     * @param value The value.
     * @param name The name of the value, for the message.
     * @throws IllegalArgumentException If the value is negative, infinite or not a number.
     */
    private static void checkPositive(double value, String name)
    {
        if (!Double.isFinite(value) || value < 0.0)
        {
            throw new IllegalArgumentException(name + " is not finite and positive or zero: " + value);
        }
    }

    /**
     * Normalizes an angle to {@code [0, 360)}.
     *
     * @param angle The angle, in degrees, finite.
     * @return The same angle, in degrees in {@code [0, 360)}.
     */
    private static double normalize(double angle)
    {
        double normalized = angle % FULL_TURN;
        if (normalized < 0.0)
        {
            normalized += FULL_TURN;
        }
        if (normalized >= FULL_TURN)
        {
            normalized = 0.0;
        }
        return normalized;
    }

    /**
     * Starts the steering of an object: the sum of the changes of velocity is cleared.
     *
     * @param transformable The transformable of the object, not {@code null}.
     * @param movable The movable of the object, not {@code null}; its maximum speed must be finite for the behaviors.
     * @param steerer The steerer of the object, not {@code null}.
     * @param stepSeconds The step, in seconds, positive and finite.
     * @throws IllegalArgumentException If a trait is {@code null} or the step is not positive and finite; nothing
     *             changes then.
     */
    public void start(Transformable transformable, Movable movable, Steerer steerer, double stepSeconds)
    {
        if (transformable == null || movable == null || steerer == null)
        {
            throw new IllegalArgumentException("Traits must not be null");
        }
        if (!Double.isFinite(stepSeconds) || stepSeconds <= 0.0)
        {
            throw new IllegalArgumentException("Step is not positive and finite: " + stepSeconds);
        }
        this.transformable = transformable;
        this.movable = movable;
        this.steerer = steerer;
        step = stepSeconds;
        sumX = 0.0;
        sumY = 0.0;
    }

    /**
     * Seeks a point: {@code Δv = s * u - v}, {@code -v} at the point.
     *
     * @param x The horizontal position of the point, in meters.
     * @param y The vertical position of the point, in meters.
     * @param weight The weight of the change, positive or zero.
     * @throws IllegalArgumentException If an argument is not finite or the weight is negative; nothing changes then.
     * @throws IllegalStateException If the steering is not started or the maximum speed of the object is infinite.
     */
    public void seek(double x, double y, double weight)
    {
        final double speed = getSpeed();
        checkFinite(x, NAME_POINT);
        checkFinite(y, NAME_POINT);
        checkPositive(weight, NAME_WEIGHT);
        addSeek(x, y, speed, weight);
    }

    /**
     * Flees a point within a radius: {@code Δv = -s * u - v} when the distance is under the radius, nothing otherwise
     * or at the point.
     *
     * @param x The horizontal position of the point, in meters.
     * @param y The vertical position of the point, in meters.
     * @param radius The radius, in meters, positive or zero.
     * @param weight The weight of the change, positive or zero.
     * @throws IllegalArgumentException If an argument is not finite, or the radius or the weight is negative; nothing
     *             changes then.
     * @throws IllegalStateException If the steering is not started or the maximum speed of the object is infinite.
     */
    public void flee(double x, double y, double radius, double weight)
    {
        final double speed = getSpeed();
        checkFinite(x, NAME_POINT);
        checkFinite(y, NAME_POINT);
        checkPositive(radius, NAME_RADIUS);
        checkPositive(weight, NAME_WEIGHT);
        addFlee(x, y, radius, speed, weight);
    }

    /**
     * Arrives at a point, slowing down within a radius: {@code Δv = s * min(1, d / radius) * u - v}, {@code -v} at the
     * point.
     *
     * @param x The horizontal position of the point, in meters.
     * @param y The vertical position of the point, in meters.
     * @param slowingRadius The slowing radius, in meters, positive or zero ({@code 0} seeks up to the point).
     * @param weight The weight of the change, positive or zero.
     * @throws IllegalArgumentException If an argument is not finite, or the radius or the weight is negative; nothing
     *             changes then.
     * @throws IllegalStateException If the steering is not started or the maximum speed of the object is infinite.
     */
    public void arrive(double x, double y, double slowingRadius, double weight)
    {
        final double speed = getSpeed();
        checkFinite(x, NAME_POINT);
        checkFinite(y, NAME_POINT);
        checkPositive(slowingRadius, NAME_RADIUS);
        checkPositive(weight, NAME_WEIGHT);
        addArrive(x, y, slowingRadius, speed, weight);
    }

    /**
     * Pursues a moving point: seeks the point moved by its velocity times {@code min(d / s, T)}.
     *
     * @param x The horizontal position of the point, in meters.
     * @param y The vertical position of the point, in meters.
     * @param velocityX The horizontal velocity of the point, in meters per second.
     * @param velocityY The vertical velocity of the point, in meters per second.
     * @param maxPrediction The maximum prediction time {@code T}, in seconds, positive or zero.
     * @param weight The weight of the change, positive or zero.
     * @throws IllegalArgumentException If an argument is not finite, or the time or the weight is negative; nothing
     *             changes then.
     * @throws IllegalStateException If the steering is not started or the maximum speed of the object is infinite.
     */
    public void pursue(double x, double y, double velocityX, double velocityY, double maxPrediction, double weight)
    {
        final double speed = getSpeed();
        checkMoving(x, y, velocityX, velocityY, maxPrediction);
        checkPositive(weight, NAME_WEIGHT);
        final double time = predict(x, y, speed, maxPrediction);
        addSeek(x + velocityX * time, y + velocityY * time, speed, weight);
    }

    /**
     * Evades a moving point: flees, within a radius, the point moved by its velocity times {@code min(d / s, T)}.
     *
     * @param x The horizontal position of the point, in meters.
     * @param y The vertical position of the point, in meters.
     * @param velocityX The horizontal velocity of the point, in meters per second.
     * @param velocityY The vertical velocity of the point, in meters per second.
     * @param maxPrediction The maximum prediction time {@code T}, in seconds, positive or zero.
     * @param radius The radius of the flight around the moved point, in meters, positive or zero.
     * @param weight The weight of the change, positive or zero.
     * @throws IllegalArgumentException If an argument is not finite, or the time, the radius or the weight is negative;
     *             nothing changes then.
     * @throws IllegalStateException If the steering is not started or the maximum speed of the object is infinite.
     */
    public void evade(double x,
                      double y,
                      double velocityX,
                      double velocityY,
                      double maxPrediction,
                      double radius,
                      double weight)
    {
        final double speed = getSpeed();
        checkMoving(x, y, velocityX, velocityY, maxPrediction);
        checkPositive(radius, NAME_RADIUS);
        checkPositive(weight, NAME_WEIGHT);
        final double time = predict(x, y, speed, maxPrediction);
        addFlee(x + velocityX * time, y + velocityY * time, radius, speed, weight);
    }

    /**
     * Wanders: moves the wander angle of the steerer by {@code (2r - 1) * jitter * step}, then seeks the point at the
     * circle distance ahead of the object plus the radius in the direction of the wander angle turned from the heading.
     *
     * @param distance The distance of the circle ahead of the object, in meters, positive or zero.
     * @param radius The radius of the circle, in meters, positive or zero.
     * @param jitter The largest change of the wander angle, in degrees per second, positive or zero.
     * @param random The random source, usually the world's, not {@code null}; one {@link RandomSource#nextDouble()}
     *            per call.
     * @param weight The weight of the change, positive or zero.
     * @throws IllegalArgumentException If an argument is {@code null}, not finite or negative; nothing changes then.
     * @throws IllegalStateException If the steering is not started or the maximum speed of the object is infinite.
     */
    public void wander(double distance, double radius, double jitter, RandomSource random, double weight)
    {
        checkPositive(distance, "Distance");
        checkPositive(radius, NAME_RADIUS);
        checkPositive(jitter, "Jitter");
        if (random == null)
        {
            throw new IllegalArgumentException("Random source must not be null");
        }
        checkPositive(weight, NAME_WEIGHT);
        final double speed = getSpeed();

        final double angle = normalize(steerer.getWanderAngle() + (2.0 * random.nextDouble() - 1.0) * jitter * step);
        steerer.setWanderAngle(angle);

        setHeading();
        setDirection(angle);
        final double cos = directionX;
        final double sin = directionY;
        final double targetX = transformable.getX() + headingX * distance + radius * (headingX * cos - headingY * sin);
        final double targetY = transformable.getY() + headingY * distance + radius * (headingX * sin + headingY * cos);
        addSeek(targetX, targetY, speed, weight);
    }

    /**
     * Follows a path of world points: while the next point is not the last and is within the reach radius, the path
     * index of the steerer moves on; the object seeks the next point, or arrives at the last one with the slowing
     * radius.
     *
     * @param points The points, {@code x, y} pairs, owned by the game and not kept, not {@code null}.
     * @param count The number of points, at least {@code 1}, at most half the length of the array.
     * @param reachRadius The radius within which a point is reached, in meters, positive or zero.
     * @param slowingRadius The slowing radius of the arrival at the last point, in meters, positive or zero.
     * @param weight The weight of the change, positive or zero.
     * @return {@code true} if the object is within the reach radius of the last point.
     * @throws IllegalArgumentException If the points are {@code null}, the count is out of range, a point used is not
     *             finite, or a radius or the weight is negative or not finite; nothing changes then.
     * @throws IllegalStateException If the steering is not started, the maximum speed of the object is infinite, or the
     *             path index of the steerer is not below the count.
     */
    public boolean follow(double[] points, int count, double reachRadius, double slowingRadius, double weight)
    {
        if (points == null || count < 1 || count > points.length / 2)
        {
            throw new IllegalArgumentException("Path of " + count + " points out of its array");
        }
        checkPositive(reachRadius, NAME_RADIUS);
        checkPositive(slowingRadius, NAME_RADIUS);
        checkPositive(weight, NAME_WEIGHT);
        final double speed = getSpeed();
        final int last = count - 1;
        final int index = moveOn(points, last, reachRadius);
        final double x = points[index * 2];
        final double y = points[index * 2 + 1];
        final boolean reached;
        if (index < last)
        {
            addSeek(x, y, speed, weight);
            reached = false;
        }
        else
        {
            addArrive(x, y, slowingRadius, speed, weight);
            reached = getDistance(x, y) <= reachRadius;
        }
        return reached;
    }

    /**
     * Separates the object from its neighbours: {@code Δv = s * w}, {@code w} the sum, over the neighbours at a
     * distance {@code d > 0}, of the unit vectors away from each one scaled by {@code 1 - d / radius}, its length
     * limited to {@code 1}; nothing without such a neighbour.
     *
     * <p>
     * A neighbour is an object of the flock other than the steered one (the same {@link Transformable} instance)
     * whose squared distance to the object is under the squared radius; the flock is walked in the order of its
     * query, so the cost is the size of the query. A neighbour at the same position counts but gives no direction.
     * </p>
     *
     * @param flock The positions of the flock, a reader of its query, not {@code null}; the steered object in it or
     *            not.
     * @param radius The radius of the neighbours, in meters, positive or zero ({@code 0}: no neighbour).
     * @param weight The weight of the change, positive or zero.
     * @throws IllegalArgumentException If the flock is {@code null}, or the radius or the weight is negative or not
     *             finite; nothing changes then.
     * @throws IllegalStateException If the steering is not started or the maximum speed of the object is infinite.
     */
    public void separate(TraitReader<Transformable> flock, double radius, double weight)
    {
        checkFlock(flock);
        checkPositive(radius, NAME_RADIUS);
        checkPositive(weight, NAME_WEIGHT);
        final double speed = getSpeed();
        final double square = radius * radius;
        clearNeighbours();
        final int count = flock.getQuery().getCount();
        for (int i = 0; i < count; i++)
        {
            final Transformable other = flock.get(i);
            addAway(other, other.getX(), other.getY(), radius, square);
        }
        addSeparation(speed, weight);
    }

    /**
     * Separates the object from its neighbours read in a neighbour grid: the result of
     * {@link #separate(TraitReader, double, double)} over the query of the last build of the grid, equal
     * ({@code ==}), the cost being the objects of the cells read.
     *
     * <p>
     * The objects of the cells that overlap the box of the radius around the object are walked in the order of the
     * query, at the positions copied by the build; the others are farther than the radius. The result is that over the
     * whole query as long as no position changed since the build.
     * </p>
     *
     * @param grid The grid of the flock, built, not {@code null}; the steered object in it or not.
     * @param radius The radius of the neighbours, in meters, positive or zero ({@code 0}: no neighbour).
     * @param weight The weight of the change, positive or zero.
     * @throws IllegalArgumentException If the grid is {@code null}, or the radius or the weight is negative or not
     *             finite; nothing changes then.
     * @throws IllegalStateException If the steering is not started, the maximum speed of the object is infinite or
     *             the grid was never built.
     */
    public void separate(NeighbourGrid grid, double radius, double weight)
    {
        checkGrid(grid);
        checkPositive(radius, NAME_RADIUS);
        checkPositive(weight, NAME_WEIGHT);
        final double speed = getSpeed();
        grid.checkBuilt();
        final double square = radius * radius;
        clearNeighbours();
        grid.select(transformable.getX(), transformable.getY(), radius);
        for (int i = grid.next(); i != NeighbourGrid.NONE; i = grid.next())
        {
            addAway(grid.get(i), grid.getX(i), grid.getY(i), radius, square);
        }
        addSeparation(speed, weight);
    }

    /**
     * Aligns the velocity of the object with that of its neighbours: {@code Δv = mean(v_j) - v}; nothing without a
     * neighbour.
     *
     * <p>
     * A neighbour is an object of the flock other than the steered one (the same {@link Transformable} instance)
     * whose squared distance to the object is under the squared radius, a neighbour at the same position included;
     * the flock is walked in the order of its query, the velocity of a neighbour read at its position in the query.
     * </p>
     *
     * @param positions The positions of the flock, a reader of its query, not {@code null}; the steered object in it
     *            or not.
     * @param velocities The velocities of the flock, a reader of the same query, not {@code null}.
     * @param radius The radius of the neighbours, in meters, positive or zero ({@code 0}: no neighbour).
     * @param weight The weight of the change, positive or zero.
     * @throws IllegalArgumentException If a reader is {@code null}, the readers do not read the same query, or the
     *             radius or the weight is negative or not finite; nothing changes then.
     * @throws IllegalStateException If the steering is not started or the maximum speed of the object is infinite.
     */
    public void align(TraitReader<Transformable> positions,
                      TraitReader<Movable> velocities,
                      double radius,
                      double weight)
    {
        checkFlock(positions);
        if (velocities == null || velocities.getQuery() != positions.getQuery())
        {
            throw new IllegalArgumentException(MESSAGE_VELOCITIES);
        }
        checkPositive(radius, NAME_RADIUS);
        checkPositive(weight, NAME_WEIGHT);
        checkSpeed();
        final double square = radius * radius;
        clearNeighbours();
        final int count = positions.getQuery().getCount();
        for (int i = 0; i < count; i++)
        {
            final Transformable other = positions.get(i);
            if (isNeighbour(other, other.getX(), other.getY(), square))
            {
                addVelocity(velocities.get(i));
            }
        }
        addAlignment(weight);
    }

    /**
     * Aligns the velocity of the object with that of its neighbours read in a neighbour grid: the result of
     * {@link #align(TraitReader, TraitReader, double, double)} over the query of the last build of the grid, equal
     * ({@code ==}), the cost being the objects of the cells read.
     *
     * <p>
     * The objects of the cells that overlap the box of the radius around the object are walked in the order of the
     * query, at the positions copied by the build; the others are farther than the radius. The velocity of a
     * neighbour is read by the reader at its position in the query, as it is at the call. The result is that over the
     * whole query as long as no position changed since the build.
     * </p>
     *
     * @param grid The grid of the flock, built, not {@code null}; the steered object in it or not.
     * @param velocities The velocities of the flock, a reader of the query of the last build of the grid, not
     *            {@code null}.
     * @param radius The radius of the neighbours, in meters, positive or zero ({@code 0}: no neighbour).
     * @param weight The weight of the change, positive or zero.
     * @throws IllegalArgumentException If the grid or the velocities are {@code null}, the velocities do not read the
     *             query of the last build, or the radius or the weight is negative or not finite; nothing changes
     *             then.
     * @throws IllegalStateException If the steering is not started, the maximum speed of the object is infinite or
     *             the grid was never built.
     */
    public void align(NeighbourGrid grid, TraitReader<Movable> velocities, double radius, double weight)
    {
        checkGrid(grid);
        if (velocities == null)
        {
            throw new IllegalArgumentException(MESSAGE_VELOCITIES);
        }
        checkPositive(radius, NAME_RADIUS);
        checkPositive(weight, NAME_WEIGHT);
        checkSpeed();
        grid.checkBuilt();
        if (velocities.getQuery() != grid.getQuery())
        {
            throw new IllegalArgumentException(MESSAGE_VELOCITIES);
        }
        final double square = radius * radius;
        clearNeighbours();
        grid.select(transformable.getX(), transformable.getY(), radius);
        for (int i = grid.next(); i != NeighbourGrid.NONE; i = grid.next())
        {
            if (isNeighbour(grid.get(i), grid.getX(i), grid.getY(i), square))
            {
                addVelocity(velocities.get(i));
            }
        }
        addAlignment(weight);
    }

    /**
     * Keeps the object with its neighbours: seeks their mean position; nothing without a neighbour.
     *
     * <p>
     * A neighbour is an object of the flock other than the steered one (the same {@link Transformable} instance)
     * whose squared distance to the object is under the squared radius, a neighbour at the same position included;
     * the flock is walked in the order of its query.
     * </p>
     *
     * @param flock The positions of the flock, a reader of its query, not {@code null}; the steered object in it or
     *            not.
     * @param radius The radius of the neighbours, in meters, positive or zero ({@code 0}: no neighbour).
     * @param weight The weight of the change, positive or zero.
     * @throws IllegalArgumentException If the flock is {@code null}, or the radius or the weight is negative or not
     *             finite; nothing changes then.
     * @throws IllegalStateException If the steering is not started or the maximum speed of the object is infinite.
     */
    public void cohere(TraitReader<Transformable> flock, double radius, double weight)
    {
        checkFlock(flock);
        checkPositive(radius, NAME_RADIUS);
        checkPositive(weight, NAME_WEIGHT);
        final double speed = getSpeed();
        final double square = radius * radius;
        clearNeighbours();
        final int count = flock.getQuery().getCount();
        for (int i = 0; i < count; i++)
        {
            final Transformable other = flock.get(i);
            addPosition(other, other.getX(), other.getY(), square);
        }
        addCohesion(speed, weight);
    }

    /**
     * Keeps the object with its neighbours read in a neighbour grid: the result of
     * {@link #cohere(TraitReader, double, double)} over the query of the last build of the grid, equal ({@code ==}),
     * the cost being the objects of the cells read.
     *
     * <p>
     * The objects of the cells that overlap the box of the radius around the object are walked in the order of the
     * query, at the positions copied by the build; the others are farther than the radius. The result is that over the
     * whole query as long as no position changed since the build.
     * </p>
     *
     * @param grid The grid of the flock, built, not {@code null}; the steered object in it or not.
     * @param radius The radius of the neighbours, in meters, positive or zero ({@code 0}: no neighbour).
     * @param weight The weight of the change, positive or zero.
     * @throws IllegalArgumentException If the grid is {@code null}, or the radius or the weight is negative or not
     *             finite; nothing changes then.
     * @throws IllegalStateException If the steering is not started, the maximum speed of the object is infinite or
     *             the grid was never built.
     */
    public void cohere(NeighbourGrid grid, double radius, double weight)
    {
        checkGrid(grid);
        checkPositive(radius, NAME_RADIUS);
        checkPositive(weight, NAME_WEIGHT);
        final double speed = getSpeed();
        grid.checkBuilt();
        final double square = radius * radius;
        clearNeighbours();
        grid.select(transformable.getX(), transformable.getY(), radius);
        for (int i = grid.next(); i != NeighbourGrid.NONE; i = grid.next())
        {
            addPosition(grid.get(i), grid.getX(i), grid.getY(i), square);
        }
        addCohesion(speed, weight);
    }

    /**
     * Avoids the solid shapes and the objects ahead: casts a ray from the edge of the box of the object along its
     * heading, of length {@code max(minimum, |v| * lookAhead)}, against the shapes of a query and the objects of a
     * collision system; at the nearest hit, at the fraction {@code f} of the ray with the normal {@code n},
     * {@code Δv = s * (1 - f) * n}; nothing when nothing is hit or the normal is {@code (0, 0)}.
     *
     * <p>
     * The heading is along the velocity, along {@code +X} when the object does not move. The box of the object is
     * that of its {@link Transformable}: its position at the center, its width and height; the ray starts where the
     * heading leaves the box grown by a few ulps of its coordinates on each side, so strictly outside it: an object
     * whose collision shape lies within that box never meets itself. The shapes are cast with
     * {@link RayCaster#cast(ShapeQuery, double, double, double, double, RayHit, Box)} (a game without tiles gives a
     * query that finds nothing, {@code (area, results) -> 0}), the objects with
     * {@link CollisionSystem#castRay(double, double, double, double, int, RayHit)}: those of its last step, in the
     * layers of the mask ({@code 0}: none). On a tie, the shape is kept. Allocates nothing once the buffer of the
     * caster fits (a warm-up cost).
     * </p>
     *
     * @param caster The caster of the shapes, owned by the game system, not {@code null}.
     * @param shapes The solid shapes, a tile map or the game's own, not {@code null}.
     * @param objects The collision system of the objects, not {@code null}.
     * @param mask The layers of the objects the ray meets.
     * @param lookAhead The time ahead, in seconds, positive or zero.
     * @param minimum The minimum length of the ray, in meters, positive or zero.
     * @param weight The weight of the change, positive or zero.
     * @throws IllegalArgumentException If the caster, the shapes or the objects are {@code null}, or the time, the
     *             length or the weight is negative or not finite; nothing changes then.
     * @throws IllegalStateException If the steering is not started or the maximum speed of the object is infinite.
     */
    public void avoid(RayCaster caster,
                      ShapeQuery shapes,
                      CollisionSystem objects,
                      int mask,
                      double lookAhead,
                      double minimum,
                      double weight)
    {
        if (caster == null || shapes == null || objects == null)
        {
            throw new IllegalArgumentException("Caster, shapes or objects must not be null");
        }
        checkPositive(lookAhead, "Look-ahead time");
        checkPositive(minimum, "Minimum length");
        checkPositive(weight, NAME_WEIGHT);
        final double speed = getSpeed();
        final double velocityX = movable.getVelocityX();
        final double velocityY = movable.getVelocityY();
        final double length = Math.max(minimum, Math.sqrt(velocityX * velocityX + velocityY * velocityY) * lookAhead);
        setHeading();
        setRayStart();
        final double dx = headingX * length;
        final double dy = headingY * length;
        double fraction = Double.POSITIVE_INFINITY;
        double normalX = 0.0;
        double normalY = 0.0;
        if (caster.cast(shapes, rayX, rayY, dx, dy, shapeHit, shapeMet))
        {
            fraction = shapeHit.getFraction();
            normalX = shapeHit.getNormalX();
            normalY = shapeHit.getNormalY();
        }
        final long object = objects.castRay(rayX, rayY, dx, dy, mask, objectHit);
        if (object != World.NO_OBJECT && objectHit.getFraction() < fraction)
        {
            fraction = objectHit.getFraction();
            normalX = objectHit.getNormalX();
            normalY = objectHit.getNormalY();
        }
        if (normalX * normalX + normalY * normalY > 0.0)
        {
            final double factor = speed * (1.0 - fraction);
            add(normalX * factor, normalY * factor, weight);
        }
    }

    /**
     * Applies the weighted sum of the changes of velocity: the acceleration {@code ΣΔv / step}, its length limited to
     * the maximum acceleration of the steerer, gives the velocity {@code v + a * step}, written into the movable. The
     * steering is then no longer started.
     *
     * @throws IllegalStateException If the steering is not started.
     */
    public void apply()
    {
        checkStarted();
        final double limit = steerer.getMaxAcceleration() * step;
        final double length = Math.sqrt(sumX * sumX + sumY * sumY);
        double changeX = sumX;
        double changeY = sumY;
        if (length > limit)
        {
            final double factor = limit / length;
            changeX *= factor;
            changeY *= factor;
        }
        movable.setVelocity(movable.getVelocityX() + changeX, movable.getVelocityY() + changeY);
        transformable = null;
        movable = null;
        steerer = null;
    }

    /**
     * Checks that the steering is started.
     *
     * @throws IllegalStateException If the steering is not started.
     */
    private void checkStarted()
    {
        if (transformable == null)
        {
            throw new IllegalStateException("Steering is not started");
        }
    }

    /**
     * Returns the maximum speed of the object, checking that the steering is started.
     *
     * @return The maximum speed, in meters per second, finite.
     * @throws IllegalStateException If the steering is not started or the maximum speed is infinite.
     */
    private double getSpeed()
    {
        checkSpeed();
        return movable.getMaxSpeed();
    }

    /**
     * Checks the arguments of a moving point.
     *
     * @param x The horizontal position of the point.
     * @param y The vertical position of the point.
     * @param velocityX The horizontal velocity of the point.
     * @param velocityY The vertical velocity of the point.
     * @param maxPrediction The maximum prediction time.
     * @throws IllegalArgumentException If a value is not finite or the time is negative.
     */
    private static void checkMoving(double x, double y, double velocityX, double velocityY, double maxPrediction)
    {
        checkFinite(x, NAME_POINT);
        checkFinite(y, NAME_POINT);
        checkFinite(velocityX, NAME_VELOCITY);
        checkFinite(velocityY, NAME_VELOCITY);
        checkPositive(maxPrediction, NAME_PREDICTION);
    }

    /**
     * Returns the distance from the object to a point.
     *
     * @param x The horizontal position of the point, in meters.
     * @param y The vertical position of the point, in meters.
     * @return The distance, in meters.
     */
    private double getDistance(double x, double y)
    {
        final double dx = x - transformable.getX();
        final double dy = y - transformable.getY();
        return Math.sqrt(dx * dx + dy * dy);
    }

    /**
     * Returns the prediction time of a moving point: {@code min(d / s, T)}, {@code 0} at the point.
     *
     * @param x The horizontal position of the point, in meters.
     * @param y The vertical position of the point, in meters.
     * @param speed The maximum speed of the object, in meters per second.
     * @param maxPrediction The maximum prediction time, in seconds.
     * @return The prediction time, in seconds.
     */
    private double predict(double x, double y, double speed, double maxPrediction)
    {
        final double distance = getDistance(x, y);
        final double time;
        if (distance > 0.0)
        {
            time = Math.min(distance / speed, maxPrediction);
        }
        else
        {
            time = 0.0;
        }
        return time;
    }

    /**
     * Moves the path index of the steerer on: while the next point is not the last and is within the reach radius.
     *
     * @param points The points, {@code x, y} pairs.
     * @param last The index of the last point.
     * @param reachRadius The radius within which a point is reached, in meters.
     * @return The path index, written into the steerer.
     * @throws IllegalArgumentException If a point from the path index on is not finite; nothing changes then.
     * @throws IllegalStateException If the path index is beyond the last point.
     */
    private int moveOn(double[] points, int last, double reachRadius)
    {
        int index = steerer.getPathIndex();
        if (index > last)
        {
            throw new IllegalStateException("Path index " + index + " beyond the path of " + (last + 1) + " points");
        }
        for (int i = index; i <= last; i++)
        {
            checkFinite(points[i * 2], NAME_POINT);
            checkFinite(points[i * 2 + 1], NAME_POINT);
        }
        while (index < last && getDistance(points[index * 2], points[index * 2 + 1]) <= reachRadius)
        {
            index++;
        }
        steerer.setPathIndex(index);
        return index;
    }

    /**
     * Checks that the steering is started and the maximum speed of the object is finite.
     *
     * @throws IllegalStateException If the steering is not started or the maximum speed is infinite.
     */
    private void checkSpeed()
    {
        checkStarted();
        if (Double.isInfinite(movable.getMaxSpeed()))
        {
            throw new IllegalStateException("Maximum speed of a steered object must be finite");
        }
    }

    /**
     * Checks a reader of a flock.
     *
     * @param flock The reader.
     * @throws IllegalArgumentException If the reader is {@code null}.
     */
    private static void checkFlock(TraitReader<Transformable> flock)
    {
        if (flock == null)
        {
            throw new IllegalArgumentException("Flock must not be null");
        }
    }

    /**
     * Checks a neighbour grid.
     *
     * @param grid The grid.
     * @throws IllegalArgumentException If the grid is {@code null}.
     */
    private static void checkGrid(NeighbourGrid grid)
    {
        if (grid == null)
        {
            throw new IllegalArgumentException("Neighbour grid must not be null");
        }
    }

    /**
     * Tells if an object is a neighbour: not the steered one, its squared distance to the object under a squared
     * radius.
     *
     * @param other The transformable of the object.
     * @param otherX The horizontal position of the object, in meters.
     * @param otherY The vertical position of the object, in meters.
     * @param square The squared radius, in square meters.
     * @return {@code true} if the object is a neighbour.
     */
    private boolean isNeighbour(Transformable other, double otherX, double otherY, double square)
    {
        final double dx = otherX - transformable.getX();
        final double dy = otherY - transformable.getY();
        return other != transformable && dx * dx + dy * dy < square;
    }

    /**
     * Clears the sums and the count of the neighbours.
     */
    private void clearNeighbours()
    {
        totalX = 0.0;
        totalY = 0.0;
        neighbours = 0;
    }

    /**
     * Adds the unit vector away from an object scaled by {@code 1 - d / radius} to the sums, if it is a neighbour at
     * a distance {@code d > 0}.
     *
     * @param other The transformable of the object.
     * @param otherX The horizontal position of the object, in meters.
     * @param otherY The vertical position of the object, in meters.
     * @param radius The radius, in meters.
     * @param square The squared radius, in square meters.
     */
    private void addAway(Transformable other, double otherX, double otherY, double radius, double square)
    {
        final double dx = transformable.getX() - otherX;
        final double dy = transformable.getY() - otherY;
        final double squared = dx * dx + dy * dy;
        if (other != transformable && squared > 0.0 && squared < square)
        {
            final double distance = Math.sqrt(squared);
            final double scale = (1.0 - distance / radius) / distance;
            totalX += dx * scale;
            totalY += dy * scale;
        }
    }

    /**
     * Adds the change of the separation from the sums: {@code s * w}, {@code w} limited to a length of {@code 1};
     * nothing when {@code w} is zero.
     *
     * @param speed The maximum speed, in meters per second.
     * @param weight The weight.
     */
    private void addSeparation(double speed, double weight)
    {
        final double length = Math.sqrt(totalX * totalX + totalY * totalY);
        if (length > 0.0)
        {
            final double factor = speed / Math.max(length, 1.0);
            add(totalX * factor, totalY * factor, weight);
        }
    }

    /**
     * Adds the velocity of a neighbour to the sums.
     *
     * @param other The movable of the neighbour.
     */
    private void addVelocity(Movable other)
    {
        totalX += other.getVelocityX();
        totalY += other.getVelocityY();
        neighbours++;
    }

    /**
     * Adds the change of the alignment from the sums: {@code mean(v_j) - v}; nothing without a neighbour.
     *
     * @param weight The weight.
     */
    private void addAlignment(double weight)
    {
        if (neighbours > 0)
        {
            add(totalX / neighbours - movable.getVelocityX(), totalY / neighbours - movable.getVelocityY(), weight);
        }
    }

    /**
     * Adds the position of an object to the sums, if it is a neighbour.
     *
     * @param other The transformable of the object.
     * @param otherX The horizontal position of the object, in meters.
     * @param otherY The vertical position of the object, in meters.
     * @param square The squared radius, in square meters.
     */
    private void addPosition(Transformable other, double otherX, double otherY, double square)
    {
        if (isNeighbour(other, otherX, otherY, square))
        {
            totalX += otherX;
            totalY += otherY;
            neighbours++;
        }
    }

    /**
     * Adds the change of the cohesion from the sums: the seek of the mean position; nothing without a neighbour.
     *
     * @param speed The maximum speed, in meters per second.
     * @param weight The weight.
     */
    private void addCohesion(double speed, double weight)
    {
        if (neighbours > 0)
        {
            addSeek(totalX / neighbours, totalY / neighbours, speed, weight);
        }
    }

    /**
     * Sets the heading of the object: the unit vector of its velocity, {@code +X} when it does not move.
     */
    private void setHeading()
    {
        final double vx = movable.getVelocityX();
        final double vy = movable.getVelocityY();
        final double length = Math.sqrt(vx * vx + vy * vy);
        if (length > 0.0)
        {
            headingX = vx / length;
            headingY = vy / length;
        }
        else
        {
            headingX = 1.0;
            headingY = 0.0;
        }
    }

    /**
     * Sets the origin of the ray of the avoidance: where the heading, from the center, leaves the box of the object
     * grown by {@link #MARGIN_ULPS} ulps of the sum of the magnitudes of its center and half sizes on each side, the
     * coordinate of the side it leaves by taken exactly, so the origin is strictly outside the box.
     */
    private void setRayStart()
    {
        final double x = transformable.getX();
        final double y = transformable.getY();
        final double halfWidth = transformable.getWidth() * HALF;
        final double halfHeight = transformable.getHeight() * HALF;
        final double margin = Math.ulp(Math.abs(x) + Math.abs(y) + halfWidth + halfHeight) * MARGIN_ULPS;
        final double reachX = halfWidth + margin;
        final double reachY = halfHeight + margin;
        final double alongX = Math.abs(headingX);
        final double alongY = Math.abs(headingY);
        if (reachX * alongY <= reachY * alongX)
        {
            rayX = x + Math.copySign(reachX, headingX);
            rayY = y + headingY * (reachX / alongX);
        }
        else
        {
            rayX = x + headingX * (reachY / alongY);
            rayY = y + Math.copySign(reachY, headingY);
        }
    }

    /**
     * Sets the unit vector of an angle: the quarter turns are taken exactly, and {@link EighthTurn} computes the rest
     * within an eighth of a turn, with the bits of {@link StrictMath} on every platform and without allocation
     * (ADR-0292).
     *
     * @param degrees The angle, in degrees in {@code [0, 360)}, counter-clockwise from {@code +X}.
     */
    private void setDirection(double degrees)
    {
        final int quarter = Math.min(LAST_QUARTER, (int) (degrees / QUARTER_TURN));
        final double rest = degrees - quarter * QUARTER_TURN;
        final double cos;
        final double sin;
        if (rest <= EIGHTH_TURN)
        {
            cos = EighthTurn.cos(rest * RADIANS);
            sin = EighthTurn.sin(rest * RADIANS);
        }
        else
        {
            cos = EighthTurn.sin((QUARTER_TURN - rest) * RADIANS);
            sin = EighthTurn.cos((QUARTER_TURN - rest) * RADIANS);
        }
        directionX = switch (quarter)
        {
            case 0 -> cos;
            case 1 -> -sin;
            case 2 -> -cos;
            default -> sin;
        };
        directionY = switch (quarter)
        {
            case 0 -> sin;
            case 1 -> cos;
            case 2 -> -sin;
            default -> -cos;
        };
    }

    /**
     * Adds a weighted change of velocity.
     *
     * @param changeX The horizontal change, in meters per second.
     * @param changeY The vertical change, in meters per second.
     * @param weight The weight.
     */
    private void add(double changeX, double changeY, double weight)
    {
        sumX += changeX * weight;
        sumY += changeY * weight;
    }

    /**
     * Adds the change of a seek.
     *
     * @param x The horizontal position of the point, in meters.
     * @param y The vertical position of the point, in meters.
     * @param speed The maximum speed, in meters per second.
     * @param weight The weight.
     */
    private void addSeek(double x, double y, double speed, double weight)
    {
        addToward(x, y, speed, 1.0, weight);
    }

    /**
     * Adds the change of an arrival.
     *
     * @param x The horizontal position of the point, in meters.
     * @param y The vertical position of the point, in meters.
     * @param slowingRadius The slowing radius, in meters.
     * @param speed The maximum speed, in meters per second.
     * @param weight The weight.
     */
    private void addArrive(double x, double y, double slowingRadius, double speed, double weight)
    {
        final double distance = getDistance(x, y);
        final double scale;
        if (distance < slowingRadius)
        {
            scale = distance / slowingRadius;
        }
        else
        {
            scale = 1.0;
        }
        addToward(x, y, speed, scale, weight);
    }

    /**
     * Adds the change toward a point at a scaled speed: {@code s * scale * u - v}, {@code -v} at the point.
     *
     * @param x The horizontal position of the point, in meters.
     * @param y The vertical position of the point, in meters.
     * @param speed The maximum speed, in meters per second.
     * @param scale The scale of the speed, in {@code [0, 1]}.
     * @param weight The weight.
     */
    private void addToward(double x, double y, double speed, double scale, double weight)
    {
        final double dx = x - transformable.getX();
        final double dy = y - transformable.getY();
        final double distance = Math.sqrt(dx * dx + dy * dy);
        double wantedX = 0.0;
        double wantedY = 0.0;
        if (distance > 0.0)
        {
            final double factor = speed * scale / distance;
            wantedX = dx * factor;
            wantedY = dy * factor;
        }
        add(wantedX - movable.getVelocityX(), wantedY - movable.getVelocityY(), weight);
    }

    /**
     * Adds the change of a flight within a radius: {@code -s * u - v} under the radius, nothing otherwise or at the
     * point.
     *
     * @param x The horizontal position of the point, in meters.
     * @param y The vertical position of the point, in meters.
     * @param radius The radius, in meters.
     * @param speed The maximum speed, in meters per second.
     * @param weight The weight.
     */
    private void addFlee(double x, double y, double radius, double speed, double weight)
    {
        final double dx = x - transformable.getX();
        final double dy = y - transformable.getY();
        final double distance = Math.sqrt(dx * dx + dy * dy);
        if (distance > 0.0 && distance < radius)
        {
            final double factor = -speed / distance;
            add(dx * factor - movable.getVelocityX(), dy * factor - movable.getVelocityY(), weight);
        }
    }
}
