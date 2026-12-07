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

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The bodies of one step in ascending ID, with their state in solver units: positions in meters, angles in radians,
 * velocities in meters and radians per second, inverse masses and inertias (REQ-DYN-001, ADR-0227).
 *
 * <p>
 * Gathered from the traits at the start of the step ({@link #gather(Query, TraitStorage, TraitStorage)}), integrated,
 * changed by the contacts, then written back ({@link #writeBack()}). Static bodies have no velocity, static and
 * kinematic bodies no inverse mass, and a body of fixed rotation no inverse inertia. The arrays double when a step has
 * more bodies, and never shrink, so a steady step allocates nothing.
 * </p>
 */
final class Bodies
{
    /** Degrees of a full turn. */
    private static final double FULL_TURN = 360.0;

    /** Body IDs, ascending. */
    long[] ids;
    /** Traits. */
    RigidBody[] traits;
    /** Transformables. */
    Transformable[] transforms;
    /** Center of mass horizontal coordinates, in meters. */
    double[] x;
    /** Center of mass vertical coordinates, in meters. */
    double[] y;
    /** Angles, in radians. */
    double[] angle;
    /** Horizontal velocities, in meters per second. */
    double[] velocityX;
    /** Vertical velocities, in meters per second. */
    double[] velocityY;
    /** Angular velocities, in radians per second. */
    double[] spin;
    /** Inverse masses, per kilogram. */
    double[] invMass;
    /** Inverse inertias, per kilogram square meter. */
    double[] invInertia;
    /** Number of bodies of the step. */
    int count;
    /** Sorted IDs of the query. */
    private long[] sorted;

    /**
     * Creates the arrays.
     *
     * @param capacity The initial capacity, positive.
     */
    Bodies(int capacity)
    {
        super();
        allocate(capacity);
        sorted = new long[capacity];
    }

    /**
     * Gathers the bodies having a shape, in ascending ID; clears the loads of the others.
     *
     * @param query The query of the bodies.
     * @param transformables The transformables.
     * @param bodies The rigid bodies.
     */
    void gather(Query query, TraitStorage<Transformable> transformables, TraitStorage<RigidBody> bodies)
    {
        final int total = query.getCount();
        if (sorted.length < total)
        {
            sorted = new long[Math.max(total, sorted.length * 2)];
            allocate(sorted.length);
        }
        query.copySortedIds(sorted);
        count = 0;
        for (int i = 0; i < total; i++)
        {
            final long id = sorted[i];
            final RigidBody body = bodies.get(id);
            if (body.hasShape())
            {
                add(id, body, transformables.get(id));
            }
            else
            {
                body.getLoads().clear();
            }
        }
    }

    /**
     * Integrates the velocities of the dynamic bodies: gravity, forces, impulses and damping; clears the loads.
     *
     * @param settings The settings.
     * @param step The step, in seconds.
     */
    void integrateVelocities(DynamicsSettings settings, double step)
    {
        for (int i = 0; i < count; i++)
        {
            final RigidBody body = traits[i];
            final Loads loads = body.getLoads();
            if (body.getType() == BodyType.DYNAMIC)
            {
                final double scale = body.getGravityScale();
                final double m = invMass[i];
                final double torque = loads.getTorque(x[i], y[i]);
                final double vx = velocityX[i]
                                  + loads.getImpulseX() * m
                                  + step * (settings.getGravityX() * scale + loads.getForceX() * m);
                final double vy = velocityY[i]
                                  + loads.getImpulseY() * m
                                  + step * (settings.getGravityY() * scale + loads.getForceY() * m);
                final double w = spin[i] + (loads.getAngularImpulse(x[i], y[i]) + step * torque) * invInertia[i];
                final double linear = 1.0 / (1.0 + step * body.getLinearDamping());
                velocityX[i] = vx * linear;
                velocityY[i] = vy * linear;
                spin[i] = w / (1.0 + step * body.getAngularDamping());
            }
            loads.clear();
        }
    }

    /**
     * Integrates the positions and angles of the moving bodies.
     *
     * @param step The step, in seconds.
     */
    void integratePositions(double step)
    {
        for (int i = 0; i < count; i++)
        {
            x[i] += velocityX[i] * step;
            y[i] += velocityY[i] * step;
            angle[i] += spin[i] * step;
        }
    }

    /**
     * Places the shape of each body at its pose.
     */
    void place()
    {
        for (int i = 0; i < count; i++)
        {
            traits[i].place(x[i], y[i], Math.toDegrees(angle[i]));
        }
    }

    /**
     * Writes the positions, normalized angles and velocities back to the traits, and places their shapes.
     */
    void writeBack()
    {
        for (int i = 0; i < count; i++)
        {
            final RigidBody body = traits[i];
            final double degrees = normalize(Math.toDegrees(angle[i]));
            transforms[i].setPosition(x[i], y[i]);
            if (body.getType() == BodyType.STATIC)
            {
                body.setState(degrees, body.getVelocityX(), body.getVelocityY(), body.getAngularVelocity());
            }
            else
            {
                body.setState(degrees, velocityX[i], velocityY[i], Math.toDegrees(spin[i]));
            }
            body.place(x[i], y[i], degrees);
        }
    }

    /**
     * Normalizes an angle to {@code [0, 360)} (ADR-0016).
     *
     * @param degrees The angle, in degrees, finite.
     * @return The same direction in {@code [0, 360)}.
     */
    static double normalize(double degrees)
    {
        double normalized = degrees % FULL_TURN;
        if (normalized < 0.0)
        {
            normalized += FULL_TURN;
        }
        if (normalized >= FULL_TURN)
        {
            normalized = 0.0;
        }
        return normalized;
    }

    /**
     * Adds a body.
     *
     * @param id The ID.
     * @param body The rigid body.
     * @param transform The transformable.
     */
    private void add(long id, RigidBody body, Transformable transform)
    {
        final int i = count;
        final BodyType type = body.getType();
        final boolean dynamic = type == BodyType.DYNAMIC;
        final boolean turns = dynamic && !body.isFixedRotation();
        ids[i] = id;
        traits[i] = body;
        transforms[i] = transform;
        x[i] = transform.getX();
        y[i] = transform.getY();
        angle[i] = Math.toRadians(body.getAngle());
        final boolean moves = type != BodyType.STATIC;
        velocityX[i] = moves ? body.getVelocityX() : 0.0;
        velocityY[i] = moves ? body.getVelocityY() : 0.0;
        spin[i] = moves && !body.isFixedRotation() ? Math.toRadians(body.getAngularVelocity()) : 0.0;
        invMass[i] = dynamic ? 1.0 / body.getMass() : 0.0;
        invInertia[i] = turns ? 1.0 / body.getInertia() : 0.0;
        count++;
    }

    /**
     * Allocates the arrays.
     *
     * @param capacity The capacity.
     */
    private void allocate(int capacity)
    {
        ids = new long[capacity];
        traits = new RigidBody[capacity];
        transforms = new Transformable[capacity];
        x = new double[capacity];
        y = new double[capacity];
        angle = new double[capacity];
        velocityX = new double[capacity];
        velocityY = new double[capacity];
        spin = new double[capacity];
        invMass = new double[capacity];
        invInertia = new double[capacity];
    }
}
