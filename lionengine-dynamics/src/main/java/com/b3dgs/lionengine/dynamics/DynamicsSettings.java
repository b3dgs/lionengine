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
package com.b3dgs.lionengine.dynamics;

/**
 * The gravity and the solver values of a {@link DynamicsSystem} (REQ-DYN-001, REQ-DYN-002, ADR-0221, ADR-0225).
 *
 * <p>
 * A plain mutable value owned by its system ({@link DynamicsSystem#getSettings()}) and read at each step, so a change
 * applies from the next step. The defaults are those of the rigid-bodies feature page: a gravity of
 * {@code (0, }{@value #DEFAULT_GRAVITY_Y}{@code )} m/s², {@value #DEFAULT_VELOCITY_ITERATIONS} velocity iterations,
 * {@value #DEFAULT_POSITION_ITERATIONS} position iterations, a slop of {@value #DEFAULT_SLOP} m, a correction factor of
 * {@value #DEFAULT_CORRECTION_FACTOR}, a restitution threshold of {@value #DEFAULT_RESTITUTION_THRESHOLD} m/s; and, by
 * ADR-0225, a friction of {@value #DEFAULT_TILE_FRICTION} and a restitution of {@value #DEFAULT_TILE_RESTITUTION} for
 * the solid tiles, the defaults of a {@link RigidBody}.
 * </p>
 *
 * <p>
 * Not thread-safe; runtime thread only, with its system.
 * </p>
 *
 * @since 11.0.0
 */
public final class DynamicsSettings
{
    /** Default horizontal gravity, in meters per second squared. */
    public static final double DEFAULT_GRAVITY_X = 0.0;
    /** Default vertical gravity, in meters per second squared, Y up. */
    public static final double DEFAULT_GRAVITY_Y = -9.81;
    /** Default number of velocity iterations per step. */
    public static final int DEFAULT_VELOCITY_ITERATIONS = 8;
    /** Default number of position iterations per step. */
    public static final int DEFAULT_POSITION_ITERATIONS = 3;
    /** Default depth a contact keeps without position correction, in meters. */
    public static final double DEFAULT_SLOP = 0.005;
    /** Default fraction of the depth beyond the slop corrected per position iteration. */
    public static final double DEFAULT_CORRECTION_FACTOR = 0.2;
    /** Default relative normal speed above which restitution applies, in meters per second. */
    public static final double DEFAULT_RESTITUTION_THRESHOLD = 1.0;
    /** Default friction of the solid tiles. */
    public static final double DEFAULT_TILE_FRICTION = RigidBody.DEFAULT_FRICTION;
    /** Default restitution of the solid tiles. */
    public static final double DEFAULT_TILE_RESTITUTION = RigidBody.DEFAULT_RESTITUTION;

    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";

    /** Horizontal gravity, in meters per second squared. */
    private double gravityX = DEFAULT_GRAVITY_X;
    /** Vertical gravity, in meters per second squared. */
    private double gravityY = DEFAULT_GRAVITY_Y;
    /** Velocity iterations. */
    private int velocityIterations = DEFAULT_VELOCITY_ITERATIONS;
    /** Position iterations. */
    private int positionIterations = DEFAULT_POSITION_ITERATIONS;
    /** Slop, in meters. */
    private double slop = DEFAULT_SLOP;
    /** Correction factor. */
    private double correctionFactor = DEFAULT_CORRECTION_FACTOR;
    /** Restitution threshold, in meters per second. */
    private double restitutionThreshold = DEFAULT_RESTITUTION_THRESHOLD;
    /** Tile friction. */
    private double tileFriction = DEFAULT_TILE_FRICTION;
    /** Tile restitution. */
    private double tileRestitution = DEFAULT_TILE_RESTITUTION;

    /**
     * Creates the default settings.
     */
    public DynamicsSettings()
    {
        super();
    }

    /**
     * Sets the gravity, applied to the dynamic bodies times their gravity scale.
     *
     * @param x The horizontal acceleration, in meters per second squared, finite.
     * @param y The vertical acceleration, in meters per second squared, Y up, finite.
     * @throws IllegalArgumentException If a value is not finite; the gravity is left unchanged.
     */
    public void setGravity(double x, double y)
    {
        if (!Double.isFinite(x) || !Double.isFinite(y))
        {
            throw new IllegalArgumentException("Gravity is not finite: " + x + SEPARATOR + y);
        }
        gravityX = x;
        gravityY = y;
    }

    /**
     * Returns the horizontal gravity.
     *
     * @return The horizontal acceleration, in meters per second squared.
     */
    public double getGravityX()
    {
        return gravityX;
    }

    /**
     * Returns the vertical gravity.
     *
     * @return The vertical acceleration, in meters per second squared, Y up.
     */
    public double getGravityY()
    {
        return gravityY;
    }

    /**
     * Sets the iterations of a step.
     *
     * @param velocity The velocity iterations of the contact impulses, positive.
     * @param position The position iterations of the correction, positive or zero ({@code 0}: no correction).
     * @throws IllegalArgumentException If a count is out of range; the counts are left unchanged.
     */
    public void setIterations(int velocity, int position)
    {
        if (velocity < 1 || position < 0)
        {
            throw new IllegalArgumentException("Iterations out of range: " + velocity + SEPARATOR + position);
        }
        velocityIterations = velocity;
        positionIterations = position;
    }

    /**
     * Returns the velocity iterations.
     *
     * @return The velocity iterations per step, positive.
     */
    public int getVelocityIterations()
    {
        return velocityIterations;
    }

    /**
     * Returns the position iterations.
     *
     * @return The position iterations per step, positive or zero.
     */
    public int getPositionIterations()
    {
        return positionIterations;
    }

    /**
     * Sets the slop: the depth a contact keeps without position correction.
     *
     * @param slop The slop, in meters, positive or zero, finite.
     * @throws IllegalArgumentException If the slop is negative or not finite; it is left unchanged.
     */
    public void setSlop(double slop)
    {
        this.slop = checkPositive(slop, "Slop");
    }

    /**
     * Returns the slop.
     *
     * @return The slop, in meters.
     */
    public double getSlop()
    {
        return slop;
    }

    /**
     * Sets the correction factor: the fraction of the depth beyond the slop corrected per position iteration.
     *
     * @param factor The factor, in {@code (0, 1]}.
     * @throws IllegalArgumentException If the factor is out of range; it is left unchanged.
     */
    public void setCorrectionFactor(double factor)
    {
        if (Double.isNaN(factor) || factor <= 0.0 || factor > 1.0)
        {
            throw new IllegalArgumentException("Correction factor outside (0, 1]: " + factor);
        }
        correctionFactor = factor;
    }

    /**
     * Returns the correction factor.
     *
     * @return The fraction of the depth beyond the slop corrected per position iteration.
     */
    public double getCorrectionFactor()
    {
        return correctionFactor;
    }

    /**
     * Sets the restitution threshold: the relative normal speed above which a contact bounces.
     *
     * @param threshold The speed, in meters per second, positive or zero, finite.
     * @throws IllegalArgumentException If the speed is negative or not finite; it is left unchanged.
     */
    public void setRestitutionThreshold(double threshold)
    {
        restitutionThreshold = checkPositive(threshold, "Restitution threshold");
    }

    /**
     * Returns the restitution threshold.
     *
     * @return The speed, in meters per second.
     */
    public double getRestitutionThreshold()
    {
        return restitutionThreshold;
    }

    /**
     * Sets the friction of the solid tiles, combined with that of a body as the square root of their product.
     *
     * @param friction The friction, positive or zero, finite.
     * @throws IllegalArgumentException If the friction is negative or not finite; it is left unchanged.
     */
    public void setTileFriction(double friction)
    {
        tileFriction = checkPositive(friction, "Tile friction");
    }

    /**
     * Returns the friction of the solid tiles.
     *
     * @return The friction.
     */
    public double getTileFriction()
    {
        return tileFriction;
    }

    /**
     * Sets the restitution of the solid tiles, combined with that of a body as the larger of the two.
     *
     * @param restitution The restitution, positive or zero, finite.
     * @throws IllegalArgumentException If the restitution is negative or not finite; it is left unchanged.
     */
    public void setTileRestitution(double restitution)
    {
        tileRestitution = checkPositive(restitution, "Tile restitution");
    }

    /**
     * Returns the restitution of the solid tiles.
     *
     * @return The restitution.
     */
    public double getTileRestitution()
    {
        return tileRestitution;
    }

    /**
     * Checks a value positive or zero and finite.
     *
     * @param value The value.
     * @param name The name of the value, for the message.
     * @return The value.
     * @throws IllegalArgumentException If the value is negative or not finite.
     */
    static double checkPositive(double value, String name)
    {
        if (!Double.isFinite(value) || value < 0.0)
        {
            throw new IllegalArgumentException(name + " is negative or not finite: " + value);
        }
        return value;
    }
}
