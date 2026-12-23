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
 * A revolute joint: two bodies share an anchor point and turn about it, with optional lower and upper angles and a
 * motor (REQ-DYN-004, ADR-0016, ADR-0221, ADR-0239).
 *
 * <p>
 * Created by {@link DynamicsSystem#createRevoluteJoint(long, long, double, double)} at a world point, without limits
 * and without motor. Its angle ({@link #getAngle()}) is the angle of {@code B} minus the angle of {@code A}, minus that
 * difference at creation, in degrees, counter-clockwise positive, as a signed difference in {@code (-180, 180]}
 * (ADR-0016): {@code 0} at creation. With limits ({@link #setLimits(double, double)}), the angle stays between the
 * lower and the upper angles, both in {@code [-180, 180]}. With a motor ({@link #setMotor(double, double)}), the joint
 * drives the speed of {@code B} relative to {@code A} toward the motor speed, in degrees per second, with a torque of
 * at most the maximum torque, in newton meters. The limits and the motor act only when a body turns (neither of fixed
 * rotation nor both of infinite mass).
 * </p>
 *
 * @since 11.0.0
 */
public final class RevoluteJoint extends Joint
{
    /** Lowest limit angle, in degrees. */
    private static final double MIN_ANGLE = -180.0;
    /** Highest limit angle, in degrees. */
    private static final double MAX_ANGLE = 180.0;

    /** Whether the limits are set. */
    private boolean limited;
    /** Lower angle, in degrees. */
    private double lower;
    /** Upper angle, in degrees. */
    private double upper;
    /** Whether the motor is set. */
    private boolean motor;
    /** Motor speed, in degrees per second. */
    private double motorSpeed;
    /** Maximum motor torque, in newton meters. */
    private double maxTorque;
    /** Angle at the end of the last step, in degrees. */
    private double angle;
    /** Accumulated point impulse, horizontal, in newton seconds. */
    private double impulseX;
    /** Accumulated point impulse, vertical, in newton seconds. */
    private double impulseY;
    /** Accumulated motor impulse, in newton meter seconds. */
    private double motorImpulse;
    /** Accumulated lower limit impulse, in newton meter seconds. */
    private double lowerImpulse;
    /** Accumulated upper limit impulse, in newton meter seconds. */
    private double upperImpulse;
    /** Point matrix, first diagonal term. */
    private double k11;
    /** Point matrix, cross term. */
    private double k12;
    /** Point matrix, second diagonal term. */
    private double k22;
    /** Axial mass, in kilogram square meters, {@code 0} when no body turns. */
    private double axialMass;
    /** Angle of the step, in radians. */
    private double stepAngle;
    /** The step, in seconds. */
    private double step;

    /**
     * Creates a revolute joint.
     *
     * @param owner The joints owning it.
     * @param objectA The first object.
     * @param objectB The second object.
     * @param frame The anchors in the frame of each body and the reference angle.
     */
    RevoluteJoint(Joints owner, long objectA, long objectB, double[] frame)
    {
        super(owner, objectA, objectB, frame);
    }

    /**
     * Returns the angle of {@code B} relative to {@code A}.
     *
     * @return The angle at the end of the last step that solved the joint ({@code 0} before), in degrees, in
     *         {@code (-180, 180]}, {@code 0} at creation.
     */
    public double getAngle()
    {
        return angle;
    }

    /**
     * Tells whether the joint has limits.
     *
     * @return {@code true} if the angle is kept between the lower and the upper angles; {@code false} by default.
     */
    public boolean hasLimits()
    {
        return limited;
    }

    /**
     * Returns the lower angle.
     *
     * @return The lower angle, in degrees, {@code 0} without limits.
     */
    public double getLowerAngle()
    {
        return lower;
    }

    /**
     * Returns the upper angle.
     *
     * @return The upper angle, in degrees, {@code 0} without limits.
     */
    public double getUpperAngle()
    {
        return upper;
    }

    /**
     * Sets the limits, from the next step, and wakes the bodies.
     *
     * @param lower The lower angle, in degrees, in {@code [-180, 180]}.
     * @param upper The upper angle, in degrees, in {@code [lower, 180]}.
     * @throws IllegalArgumentException If an angle is not finite, outside {@code [-180, 180]}, or the lower above the
     *             upper.
     */
    public void setLimits(double lower, double upper)
    {
        Checks.finite(lower, "Lower angle");
        Checks.finite(upper, "Upper angle");
        if (lower < MIN_ANGLE || upper > MAX_ANGLE || lower > upper)
        {
            throw new IllegalArgumentException("Limits outside [-180, 180] or reversed: " + lower + ", " + upper);
        }
        this.lower = lower;
        this.upper = upper;
        limited = true;
        changed();
    }

    /**
     * Removes the limits, from the next step, and wakes the bodies.
     */
    public void clearLimits()
    {
        limited = false;
        lower = 0.0;
        upper = 0.0;
        lowerImpulse = 0.0;
        upperImpulse = 0.0;
        changed();
    }

    /**
     * Tells whether the joint has a motor.
     *
     * @return {@code true} if a motor drives the joint; {@code false} by default.
     */
    public boolean hasMotor()
    {
        return motor;
    }

    /**
     * Returns the motor speed.
     *
     * @return The speed of {@code B} relative to {@code A} the motor drives, in degrees per second, counter-clockwise
     *         positive, {@code 0} without motor.
     */
    public double getMotorSpeed()
    {
        return motorSpeed;
    }

    /**
     * Returns the maximum motor torque.
     *
     * @return The torque, in newton meters, {@code 0} without motor.
     */
    public double getMaxMotorTorque()
    {
        return maxTorque;
    }

    /**
     * Sets the motor, from the next step, and wakes the bodies.
     *
     * @param speed The speed of {@code B} relative to {@code A}, in degrees per second, counter-clockwise positive,
     *            finite.
     * @param maxTorque The maximum torque, in newton meters, positive or zero and finite.
     * @throws IllegalArgumentException If the speed is not finite, or the torque negative or not finite.
     */
    public void setMotor(double speed, double maxTorque)
    {
        final double checkedSpeed = Checks.finite(speed, "Motor speed");
        this.maxTorque = Checks.notNegative(maxTorque, "Motor torque");
        motorSpeed = checkedSpeed;
        motor = true;
        changed();
    }

    /**
     * Removes the motor, from the next step, and wakes the bodies.
     */
    public void clearMotor()
    {
        motor = false;
        motorSpeed = 0.0;
        maxTorque = 0.0;
        motorImpulse = 0.0;
        changed();
    }

    @Override
    void prepare(Bodies bodies, double step)
    {
        this.step = step;
        placeArms(bodies);
        final double iA = bodies.invInertia[indexA];
        final double iB = bodies.invInertia[indexB];
        final double mass = inverseMass(bodies);
        k11 = mass + iA * armAY * armAY + iB * armBY * armBY;
        k12 = -iA * armAX * armAY - iB * armBX * armBY;
        k22 = mass + iA * armAX * armAX + iB * armBX * armBX;
        final double axial = iA + iB;
        axialMass = axial > 0.0 ? 1.0 / axial : 0.0;
        stepAngle = relativeAngle(bodies);
        if (!motor || axialMass <= 0.0)
        {
            motorImpulse = 0.0;
        }
        if (!limited || axialMass <= 0.0)
        {
            lowerImpulse = 0.0;
            upperImpulse = 0.0;
        }
        applyImpulse(bodies, impulseX, impulseY, motorImpulse + lowerImpulse - upperImpulse);
    }

    @Override
    void solveVelocity(Bodies bodies)
    {
        if (motor && axialMass > 0.0)
        {
            solveMotor(bodies);
        }
        if (limited && axialMass > 0.0)
        {
            solveLimits(bodies);
        }
        final double speedX = relativeSpeedX(bodies);
        final double speedY = relativeSpeedY(bodies);
        final double determinant = k11 * k22 - k12 * k12;
        if (determinant > 0.0)
        {
            final double lambdaX = (k12 * speedY - k22 * speedX) / determinant;
            final double lambdaY = (k12 * speedX - k11 * speedY) / determinant;
            impulseX += lambdaX;
            impulseY += lambdaY;
            applyImpulse(bodies, lambdaX, lambdaY, 0.0);
        }
    }

    @Override
    void solvePosition(Bodies bodies)
    {
        if (limited && inverseInertia(bodies) > 0.0)
        {
            final double current = relativeAngle(bodies);
            final double low = Radians.fromDegrees(lower);
            final double high = Radians.fromDegrees(upper);
            double error = 0.0;
            if (current < low)
            {
                error = current - low;
            }
            else if (current > high)
            {
                error = current - high;
            }
            final double turn = -error / inverseInertia(bodies);
            bodies.angle[indexA] -= bodies.invInertia[indexA] * turn;
            bodies.angle[indexB] += bodies.invInertia[indexB] * turn;
        }
        placeArms(bodies);
        final double gapX = gapX(bodies);
        final double gapY = gapY(bodies);
        final double iA = bodies.invInertia[indexA];
        final double iB = bodies.invInertia[indexB];
        final double mass = inverseMass(bodies);
        final double m11 = mass + iA * armAY * armAY + iB * armBY * armBY;
        final double m12 = -iA * armAX * armAY - iB * armBX * armBY;
        final double m22 = mass + iA * armAX * armAX + iB * armBX * armBX;
        final double determinant = m11 * m22 - m12 * m12;
        if (determinant > 0.0)
        {
            final double moveX = (m12 * gapY - m22 * gapX) / determinant;
            final double moveY = (m12 * gapX - m11 * gapY) / determinant;
            applyMove(bodies, moveX, moveY, 0.0);
        }
    }

    @Override
    void store(Bodies bodies)
    {
        angle = Radians.toDegrees(relativeAngle(bodies));
    }

    /**
     * Drives the relative speed toward the motor speed, the impulse clamped by the maximum torque over the step.
     *
     * @param bodies The bodies.
     */
    private void solveMotor(Bodies bodies)
    {
        final double speed = bodies.spin[indexB] - bodies.spin[indexA] - Radians.fromDegrees(motorSpeed);
        final double most = maxTorque * step;
        final double old = motorImpulse;
        motorImpulse = Math.clamp(old - axialMass * speed, -most, most);
        applyImpulse(bodies, 0.0, 0.0, motorImpulse - old);
    }

    /**
     * Keeps the angle within the limits: the lower one pushes {@code B} counter-clockwise, the upper one clockwise;
     * an angle not at its limit yet lets the bodies reach it in the step (speculative).
     *
     * @param bodies The bodies.
     */
    private void solveLimits(Bodies bodies)
    {
        final double relative = bodies.spin[indexB] - bodies.spin[indexA];
        final double toLower = Math.max(0.0, stepAngle - Radians.fromDegrees(lower)) / step;
        final double oldLower = lowerImpulse;
        lowerImpulse = Math.max(0.0, oldLower - axialMass * (relative + toLower));
        applyImpulse(bodies, 0.0, 0.0, lowerImpulse - oldLower);

        final double reversed = bodies.spin[indexA] - bodies.spin[indexB];
        final double toUpper = Math.max(0.0, Radians.fromDegrees(upper) - stepAngle) / step;
        final double oldUpper = upperImpulse;
        upperImpulse = Math.max(0.0, oldUpper - axialMass * (reversed + toUpper));
        applyImpulse(bodies, 0.0, 0.0, -(upperImpulse - oldUpper));
    }
}
