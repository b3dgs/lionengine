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

import com.b3dgs.lionengine.RandomSource;

/**
 * Steers objects: each behavior gives the change of velocity it wants, the weighted sum is applied as an acceleration
 * limited by the {@link Steerer}, and the velocity is written into the {@link Movable} (REQ-STD-019, ADR-0230,
 * ADR-0240).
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
 * {@link #follow(double[], int, double, double, double)};</li>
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
 * index of the steerer moves on; the object seeks the next point, or arrives at the last one.</li>
 * </ul>
 *
 * <p>
 * The velocity of the movable is written by {@link #apply()} only; the wander angle and the path index of the steerer
 * are changed by their behaviors. The behaviors are summed in the order of the calls, so the same world, seed and
 * calls give the same velocities on every platform ({@link StrictMath} for the angles, within an eighth of a turn,
 * where it allocates nothing). Runtime thread only; nothing allocates.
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
    /** Horizontal component of the unit vector of the last angle given to {@link #setDirection(double)}. */
    private double directionX;
    /** Vertical component of the unit vector of the last angle given to {@link #setDirection(double)}. */
    private double directionY;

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

        final double vx = movable.getVelocityX();
        final double vy = movable.getVelocityY();
        final double length = Math.sqrt(vx * vx + vy * vy);
        double headingX = 1.0;
        double headingY = 0.0;
        if (length > 0.0)
        {
            headingX = vx / length;
            headingY = vy / length;
        }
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
        checkStarted();
        final double speed = movable.getMaxSpeed();
        if (Double.isInfinite(speed))
        {
            throw new IllegalStateException("Maximum speed of a steered object must be finite");
        }
        return speed;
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
     * Sets the unit vector of an angle: the quarter turns are taken exactly, and {@link StrictMath} computes the rest
     * within an eighth of a turn, where it reduces nothing and so allocates nothing, with the same bits on every
     * platform.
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
            cos = StrictMath.cos(rest * RADIANS);
            sin = StrictMath.sin(rest * RADIANS);
        }
        else
        {
            cos = StrictMath.sin((QUARTER_TURN - rest) * RADIANS);
            sin = StrictMath.cos((QUARTER_TURN - rest) * RADIANS);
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
