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
 * A joint between two rigid bodies of a {@link DynamicsSystem}: a {@link DistanceJoint}, a {@link RevoluteJoint} or a
 * {@link WeldJoint} (REQ-DYN-004, ADR-0013, ADR-0016, ADR-0221, ADR-0239).
 *
 * <p>
 * Created by the system ({@link DynamicsSystem#createDistanceJoint(long, long, double, double, double, double)},
 * {@link DynamicsSystem#createRevoluteJoint(long, long, double, double)},
 * {@link DynamicsSystem#createWeldJoint(long, long, double, double)}) between two distinct objects having a
 * {@link com.b3dgs.lionengine.traits.Transformable} and a {@link RigidBody}: the anchors, given as world points, are
 * converted at creation to the frame of each body, around its center of mass at its angle then
 * ({@link #getLocalAnchorAX()}), so that each anchor moves and turns with its body. The joint acts from the next step.
 * </p>
 *
 * <p>
 * Each step solves the joint in its velocity iterations, before the contacts, in the order the joints were created,
 * warm started from its impulses of the previous step, then corrects its error whole in each position iteration, after
 * the contacts. It is solved when both bodies are stepped (each has a shape and a
 * {@link com.b3dgs.lionengine.traits.Transformable}) and one of them is an awake dynamic body; otherwise it is skipped
 * for the step and keeps its impulses. A joint between two dynamic bodies links their islands: they sleep and wake
 * together; a joint with a moving kinematic body keeps the dynamic one awake. Creating, removing or changing a joint
 * wakes its bodies. The two bodies of a joint do not collide with each other unless
 * {@link #setCollideConnected(boolean)} allows it.
 * </p>
 *
 * <p>
 * A joint ends when the game removes it ({@link DynamicsSystem#removeJoint(Joint)}), or when one of its bodies loses
 * its {@link RigidBody} or is removed: at the flush that applies the change, reported to the {@link JointListener}s.
 * A removed joint is never reused: it keeps its values, and changing them has no effect. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class Joint
{
    /** Values of a frame: the anchors of the two bodies and the reference angle. */
    static final int FRAME = 5;
    /** Index of the anchor of {@code A}, horizontal, in a frame. */
    static final int ANCHOR_AX = 0;
    /** Index of the anchor of {@code A}, vertical, in a frame. */
    static final int ANCHOR_AY = 1;
    /** Index of the anchor of {@code B}, horizontal, in a frame. */
    static final int ANCHOR_BX = 2;
    /** Index of the anchor of {@code B}, vertical, in a frame. */
    static final int ANCHOR_BY = 3;
    /** Index of the reference angle, in a frame. */
    static final int REFERENCE_ANGLE = 4;
    /** A full turn, in radians. */
    private static final double TURN = 2.0 * Math.PI;

    /** Anchor of {@code A} in its frame, horizontal, in meters. */
    final double localAX;
    /** Anchor of {@code A} in its frame, vertical, in meters. */
    final double localAY;
    /** Anchor of {@code B} in its frame, horizontal, in meters. */
    final double localBX;
    /** Anchor of {@code B} in its frame, vertical, in meters. */
    final double localBY;
    /** Angle of {@code B} minus angle of {@code A} at creation, in radians. */
    final double reference;
    /** Index of {@code A} in the step, negative when not stepped. */
    int indexA = -1;
    /** Index of {@code B} in the step, negative when not stepped. */
    int indexB = -1;
    /** Whether the step solves the joint. */
    boolean solved;
    /** Arm of {@code A} at its angle, horizontal, in meters. */
    double armAX;
    /** Arm of {@code A} at its angle, vertical, in meters. */
    double armAY;
    /** Arm of {@code B} at its angle, horizontal, in meters. */
    double armBX;
    /** Arm of {@code B} at its angle, vertical, in meters. */
    double armBY;
    /** The joints owning this one. */
    private final Joints owner;
    /** Object {@code A}. */
    private final long objectA;
    /** Object {@code B}. */
    private final long objectB;
    /** Whether the two bodies collide with each other. */
    private boolean collideConnected;
    /** Whether the joint was removed. */
    private boolean removed;

    /**
     * Creates a joint.
     *
     * @param owner The joints owning it.
     * @param objectA The first object.
     * @param objectB The second object.
     * @param frame The anchors in the frame of each body, in meters, and the reference angle, in radians.
     */
    Joint(Joints owner, long objectA, long objectB, double[] frame)
    {
        super();
        this.owner = owner;
        this.objectA = objectA;
        this.objectB = objectB;
        localAX = frame[ANCHOR_AX];
        localAY = frame[ANCHOR_AY];
        localBX = frame[ANCHOR_BX];
        localBY = frame[ANCHOR_BY];
        reference = frame[REFERENCE_ANGLE];
    }

    /**
     * Returns the first object.
     *
     * @return The ID of object {@code A}, as given at creation.
     */
    public final long getObjectA()
    {
        return objectA;
    }

    /**
     * Returns the second object.
     *
     * @return The ID of object {@code B}, as given at creation.
     */
    public final long getObjectB()
    {
        return objectB;
    }

    /**
     * Returns the horizontal coordinate of the anchor of {@code A} in its frame.
     *
     * @return The coordinate, in meters, from the center of mass of {@code A}, along its axis turned by its angle.
     */
    public final double getLocalAnchorAX()
    {
        return localAX;
    }

    /**
     * Returns the vertical coordinate of the anchor of {@code A} in its frame.
     *
     * @return The coordinate, in meters, from the center of mass of {@code A}.
     */
    public final double getLocalAnchorAY()
    {
        return localAY;
    }

    /**
     * Returns the horizontal coordinate of the anchor of {@code B} in its frame.
     *
     * @return The coordinate, in meters, from the center of mass of {@code B}, along its axis turned by its angle.
     */
    public final double getLocalAnchorBX()
    {
        return localBX;
    }

    /**
     * Returns the vertical coordinate of the anchor of {@code B} in its frame.
     *
     * @return The coordinate, in meters, from the center of mass of {@code B}.
     */
    public final double getLocalAnchorBY()
    {
        return localBY;
    }

    /**
     * Tells whether the two bodies collide with each other.
     *
     * @return {@code true} if their contacts are found and solved; {@code false} by default.
     */
    public final boolean isCollideConnected()
    {
        return collideConnected;
    }

    /**
     * Sets whether the two bodies collide with each other, from the next step, and wakes them.
     *
     * @param collide {@code true} to find and solve their contacts, {@code false} to ignore them.
     */
    public final void setCollideConnected(boolean collide)
    {
        collideConnected = collide;
        changed();
    }

    /**
     * Tells whether the joint was removed.
     *
     * @return {@code true} once removed by the game or with one of its bodies: it no longer acts.
     */
    public final boolean isRemoved()
    {
        return removed;
    }

    /**
     * Wakes the bodies of a joint changed by the game.
     */
    final void changed()
    {
        if (!removed)
        {
            owner.wake(this);
        }
    }

    /**
     * Marks the joint removed.
     */
    final void markRemoved()
    {
        removed = true;
        solved = false;
    }

    /**
     * Returns the joints owning this one.
     *
     * @return The owner.
     */
    final Joints getOwner()
    {
        return owner;
    }

    /**
     * Tells whether both bodies are stepped.
     *
     * @return {@code true} if both bodies are in the step.
     */
    final boolean isBound()
    {
        return indexA >= 0 && indexB >= 0;
    }

    /**
     * Computes the effective masses of the step and applies the impulses kept from the previous step.
     *
     * @param bodies The bodies, their velocities integrated.
     * @param step The step, in seconds.
     */
    abstract void prepare(Bodies bodies, double step);

    /**
     * Runs one velocity iteration.
     *
     * @param bodies The bodies.
     */
    abstract void solveVelocity(Bodies bodies);

    /**
     * Runs one position iteration, never changing the velocities.
     *
     * @param bodies The bodies, their positions integrated.
     */
    abstract void solvePosition(Bodies bodies);

    /**
     * Keeps the values a game reads after the step, the bodies written back.
     *
     * @param bodies The bodies of the step.
     */
    void store(Bodies bodies)
    {
        // Nothing by default: only a revolute joint keeps its angle.
    }

    /**
     * Places the arms of the anchors at the current angles of the bodies.
     *
     * @param bodies The bodies.
     */
    final void placeArms(Bodies bodies)
    {
        final Rotations rotations = bodies.rotations;
        rotations.turn(indexA, bodies.angle[indexA]);
        final double cosA = rotations.cos[indexA];
        final double sinA = rotations.sin[indexA];
        armAX = cosA * localAX - sinA * localAY;
        armAY = sinA * localAX + cosA * localAY;
        rotations.turn(indexB, bodies.angle[indexB]);
        final double cosB = rotations.cos[indexB];
        final double sinB = rotations.sin[indexB];
        armBX = cosB * localBX - sinB * localBY;
        armBY = sinB * localBX + cosB * localBY;
    }

    /**
     * Returns the horizontal speed of the anchor of {@code B} relative to the anchor of {@code A}.
     *
     * @param bodies The bodies.
     * @return The relative speed, in meters per second.
     */
    final double relativeSpeedX(Bodies bodies)
    {
        final int a = indexA;
        final int b = indexB;
        return bodies.velocityX[b] - bodies.spin[b] * armBY - bodies.velocityX[a] + bodies.spin[a] * armAY;
    }

    /**
     * Returns the vertical speed of the anchor of {@code B} relative to the anchor of {@code A}.
     *
     * @param bodies The bodies.
     * @return The relative speed, in meters per second.
     */
    final double relativeSpeedY(Bodies bodies)
    {
        final int a = indexA;
        final int b = indexB;
        return bodies.velocityY[b] + bodies.spin[b] * armBX - bodies.velocityY[a] - bodies.spin[a] * armAX;
    }

    /**
     * Returns the horizontal gap from the anchor of {@code A} to the anchor of {@code B}, at the current poses and
     * arms.
     *
     * @param bodies The bodies.
     * @return The gap, in meters.
     */
    final double gapX(Bodies bodies)
    {
        return bodies.x[indexB] + armBX - bodies.x[indexA] - armAX;
    }

    /**
     * Returns the vertical gap from the anchor of {@code A} to the anchor of {@code B}, at the current poses and arms.
     *
     * @param bodies The bodies.
     * @return The gap, in meters.
     */
    final double gapY(Bodies bodies)
    {
        return bodies.y[indexB] + armBY - bodies.y[indexA] - armAY;
    }

    /**
     * Returns the angle of {@code B} relative to {@code A}, from the reference angle.
     *
     * @param bodies The bodies.
     * @return The relative angle, in radians, in {@code (-pi, pi]}.
     */
    final double relativeAngle(Bodies bodies)
    {
        return signed(bodies.angle[indexB] - bodies.angle[indexA] - reference);
    }

    /**
     * Returns the inverse inertia of both bodies.
     *
     * @param bodies The bodies.
     * @return The sum of the inverse inertias, per kilogram square meter.
     */
    final double inverseInertia(Bodies bodies)
    {
        return bodies.invInertia[indexA] + bodies.invInertia[indexB];
    }

    /**
     * Returns the inverse mass of both bodies.
     *
     * @param bodies The bodies.
     * @return The sum of the inverse masses, per kilogram.
     */
    final double inverseMass(Bodies bodies)
    {
        return bodies.invMass[indexA] + bodies.invMass[indexB];
    }

    /**
     * Applies an impulse at the anchors and an angular impulse: minus to {@code A}, plus to {@code B}.
     *
     * @param bodies The bodies.
     * @param impulseX The impulse horizontal component, in newton seconds.
     * @param impulseY The impulse vertical component, in newton seconds.
     * @param angular The angular impulse, in newton meter seconds.
     */
    final void applyImpulse(Bodies bodies, double impulseX, double impulseY, double angular)
    {
        final int a = indexA;
        final int b = indexB;
        bodies.velocityX[a] -= bodies.invMass[a] * impulseX;
        bodies.velocityY[a] -= bodies.invMass[a] * impulseY;
        bodies.spin[a] -= bodies.invInertia[a] * (armAX * impulseY - armAY * impulseX + angular);
        bodies.velocityX[b] += bodies.invMass[b] * impulseX;
        bodies.velocityY[b] += bodies.invMass[b] * impulseY;
        bodies.spin[b] += bodies.invInertia[b] * (armBX * impulseY - armBY * impulseX + angular);
    }

    /**
     * Moves the bodies by a position impulse at the anchors and an angular one: minus to {@code A}, plus to {@code B},
     * the velocities unchanged.
     *
     * @param bodies The bodies.
     * @param impulseX The impulse horizontal component, in kilogram meters.
     * @param impulseY The impulse vertical component, in kilogram meters.
     * @param angular The angular impulse, in kilogram square meters.
     */
    final void applyMove(Bodies bodies, double impulseX, double impulseY, double angular)
    {
        final int a = indexA;
        final int b = indexB;
        bodies.x[a] -= bodies.invMass[a] * impulseX;
        bodies.y[a] -= bodies.invMass[a] * impulseY;
        bodies.angle[a] -= bodies.invInertia[a] * (armAX * impulseY - armAY * impulseX + angular);
        bodies.x[b] += bodies.invMass[b] * impulseX;
        bodies.y[b] += bodies.invMass[b] * impulseY;
        bodies.angle[b] += bodies.invInertia[b] * (armBX * impulseY - armBY * impulseX + angular);
    }

    /**
     * Normalizes an angle difference to {@code (-pi, pi]} (ADR-0016).
     *
     * @param radians The difference, in radians, finite.
     * @return The same difference in {@code (-pi, pi]}.
     */
    static double signed(double radians)
    {
        double normalized = radians % TURN;
        if (normalized <= -Math.PI)
        {
            normalized += TURN;
        }
        else if (normalized > Math.PI)
        {
            normalized -= TURN;
        }
        return normalized;
    }
}
