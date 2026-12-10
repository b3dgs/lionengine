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
package com.b3dgs.lionengine.examples.tutorial.platformer;

/**
 * The walk of a hedgehog: back and forth between two positions, at a constant speed.
 *
 * <p>
 * The patrol knows no engine type: it answers, from the position of the hedgehog and its current velocity, the
 * velocity it must have for the next step ({@link #getVelocity(double, double)}). A hedgehog that reaches or passes an
 * end turns back; between the ends it keeps its direction. A system of the world ({@link Hedgehogs}) asks it at each
 * step and the standard movement system moves the hedgehog.
 * </p>
 *
 * @since 11.0.0
 */
public final class Patrol
{
    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";

    /** The left end of the walk: the leftmost center of the hedgehog, in meters. */
    private final double left;
    /** The right end of the walk: the rightmost center of the hedgehog, in meters. */
    private final double right;
    /** The walking speed, in meters per second. */
    private final double speed;

    /**
     * Creates a patrol.
     *
     * @param left The left end of the walk, in meters.
     * @param right The right end of the walk, in meters, not left of {@code left}.
     * @param speed The walking speed, in meters per second, positive.
     * @throws IllegalArgumentException If the ends are swapped or the speed is not positive.
     */
    public Patrol(double left, double right, double speed)
    {
        super();

        if (right < left || speed <= 0.0)
        {
            throw new IllegalArgumentException("Invalid patrol: " + left + SEPARATOR + right + SEPARATOR + speed);
        }
        this.left = left;
        this.right = right;
        this.speed = speed;
    }

    // #region patrol
    /**
     * Returns the velocity of the hedgehog for the next step: toward the right from the left end, toward the left from
     * the right end, otherwise the same direction as now (toward the left when standing still).
     *
     * @param x The center of the hedgehog, in meters.
     * @param velocity The current horizontal velocity, in meters per second.
     * @return The horizontal velocity for the next step, {@code speed} or {@code -speed}.
     */
    public double getVelocity(double x, double velocity)
    {
        final double next;
        if (x <= left)
        {
            next = speed;
        }
        else if (x >= right)
        {
            next = -speed;
        }
        else
        {
            next = velocity > 0.0 ? speed : -speed;
        }
        return next;
    }
    // #endregion patrol

    /**
     * Returns the left end of the walk.
     *
     * @return The leftmost center, in meters.
     */
    public double getLeft()
    {
        return left;
    }

    /**
     * Returns the right end of the walk.
     *
     * @return The rightmost center, in meters.
     */
    public double getRight()
    {
        return right;
    }

    /**
     * Returns the walking speed.
     *
     * @return The speed, in meters per second.
     */
    public double getSpeed()
    {
        return speed;
    }
}
