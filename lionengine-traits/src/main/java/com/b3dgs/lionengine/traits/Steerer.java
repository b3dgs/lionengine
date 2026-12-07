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

import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitType;

/**
 * Standard trait: the steering of an object, its acceleration limit and the state of its behaviors (REQ-STD-019,
 * ADR-0230, ADR-0240).
 *
 * <p>
 * Data only, no logic. Fields:
 * </p>
 *
 * <ul>
 * <li>the maximum acceleration ({@link #getMaxAcceleration()}), in meters per second squared: a limit on the
 * <b>magnitude</b> of the acceleration a {@link Steering} applies, positive, {@link Double#POSITIVE_INFINITY} for no
 * limit (the velocity then reaches the wanted one in one step);</li>
 * <li>the wander angle ({@link #getWanderAngle()}), in degrees in {@code [0, 360)}, counter-clockwise from the heading
 * of the object, moved by
 * {@link Steering#wander(double, double, double, com.b3dgs.lionengine.RandomSource, double)};</li>
 * <li>the path index ({@link #getPathIndex()}), the index of the next point of the path the object follows, moved on by
 * {@link Steering#follow(double[], int, double, double, double)}; the game sets it back to {@code 0} for a new
 * path.</li>
 * </ul>
 *
 * <p>
 * A new or reset instance has no acceleration limit, a wander angle of {@code 0} and a path index of {@code 0}.
 * </p>
 *
 * <p>
 * Interactions: an object steered has a {@link Transformable}, a {@link Movable} with a finite maximum speed and a
 * {@link Steerer}; a game system of the decision band (slots 1000 to 2000, ADR-0034) steers it with a {@link Steering},
 * which writes the velocity of the {@link Movable} that {@link MovementSystem} then applies. Registered in a world with
 * {@link #TYPE}; instances are pooled by the world and must not be kept after their removal. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class Steerer
{
    /**
     * The trait type to register in a world: creates instances without acceleration limit, with a wander angle and a
     * path index of {@code 0}, and resets them to that state on removal. Shared by every world, which each register it
     * once.
     */
    public static final TraitType<Steerer> TYPE = new TraitType<>()
    {
        @Override
        public Steerer create()
        {
            return new Steerer();
        }

        @Override
        public void reset(Steerer trait)
        {
            trait.maxAcceleration = Double.POSITIVE_INFINITY;
            trait.wanderAngle = 0.0;
            trait.pathIndex = 0;
        }
    };

    /**
     * The factory of the registry id {@code lionengine:steerer} for object definition files (REQ-RT-007, REQ-DEF-002,
     * ADR-0137, ADR-0240): register it with the storage of {@link #TYPE} in a {@link TraitFactoryRegistry}.
     *
     * <p>
     * Parameter: {@code maxAcceleration} (m/s&sup2;, positive, no limit by default). The wander angle and the path
     * index are runtime state, not parameters: a created steerer has both at {@code 0}.
     * </p>
     */
    public static final TraitFactory<Steerer> FACTORY = parameters ->
    {
        final String name = "maxAcceleration";
        final double readMaxAcceleration = Parameters.limit(parameters, name);
        if (readMaxAcceleration == 0.0)
        {
            throw parameters.createError(name, "Not positive: " + readMaxAcceleration);
        }
        return trait -> trait.setMaxAcceleration(readMaxAcceleration);
    };

    /** A full turn, in degrees. */
    private static final double FULL_TURN = 360.0;

    /** Maximum magnitude of the acceleration, in meters per second squared. */
    private double maxAcceleration = Double.POSITIVE_INFINITY;
    /** Wander angle, in degrees in {@code [0, 360)}. */
    private double wanderAngle;
    /** Index of the next point of the path. */
    private int pathIndex;

    /**
     * Creates a steerer in its reset state: no acceleration limit, a wander angle and a path index of {@code 0}.
     */
    public Steerer()
    {
        super();
    }

    /**
     * Returns the maximum acceleration.
     *
     * @return The maximum magnitude of the acceleration, in meters per second squared, positive,
     *         {@link Double#POSITIVE_INFINITY} for none.
     */
    public double getMaxAcceleration()
    {
        return maxAcceleration;
    }

    /**
     * Sets the maximum acceleration.
     *
     * @param maxAcceleration The maximum magnitude of the acceleration, in meters per second squared, positive,
     *            {@link Double#POSITIVE_INFINITY} for none.
     * @throws IllegalArgumentException If the maximum acceleration is zero, negative or not a number.
     */
    public void setMaxAcceleration(double maxAcceleration)
    {
        if (maxAcceleration <= 0.0 || Double.isNaN(maxAcceleration))
        {
            throw new IllegalArgumentException("Maximum acceleration is not positive: " + maxAcceleration);
        }
        this.maxAcceleration = maxAcceleration;
    }

    /**
     * Returns the wander angle.
     *
     * @return The wander angle, in degrees in {@code [0, 360)}, counter-clockwise from the heading of the object.
     */
    public double getWanderAngle()
    {
        return wanderAngle;
    }

    /**
     * Sets the wander angle.
     *
     * @param wanderAngle The wander angle, in degrees in {@code [0, 360)}, counter-clockwise from the heading of the
     *            object.
     * @throws IllegalArgumentException If the angle is outside {@code [0, 360)} or not a number.
     */
    public void setWanderAngle(double wanderAngle)
    {
        if (wanderAngle < 0.0 || wanderAngle >= FULL_TURN || Double.isNaN(wanderAngle))
        {
            throw new IllegalArgumentException("Wander angle outside [0, 360): " + wanderAngle);
        }
        this.wanderAngle = wanderAngle;
    }

    /**
     * Returns the path index.
     *
     * @return The index of the next point of the path the object follows, from {@code 0}.
     */
    public int getPathIndex()
    {
        return pathIndex;
    }

    /**
     * Sets the path index, {@code 0} for a new path.
     *
     * @param pathIndex The index of the next point of the path, from {@code 0}.
     * @throws IllegalArgumentException If the index is negative.
     */
    public void setPathIndex(int pathIndex)
    {
        if (pathIndex < 0)
        {
            throw new IllegalArgumentException("Path index is negative: " + pathIndex);
        }
        this.pathIndex = pathIndex;
    }
}
