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
 * The gravity, the solver, the sleep and the push values of a {@link DynamicsSystem} (REQ-DYN-001, REQ-DYN-002,
 * REQ-DYN-003, REQ-DYN-005, ADR-0221, ADR-0227, ADR-0233, ADR-0256).
 *
 * <p>
 * A plain mutable value owned by its system ({@link DynamicsSystem#getSettings()}) and read at each step, so a change
 * applies from the next step. The defaults are those of the rigid-bodies feature page: a gravity of
 * {@code (0, }{@value #DEFAULT_GRAVITY_Y}{@code )} m/s², {@value #DEFAULT_VELOCITY_ITERATIONS} velocity iterations,
 * {@value #DEFAULT_POSITION_ITERATIONS} position iterations, a slop of {@value #DEFAULT_SLOP} m, a correction factor of
 * {@value #DEFAULT_CORRECTION_FACTOR}, a restitution threshold of {@value #DEFAULT_RESTITUTION_THRESHOLD} m/s, a sleep
 * time of {@value #DEFAULT_SLEEP_TIME} s under a linear speed of {@value #DEFAULT_SLEEP_SPEED} m/s and an angular speed
 * of {@value #DEFAULT_SLEEP_SPIN} degrees/s; by ADR-0227, a friction of {@value #DEFAULT_TILE_FRICTION} and a
 * restitution of {@value #DEFAULT_TILE_RESTITUTION} for the solid tiles, the defaults of a {@link RigidBody}; by
 * ADR-0233, sleeping enabled; a push force of {@value #DEFAULT_PUSH_FORCE} N for the movers of a collision system
 * walking into a dynamic body ({@link DynamicsSystem#attach(com.b3dgs.lionengine.traits.CollisionSystem,
 * com.b3dgs.lionengine.ecs.TraitStorage, com.b3dgs.lionengine.ecs.TraitStorage)}).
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
    /** Default time an island stays under the sleep speeds before it sleeps, in seconds. */
    public static final double DEFAULT_SLEEP_TIME = 0.5;
    /** Default linear speed under which a body may sleep, in meters per second. */
    public static final double DEFAULT_SLEEP_SPEED = 0.01;
    /** Default angular speed under which a body may sleep, in degrees per second. */
    public static final double DEFAULT_SLEEP_SPIN = 2.0;
    /** Default force bounding the push of a mover walking into a dynamic body, in newtons. */
    public static final double DEFAULT_PUSH_FORCE = 500.0;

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
    /** Sleep time, in seconds. */
    private double sleepTime = DEFAULT_SLEEP_TIME;
    /** Sleep linear speed, in meters per second. */
    private double sleepSpeed = DEFAULT_SLEEP_SPEED;
    /** Sleep angular speed, in degrees per second. */
    private double sleepSpin = DEFAULT_SLEEP_SPIN;
    /** Whether bodies may sleep. */
    private boolean sleepEnabled = true;
    /** Push force, in newtons. */
    private double pushForce = DEFAULT_PUSH_FORCE;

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
        this.slop = Checks.positive(slop, "Slop");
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
        restitutionThreshold = Checks.positive(threshold, "Restitution threshold");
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
        tileFriction = Checks.positive(friction, "Tile friction");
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
        tileRestitution = Checks.positive(restitution, "Tile restitution");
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
     * Sets when an island sleeps: once each of its dynamic bodies stayed under both speeds for the time.
     *
     * @param time The time, in seconds, positive or zero, finite.
     * @param speed The linear speed, in meters per second, positive or zero, finite.
     * @param spin The angular speed, in degrees per second, positive or zero, finite.
     * @throws IllegalArgumentException If a value is negative or not finite; the values are left unchanged.
     */
    public void setSleep(double time, double speed, double spin)
    {
        Checks.positive(time, "Sleep time");
        Checks.positive(speed, "Sleep speed");
        sleepSpin = Checks.positive(spin, "Sleep spin");
        sleepTime = time;
        sleepSpeed = speed;
    }

    /**
     * Returns the sleep time.
     *
     * @return The time an island stays under the sleep speeds before it sleeps, in seconds.
     */
    public double getSleepTime()
    {
        return sleepTime;
    }

    /**
     * Returns the sleep speed.
     *
     * @return The linear speed under which a body may sleep, in meters per second.
     */
    public double getSleepSpeed()
    {
        return sleepSpeed;
    }

    /**
     * Returns the sleep spin.
     *
     * @return The angular speed under which a body may sleep, in degrees per second.
     */
    public double getSleepSpin()
    {
        return sleepSpin;
    }

    /**
     * Enables or disables sleeping: disabled, no body falls asleep and the sleeping bodies wake at the next step.
     *
     * @param enabled {@code true} to let the bodies sleep (the default).
     */
    public void setSleepEnabled(boolean enabled)
    {
        sleepEnabled = enabled;
    }

    /**
     * Tells whether the bodies may sleep.
     *
     * @return {@code true} if sleeping is enabled.
     */
    public boolean isSleepEnabled()
    {
        return sleepEnabled;
    }

    /**
     * Sets the push force: the impulse a mover of an attached collision system gives in a step to a dynamic body it
     * walks into is at most this force times the step.
     *
     * @param force The force, in newtons, positive or zero (zero: the movers push nothing), finite.
     * @throws IllegalArgumentException If the force is negative or not finite; the force is left unchanged.
     */
    public void setPushForce(double force)
    {
        pushForce = Checks.positive(force, "Push force");
    }

    /**
     * Returns the push force.
     *
     * @return The force bounding the push of a mover, in newtons.
     */
    public double getPushForce()
    {
        return pushForce;
    }
}
