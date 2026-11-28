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

import com.b3dgs.lionengine.ecs.TraitType;

/**
 * A game-defined trait, written on the model of the standard traits: the patrol of a guard walking between two
 * bounds (REQ-STD-007, REQ-TRAIT-001, ADR-0011, ADR-0034, ADR-0085).
 *
 * <p>
 * Data only, its step logic in one package-private method called by {@link PatrolSystem}, as the standard
 * {@code Gravity} is accelerated by {@code GravitySystem}. Fields:
 * </p>
 * <ul>
 * <li>the bounds ({@link #getMinX()}, {@link #getMaxX()}), in meters, the center X positions the guard turns at,
 * finite, {@code minX <= maxX};</li>
 * <li>the speed ({@link #getSpeed()}), in meters per second, positive or zero, finite;</li>
 * <li>the direction ({@link #isMovingRight()}), written by {@link PatrolSystem} only.</li>
 * </ul>
 *
 * <p>
 * A new or reset instance has the bounds {@code (0, 0)}, the speed {@code 0} and moves right. Interactions:
 * {@link PatrolSystem} (slot {@value PatrolSystem#SLOT}, a game decision that sets velocities, between the standard
 * {@code Jump} at 1000 and {@code Gravity} at 2000, ADR-0034) sets the horizontal velocity of the {@code Movable} of
 * each object having a {@code Transformable}, a {@code Movable} and a {@link Patrol}, the vertical velocity kept for
 * the gravity; the movement then moves the guard and the collision keeps it on the tiles. Registered in a world with
 * {@link #TYPE}; instances are pooled by the world and must not be kept after their removal. Runtime thread only.
 * </p>
 *
 * <p>
 * Memory: 40 bytes per instance on the desktop JVM (64-bit HotSpot, compressed class pointers), measured with the
 * per-thread allocation counter by {@code PatrolMemoryTest}, as the standard traits (ADR-0034).
 * </p>
 *
 * @since 11.0.0
 */
public final class Patrol
{
    /**
     * The trait type to register in a world: creates instances in their reset state and resets them on removal.
     * Shared by every world, which each register it once.
     */
    public static final TraitType<Patrol> TYPE = new TraitType<>()
    {
        @Override
        public Patrol create()
        {
            return new Patrol();
        }

        @Override
        public void reset(Patrol trait)
        {
            trait.minX = 0.0;
            trait.maxX = 0.0;
            trait.speed = 0.0;
            trait.movingRight = true;
        }
    };

    /** Left bound of the center X, in meters. */
    private double minX;
    /** Right bound of the center X, in meters. */
    private double maxX;
    /** Walking speed, in meters per second. */
    private double speed;
    /** {@code true} while walking right. */
    private boolean movingRight = true;

    /**
     * Creates a patrol in its reset state: bounds {@code (0, 0)}, no speed, moving right.
     */
    public Patrol()
    {
        super();
    }

    /**
     * Returns the left bound.
     *
     * @return The center X the guard turns right at, in meters.
     */
    public double getMinX()
    {
        return minX;
    }

    /**
     * Returns the right bound.
     *
     * @return The center X the guard turns left at, in meters.
     */
    public double getMaxX()
    {
        return maxX;
    }

    /**
     * Sets the bounds.
     *
     * @param minX The center X the guard turns right at, in meters, finite.
     * @param maxX The center X the guard turns left at, in meters, finite, at least {@code minX}.
     * @throws IllegalArgumentException If a bound is not finite or {@code minX > maxX}.
     */
    public void setBounds(double minX, double maxX)
    {
        if (!Double.isFinite(minX) || !Double.isFinite(maxX) || minX > maxX)
        {
            throw new IllegalArgumentException("Bounds are not finite or not ordered: " + minX + ", " + maxX);
        }
        this.minX = minX;
        this.maxX = maxX;
    }

    /**
     * Returns the speed.
     *
     * @return The walking speed, in meters per second.
     */
    public double getSpeed()
    {
        return speed;
    }

    /**
     * Sets the speed.
     *
     * @param speed The walking speed, in meters per second, positive or zero, finite.
     * @throws IllegalArgumentException If the speed is negative or not finite.
     */
    public void setSpeed(double speed)
    {
        if (speed < 0.0 || !Double.isFinite(speed))
        {
            throw new IllegalArgumentException("Speed is negative or not finite: " + speed);
        }
        this.speed = speed;
    }

    /**
     * Tells the direction.
     *
     * @return {@code true} while walking right, {@code false} while walking left.
     */
    public boolean isMovingRight()
    {
        return movingRight;
    }

    /**
     * Turns at a bound and returns the horizontal velocity: left from the right bound, right from the left bound.
     *
     * @param x The center X of the guard, in meters.
     * @return The horizontal velocity, in meters per second: {@code speed} walking right, {@code -speed} walking left.
     */
    double walk(double x)
    {
        if (x >= maxX)
        {
            movingRight = false;
        }
        else if (x <= minX)
        {
            movingRight = true;
        }
        final double velocity;
        if (movingRight)
        {
            velocity = speed;
        }
        else
        {
            velocity = -speed;
        }
        return velocity;
    }
}
