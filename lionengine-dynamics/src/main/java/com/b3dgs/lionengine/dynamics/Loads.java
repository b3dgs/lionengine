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
 * The forces, torques and impulses applied to a {@link RigidBody} until the next step (REQ-DYN-001, ADR-0227).
 *
 * <p>
 * A force or an impulse at a world point is kept as its sum and its moment about the world origin, so that its moment
 * about the center of mass at the step, {@code (p - c) x F = p x F - c x F}, needs no point to be stored: nothing is
 * allocated. Cleared after each step.
 * </p>
 */
final class Loads
{
    /** Sum of the forces, horizontal, in newtons. */
    private double forceX;
    /** Sum of the forces, vertical, in newtons. */
    private double forceY;
    /** Sum of the forces applied at a point, horizontal, in newtons. */
    private double pointForceX;
    /** Sum of the forces applied at a point, vertical, in newtons. */
    private double pointForceY;
    /** Sum of the torques and of the moments of the point forces about the origin, in newton meters. */
    private double moment;
    /** Sum of the impulses, horizontal, in newton seconds. */
    private double impulseX;
    /** Sum of the impulses, vertical, in newton seconds. */
    private double impulseY;
    /** Sum of the impulses applied at a point, horizontal, in newton seconds. */
    private double pointImpulseX;
    /** Sum of the impulses applied at a point, vertical, in newton seconds. */
    private double pointImpulseY;
    /** Sum of the moments of the point impulses about the origin, in newton meter seconds. */
    private double angularImpulse;

    /**
     * Creates empty loads.
     */
    Loads()
    {
        super();
    }

    /**
     * Adds a force at the center of mass.
     *
     * @param x The horizontal force, in newtons.
     * @param y The vertical force, in newtons.
     */
    void addForce(double x, double y)
    {
        forceX += x;
        forceY += y;
    }

    /**
     * Adds a force at a world point.
     *
     * @param x The horizontal force, in newtons.
     * @param y The vertical force, in newtons.
     * @param pointX The point horizontal coordinate, in meters.
     * @param pointY The point vertical coordinate, in meters.
     */
    void addForceAt(double x, double y, double pointX, double pointY)
    {
        addForce(x, y);
        pointForceX += x;
        pointForceY += y;
        moment += pointX * y - pointY * x;
    }

    /**
     * Adds a torque.
     *
     * @param torque The torque, in newton meters.
     */
    void addTorque(double torque)
    {
        moment += torque;
    }

    /**
     * Adds an impulse at the center of mass.
     *
     * @param x The horizontal impulse, in newton seconds.
     * @param y The vertical impulse, in newton seconds.
     */
    void addImpulse(double x, double y)
    {
        impulseX += x;
        impulseY += y;
    }

    /**
     * Adds an impulse at a world point.
     *
     * @param x The horizontal impulse, in newton seconds.
     * @param y The vertical impulse, in newton seconds.
     * @param pointX The point horizontal coordinate, in meters.
     * @param pointY The point vertical coordinate, in meters.
     */
    void addImpulseAt(double x, double y, double pointX, double pointY)
    {
        addImpulse(x, y);
        pointImpulseX += x;
        pointImpulseY += y;
        angularImpulse += pointX * y - pointY * x;
    }

    /**
     * Returns the horizontal force.
     *
     * @return The sum of the forces, horizontal, in newtons.
     */
    double getForceX()
    {
        return forceX;
    }

    /**
     * Returns the vertical force.
     *
     * @return The sum of the forces, vertical, in newtons.
     */
    double getForceY()
    {
        return forceY;
    }

    /**
     * Returns the torque about a center of mass.
     *
     * @param centerX The center horizontal coordinate, in meters.
     * @param centerY The center vertical coordinate, in meters.
     * @return The torque, in newton meters.
     */
    double getTorque(double centerX, double centerY)
    {
        return moment - (centerX * pointForceY - centerY * pointForceX);
    }

    /**
     * Returns the horizontal impulse.
     *
     * @return The sum of the impulses, horizontal, in newton seconds.
     */
    double getImpulseX()
    {
        return impulseX;
    }

    /**
     * Returns the vertical impulse.
     *
     * @return The sum of the impulses, vertical, in newton seconds.
     */
    double getImpulseY()
    {
        return impulseY;
    }

    /**
     * Returns the angular impulse about a center of mass.
     *
     * @param centerX The center horizontal coordinate, in meters.
     * @param centerY The center vertical coordinate, in meters.
     * @return The angular impulse, in newton meter seconds.
     */
    double getAngularImpulse(double centerX, double centerY)
    {
        return angularImpulse - (centerX * pointImpulseY - centerY * pointImpulseX);
    }

    /**
     * Removes every load.
     */
    void clear()
    {
        forceX = 0.0;
        forceY = 0.0;
        pointForceX = 0.0;
        pointForceY = 0.0;
        moment = 0.0;
        impulseX = 0.0;
        impulseY = 0.0;
        pointImpulseX = 0.0;
        pointImpulseY = 0.0;
        angularImpulse = 0.0;
    }
}
