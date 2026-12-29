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
 * The angle, the velocities and the sleep of a rigid body, written by the game between the steps and by each step
 * (REQ-DYN-001, REQ-DYN-003, ADR-0233).
 */
final class BodyMotion
{
    /** Angle, in degrees. */
    double angle;
    /** Horizontal velocity, in meters per second. */
    double velocityX;
    /** Vertical velocity, in meters per second. */
    double velocityY;
    /** Angular velocity, in degrees per second. */
    double angularVelocity;
    /** Sleep state. */
    boolean sleeping;
    /** Time spent under the sleep speeds, in seconds, counted by the step (ADR-0233). */
    double sleepTime;
    /** Whether a step wrote the body back since its creation (ADR-0233). */
    boolean stepped;

    /**
     * Creates the motion of a body at rest, awake.
     */
    BodyMotion()
    {
        super();
    }

    /**
     * Writes the angle and the velocities computed by a step.
     *
     * @param newAngle The angle, in degrees, normalized.
     * @param newVelocityX The horizontal velocity, in meters per second.
     * @param newVelocityY The vertical velocity, in meters per second.
     * @param newAngularVelocity The angular velocity, in degrees per second.
     */
    void set(double newAngle, double newVelocityX, double newVelocityY, double newAngularVelocity)
    {
        angle = newAngle;
        velocityX = newVelocityX;
        velocityY = newVelocityY;
        angularVelocity = newAngularVelocity;
        stepped = true;
    }

    /**
     * Sets the velocities to {@code 0}.
     */
    void stop()
    {
        velocityX = 0.0;
        velocityY = 0.0;
        angularVelocity = 0.0;
    }

    /**
     * Wakes the body: awake, the time it has spent still reset.
     */
    void wake()
    {
        sleeping = false;
        sleepTime = 0.0;
    }

    /**
     * Resets to the state of a new body.
     */
    void clear()
    {
        angle = 0.0;
        stop();
        wake();
        stepped = false;
    }
}
