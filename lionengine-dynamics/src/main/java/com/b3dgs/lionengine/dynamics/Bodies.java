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
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The bodies of one step in ascending ID, with their state in solver units: positions in meters, angles in radians,
 * velocities in meters and radians per second, inverse masses and inertias; whether each one is awake, its island and
 * the fraction of the step it moves (REQ-DYN-001, REQ-DYN-003, ADR-0227, ADR-0233).
 *
 * <p>
 * Gathered from the traits at the start of the step ({@link #gather(Query, TraitStorage, TraitStorage)}), integrated,
 * changed by the contacts, then written back ({@link #writeBack()}). Static bodies have no velocity, static and
 * kinematic bodies no inverse mass, and a body of fixed rotation no inverse inertia. A dynamic body is awake when it
 * does not sleep, a kinematic body when it moves, a static body never; a sleeping dynamic body is neither moved nor
 * written back. The arrays double when a step has more bodies, and never shrink, so a steady step allocates nothing.
 * </p>
 */
final class Bodies
{
    /** No excluded trait type. */
    static final TraitStorage<?>[] NO_EXCLUDED = new TraitStorage<?>[0];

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
    /** Awake bodies: a dynamic body not sleeping, a kinematic body moving. */
    boolean[] awake;
    /** Fraction of the step each body moves: {@code 1}, less for a bullet stopped by its time of impact. */
    double[] fraction;
    /** Parent of each body in the union of its island, the root naming the island. */
    int[] island;
    /** Least time spent still in each island, at its root, in seconds. */
    double[] islandTime;
    /** Whether each island, at its root, has an awake body. */
    boolean[] islandAwake;
    /** The kinematic boxes of the solid and platform objects of a collision system, never written back. */
    boolean[] proxy;
    /** The one-way platforms among the proxies. */
    boolean[] platform;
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
     * Creates the query of the bodies to gather.
     *
     * @param world The world.
     * @param transformables The transformables.
     * @param bodies The rigid bodies.
     * @param excluded The storages of the excluded trait types.
     * @return The query of the objects having both traits and none of the excluded ones.
     * @throws IllegalArgumentException If the excluded set is {@code null}, contains {@code null}, one of the two
     *             storages or a storage of another world.
     */
    static Query createQuery(World world,
                             TraitStorage<Transformable> transformables,
                             TraitStorage<RigidBody> bodies,
                             TraitStorage<?>[] excluded)
    {
        return world.createQuery(new TraitStorage<?>[]
        {
            transformables, bodies
        }, excluded);
    }

    /**
     * Gathers the bodies having a shape and the kinematic boxes of the solid and platform objects, in ascending ID;
     * clears the loads of the bodies without shape.
     *
     * @param query The query of the bodies.
     * @param transformables The transformables.
     * @param bodies The rigid bodies.
     * @param proxies The solid and platform objects of the step, {@code null} for none.
     */
    void gather(Query query,
                TraitStorage<Transformable> transformables,
                TraitStorage<RigidBody> bodies,
                SolidProxies proxies)
    {
        final int total = query.getCount();
        final int solids = proxies == null ? 0 : proxies.getCount();
        if (sorted.length < total)
        {
            sorted = new long[Math.max(total, sorted.length * 2)];
        }
        if (ids.length < total + solids)
        {
            allocate(Math.max(total + solids, ids.length * 2));
        }
        query.copySortedIds(sorted);
        count = 0;
        int p = 0;
        for (int i = 0; i < total; i++)
        {
            final long id = sorted[i];
            p = addProxies(proxies, p, solids, id);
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
        addProxies(proxies, p, solids, Long.MAX_VALUE);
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
            if (body.getType() == BodyType.DYNAMIC && awake[i])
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
     * Integrates the positions and angles of the moving bodies, each over its fraction of the step.
     *
     * @param step The step, in seconds.
     */
    void integratePositions(double step)
    {
        for (int i = 0; i < count; i++)
        {
            final double time = step * fraction[i];
            x[i] += velocityX[i] * time;
            y[i] += velocityY[i] * time;
            angle[i] += spin[i] * time;
        }
    }

    /**
     * Tells whether a body is dynamic.
     *
     * @param i The body index.
     * @return {@code true} for a dynamic body (a positive inverse mass).
     */
    boolean isDynamic(int i)
    {
        return invMass[i] > 0.0;
    }

    /**
     * Wakes a dynamic body for the step.
     *
     * @param i The body index.
     */
    void wake(int i)
    {
        if (!awake[i] && isDynamic(i))
        {
            awake[i] = true;
            traits[i].setSleeping(false);
        }
    }

    /**
     * Returns the index of a body by ID.
     *
     * @param id The ID.
     * @return The index, negative if the body is not in the step.
     */
    int indexOf(long id)
    {
        int low = 0;
        int high = count - 1;
        int found = -1;
        while (found < 0 && low <= high)
        {
            final int middle = (low + high) >>> 1;
            final long value = ids[middle];
            if (value < id)
            {
                low = middle + 1;
            }
            else if (value > id)
            {
                high = middle - 1;
            }
            else
            {
                found = middle;
            }
        }
        return found;
    }

    /**
     * Places the shape of each body at its pose.
     */
    void place()
    {
        for (int i = 0; i < count; i++)
        {
            traits[i].geometry.place(x[i], y[i], Math.toDegrees(angle[i]));
        }
    }

    /**
     * Writes the positions, normalized angles and velocities back to the traits, and places their shapes; the proxies
     * are left as they are.
     */
    void writeBack()
    {
        for (int i = 0; i < count; i++)
        {
            if (!proxy[i] && (awake[i] || !isDynamic(i)))
            {
                write(i);
            }
        }
    }

    /**
     * Writes a body back to its traits and places its shape.
     *
     * @param i The body index.
     */
    private void write(int i)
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
        body.geometry.place(x[i], y[i], degrees);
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
        final boolean moving = Math.abs(velocityX[i]) + Math.abs(velocityY[i]) + Math.abs(spin[i]) > 0.0;
        awake[i] = dynamic ? !body.isSleeping() : moving;
        fraction[i] = 1.0;
        proxy[i] = false;
        platform[i] = false;
        count++;
    }

    /**
     * Adds the proxies of IDs lower than a bound.
     *
     * @param proxies The proxies, {@code null} for none.
     * @param from The first proxy not added.
     * @param solids The number of proxies.
     * @param bound The bound, exclusive.
     * @return The first proxy not added.
     */
    private int addProxies(SolidProxies proxies, int from, int solids, long bound)
    {
        int p = from;
        while (p < solids && proxies.getId(p) < bound)
        {
            addProxy(proxies, p);
            p++;
        }
        return p;
    }

    /**
     * Adds a proxy: a kinematic box of angle {@code 0} at its start position, moving by its velocity.
     *
     * @param proxies The proxies.
     * @param p The proxy index.
     */
    private void addProxy(SolidProxies proxies, int p)
    {
        final int i = count;
        final RigidBody body = proxies.getProxy(p);
        ids[i] = proxies.getId(p);
        traits[i] = body;
        transforms[i] = null;
        x[i] = proxies.getStartX(p);
        y[i] = proxies.getStartY(p);
        angle[i] = 0.0;
        velocityX[i] = body.getVelocityX();
        velocityY[i] = body.getVelocityY();
        spin[i] = 0.0;
        invMass[i] = 0.0;
        invInertia[i] = 0.0;
        awake[i] = Math.abs(velocityX[i]) + Math.abs(velocityY[i]) > 0.0;
        fraction[i] = 1.0;
        proxy[i] = true;
        platform[i] = proxies.isPlatform(p);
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
        awake = new boolean[capacity];
        fraction = new double[capacity];
        island = new int[capacity];
        islandTime = new double[capacity];
        islandAwake = new boolean[capacity];
        proxy = new boolean[capacity];
        platform = new boolean[capacity];
    }
}
