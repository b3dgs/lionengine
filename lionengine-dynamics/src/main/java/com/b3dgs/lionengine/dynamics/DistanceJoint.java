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

import com.b3dgs.lionengine.Checks;

/**
 * A distance joint: its two anchors keep a length, rigid, or as a spring of a frequency and a damping ratio
 * (REQ-DYN-004, ADR-0221, ADR-0239).
 *
 * <p>
 * Created by {@link DynamicsSystem#createDistanceJoint(long, long, double, double, double, double)} with the length
 * between its anchors at creation, rigid. A rigid joint keeps the length exactly, its error corrected in the position
 * iterations; a spring ({@link #setSpring(double, double)}, a frequency above {@code 0}) pulls the anchors toward the
 * length with the stiffness and damping of a mass on a spring of that frequency, in hertz, and damping ratio
 * ({@code 1} for critical damping), the mass being the effective mass of the joint, and is not corrected in position.
 * The joint pushes as it pulls: it is a rod, not a rope. Anchors on the centers of mass leave the rotation of the
 * bodies free.
 * </p>
 *
 * @since 11.0.0
 */
public final class DistanceJoint extends Joint
{
    /** Name of the length. */
    private static final String LENGTH_NAME = "Length";
    /** Distance under which the anchors have no direction, in meters. */
    private static final double TINY = 1.0E-9;

    /** Length, in meters. */
    private double length;
    /** Spring frequency, in hertz, {@code 0} for rigid. */
    private double frequency;
    /** Spring damping ratio. */
    private double dampingRatio;
    /** Accumulated impulse, in newton seconds. */
    private double impulse;
    /** Direction from the anchor of {@code A} to the anchor of {@code B}, horizontal. */
    private double directionX;
    /** Direction from the anchor of {@code A} to the anchor of {@code B}, vertical. */
    private double directionY;
    /** Effective mass along the direction, in kilograms. */
    private double mass;
    /** Softness of the spring, in seconds per kilogram, {@code 0} for rigid. */
    private double gamma;
    /** Velocity bias of the spring, in meters per second. */
    private double bias;

    /**
     * Creates a rigid distance joint.
     *
     * @param owner The joints owning it.
     * @param objectA The first object.
     * @param objectB The second object.
     * @param frame The anchors in the frame of each body and the reference angle.
     * @param length The length, in meters, positive and finite.
     */
    DistanceJoint(Joints owner, long objectA, long objectB, double[] frame, double length)
    {
        super(owner, objectA, objectB, frame);
        this.length = Checks.positive(length, LENGTH_NAME);
    }

    /**
     * Returns the length.
     *
     * @return The length kept between the anchors, in meters.
     */
    public double getLength()
    {
        return length;
    }

    /**
     * Sets the length, from the next step, and wakes the bodies.
     *
     * @param length The length, in meters, positive and finite.
     * @throws IllegalArgumentException If the length is not positive and finite.
     */
    public void setLength(double length)
    {
        this.length = Checks.positive(length, LENGTH_NAME);
        changed();
    }

    /**
     * Returns the spring frequency.
     *
     * @return The frequency, in hertz, {@code 0} for a rigid joint (the default).
     */
    public double getFrequency()
    {
        return frequency;
    }

    /**
     * Returns the spring damping ratio.
     *
     * @return The damping ratio, {@code 0} by default.
     */
    public double getDampingRatio()
    {
        return dampingRatio;
    }

    /**
     * Makes the joint a spring, or rigid again, from the next step, and wakes the bodies.
     *
     * @param frequency The frequency, in hertz, positive or zero and finite: {@code 0} for a rigid joint.
     * @param dampingRatio The damping ratio, positive or zero and finite: {@code 0} for no damping, {@code 1} for
     *            critical damping.
     * @throws IllegalArgumentException If a value is negative or not finite.
     */
    public void setSpring(double frequency, double dampingRatio)
    {
        final double checkedFrequency = Checks.notNegative(frequency, "Frequency");
        this.dampingRatio = Checks.notNegative(dampingRatio, "Damping ratio");
        this.frequency = checkedFrequency;
        changed();
    }

    @Override
    void prepare(Bodies bodies, double step)
    {
        placeArms(bodies);
        directionX = gapX(bodies);
        directionY = gapY(bodies);
        final double current = Math.sqrt(directionX * directionX + directionY * directionY);
        if (current > TINY)
        {
            directionX /= current;
            directionY /= current;
        }
        else
        {
            directionX = 0.0;
            directionY = 0.0;
        }
        double inverse = inverseMass(bodies, directionX, directionY);
        gamma = 0.0;
        bias = 0.0;
        if (frequency > 0.0 && inverse > 0.0)
        {
            final double massSpring = 1.0 / inverse;
            final double omega = 2.0 * Math.PI * frequency;
            final double damping = 2.0 * massSpring * dampingRatio * omega;
            final double stiffness = massSpring * omega * omega;
            final double soft = step * (damping + step * stiffness);
            gamma = soft > 0.0 ? 1.0 / soft : 0.0;
            bias = (current - length) * step * stiffness * gamma;
            inverse += gamma;
        }
        mass = inverse > 0.0 ? 1.0 / inverse : 0.0;
        applyImpulse(bodies, impulse * directionX, impulse * directionY, 0.0);
    }

    @Override
    void solveVelocity(Bodies bodies)
    {
        final double speed = relativeSpeedX(bodies) * directionX + relativeSpeedY(bodies) * directionY;
        final double lambda = -mass * (speed + bias + gamma * impulse);
        impulse += lambda;
        applyImpulse(bodies, lambda * directionX, lambda * directionY, 0.0);
    }

    @Override
    void solvePosition(Bodies bodies)
    {
        if (Double.compare(frequency, 0.0) == 0)
        {
            placeArms(bodies);
            final double gapX = gapX(bodies);
            final double gapY = gapY(bodies);
            final double current = Math.sqrt(gapX * gapX + gapY * gapY);
            final double ux = current > TINY ? gapX / current : 0.0;
            final double uy = current > TINY ? gapY / current : 0.0;
            final double inverse = inverseMass(bodies, ux, uy);
            if (current > TINY && inverse > 0.0)
            {
                final double move = -(current - length) / inverse;
                applyMove(bodies, move * ux, move * uy, 0.0);
            }
        }
    }

    /**
     * Returns the inverse effective mass of the joint along a direction.
     *
     * @param bodies The bodies.
     * @param ux The direction horizontal component, unit.
     * @param uy The direction vertical component.
     * @return The inverse effective mass, per kilogram.
     */
    private double inverseMass(Bodies bodies, double ux, double uy)
    {
        final double crossA = armAX * uy - armAY * ux;
        final double crossB = armBX * uy - armBY * ux;
        return inverseMass(bodies)
               + bodies.invInertia[indexA] * crossA * crossA
               + bodies.invInertia[indexB] * crossB * crossB;
    }
}
