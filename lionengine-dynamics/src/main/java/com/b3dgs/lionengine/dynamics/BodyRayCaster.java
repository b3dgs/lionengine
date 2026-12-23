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

import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.ConvexShape;
import com.b3dgs.lionengine.physics.Ray;
import com.b3dgs.lionengine.physics.RayHit;

/**
 * The ray cast of the bodies of {@link DynamicsSystem}: the nearest body of the last step a ray meets (REQ-DYN-001,
 * ADR-0476).
 *
 * <p>
 * The first cast after a step reads the bounds of its bodies; each cast compares them all with the box around the ray,
 * then tests the ray against the shape of those that overlap it. One pass over the arrays costs about what the step of
 * one or two bodies costs, less than a grid of their boxes built at each step. A step without a cast pays nothing. The
 * arrays grow with the bodies, then a cast allocates nothing.
 * </p>
 */
final class BodyRayCaster
{
    /** Ulps of the coordinates of a ray its box is grown by, over the rounding of its end. */
    private static final double MARGIN_ULPS = 4.0;

    /** The bodies of the step. */
    private final Bodies bodies;
    /** The bodies a ray may meet, in ascending ID. */
    private RigidBody[] traits = new RigidBody[0];
    /** The IDs of the bodies. */
    private long[] ids = new long[0];
    /** The left bounds, in meters. */
    private double[] minX = new double[0];
    /** The right bounds, in meters. */
    private double[] maxX = new double[0];
    /** The bottom bounds, in meters. */
    private double[] minY = new double[0];
    /** The top bounds, in meters. */
    private double[] maxY = new double[0];
    /** The number of bodies. */
    private int count;
    /** Whether the bounds are those of the last step. */
    private boolean fresh;
    /** The left bound of the box around the ray, in meters. */
    private double left;
    /** The right bound of the box around the ray, in meters. */
    private double right;
    /** The bottom bound of the box around the ray, in meters. */
    private double bottom;
    /** The top bound of the box around the ray, in meters. */
    private double top;
    /** The hit of the shape tested. */
    private final RayHit probe = new RayHit();
    /** The nearest hit found. */
    private final RayHit nearest = new RayHit();

    /**
     * Creates a caster.
     *
     * @param bodies The bodies of the step.
     */
    private BodyRayCaster(Bodies bodies)
    {
        super();
        this.bodies = bodies;
    }

    /**
     * Creates the caster of the bodies of a system.
     *
     * @param bodies The bodies of the step, kept: read once a step wrote them back.
     * @return The caster.
     */
    static BodyRayCaster create(Bodies bodies)
    {
        return new BodyRayCaster(bodies);
    }

    /**
     * Forgets the bounds, once a step moved the bodies.
     */
    void invalidate()
    {
        fresh = false;
    }

    /**
     * Casts a ray against the bodies of the last step.
     *
     * @param x The origin horizontal coordinate, in meters, finite.
     * @param y The origin vertical coordinate, in meters, finite.
     * @param dx The displacement horizontal component, in meters, finite.
     * @param dy The displacement vertical component, in meters, finite.
     * @param mask The layers the ray meets.
     * @param hit The hit receiving the nearest contact, unchanged if none.
     * @return The ID of the nearest body met, {@link World#NO_OBJECT} if none.
     * @throws IllegalArgumentException If a value is not finite or the hit is {@code null}.
     */
    long cast(double x, double y, double dx, double dy, int mask, RayHit hit)
    {
        if (hit == null)
        {
            throw new IllegalArgumentException("Hit is null");
        }
        Checks.finite(x, "Ray X");
        Checks.finite(y, "Ray Y");
        Checks.finite(dx, "Ray displacement X");
        Checks.finite(dy, "Ray displacement Y");
        if (!fresh)
        {
            read();
        }
        final double margin = Math.ulp(Math.abs(x) + Math.abs(y) + Math.abs(dx) + Math.abs(dy)) * MARGIN_ULPS;
        left = Math.min(x, x + dx) - margin;
        right = Math.max(x, x + dx) + margin;
        bottom = Math.min(y, y + dy) - margin;
        top = Math.max(y, y + dy) + margin;
        double fraction = Double.POSITIVE_INFINITY;
        long id = World.NO_OBJECT;
        for (int i = 0; i < count; i++)
        {
            final boolean met = isNear(i) && isCastable(traits[i], mask) && meets(traits[i].geometry, x, y, dx, dy);
            if (met && probe.getFraction() < fraction)
            {
                fraction = probe.getFraction();
                id = ids[i];
                nearest.set(probe);
            }
        }
        if (id != World.NO_OBJECT)
        {
            hit.set(nearest);
        }
        return id;
    }

    /**
     * Tells whether the bounds of a body overlap the box around the ray.
     *
     * @param i The body.
     * @return {@code true} if they overlap or touch.
     */
    private boolean isNear(int i)
    {
        return minX[i] <= right && maxX[i] >= left && minY[i] <= top && maxY[i] >= bottom;
    }

    /**
     * Tells whether a ray may meet a body: placed by the last step, so neither removed nor given another shape since,
     * not a trigger, in a layer of the ray.
     *
     * @param body The body.
     * @param mask The layers the ray meets.
     * @return {@code true} if its shape is tested.
     */
    private static boolean isCastable(RigidBody body, int mask)
    {
        return body.geometry.isPlaced() && !body.isTrigger() && (body.getLayer() & mask) != 0;
    }

    /**
     * Tests the ray against a shape, the contact written in {@link #probe}.
     *
     * @param shape The shape, placed.
     * @param x The origin horizontal coordinate, in meters.
     * @param y The origin vertical coordinate, in meters.
     * @param dx The displacement horizontal component, in meters.
     * @param dy The displacement vertical component, in meters.
     * @return {@code true} if the ray meets it.
     */
    private boolean meets(BodyShape shape, double x, double y, double dx, double dy)
    {
        if (shape.isCircle())
        {
            return Ray.circle(x, y, dx, dy, shape.getCircle(), probe);
        }
        return Ray.shape(x, y, dx, dy, shape.getConvex(), probe);
    }

    /**
     * Reads the bounds of the bodies of the last step, without the objects of an attached collision system nor the
     * bodies whose shape changed or that were removed since.
     */
    private void read()
    {
        if (ids.length < bodies.count)
        {
            allocate(bodies.ids.length);
        }
        count = 0;
        for (int i = 0; i < bodies.count; i++)
        {
            final RigidBody body = bodies.traits[i];
            if (!bodies.proxy[i] && body.geometry.isPlaced())
            {
                ids[count] = bodies.ids[i];
                traits[count] = body;
                setBounds(body.geometry);
                count++;
            }
        }
        fresh = true;
    }

    /**
     * Writes the bounds of the last body.
     *
     * @param shape The shape of the body.
     */
    private void setBounds(BodyShape shape)
    {
        if (shape.isCircle())
        {
            final Circle circle = shape.getCircle();
            minX[count] = circle.getX() - circle.getRadius();
            maxX[count] = circle.getX() + circle.getRadius();
            minY[count] = circle.getY() - circle.getRadius();
            maxY[count] = circle.getY() + circle.getRadius();
        }
        else
        {
            final ConvexShape convex = shape.getConvex();
            minX[count] = convex.getMinX();
            maxX[count] = convex.getMaxX();
            minY[count] = convex.getMinY();
            maxY[count] = convex.getMaxY();
        }
    }

    /**
     * Allocates the arrays.
     *
     * @param capacity The number of bodies.
     */
    private void allocate(int capacity)
    {
        traits = new RigidBody[capacity];
        ids = new long[capacity];
        minX = new double[capacity];
        maxX = new double[capacity];
        minY = new double[capacity];
        maxY = new double[capacity];
    }
}
