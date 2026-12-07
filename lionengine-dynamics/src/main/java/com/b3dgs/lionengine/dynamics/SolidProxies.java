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

import java.util.Arrays;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionRole;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The solid and platform objects of an attached collision system, seen by the dynamics as kinematic boxes
 * (REQ-DYN-005, ADR-0132, ADR-0256).
 *
 * <p>
 * At the start of each step, each object of the collision query whose {@link Collidable} is of role {@link
 * CollisionRole#SOLID} or {@link CollisionRole#PLATFORM}, not a trigger, of positive width and height, and that has no
 * {@link RigidBody} becomes, in ascending ID, a kinematic box of angle {@code 0} with the size of its collidable box
 * (the bounding box of a circle), its layer and mask, and the friction and restitution of the solid tiles of the
 * settings: it starts the step at the center of its box at the previous position (captured by {@link
 * com.b3dgs.lionengine.traits.TransformCaptureSystem}) and moves at the velocity that brings it to its current position
 * over the step, set by the movement before the dynamics. A platform object is one-way for the bodies (the rule of
 * {@link NarrowPhase}).
 * </p>
 *
 * <p>
 * The proxies are {@link RigidBody} instances of this class, never added to the world, kept from step to step by
 * rank: a proxy gets a new shape only when the size of the box of its rank changes, so a steady step allocates
 * nothing. The arrays double when a step has more objects, and never shrink.
 * </p>
 */
final class SolidProxies
{
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The objects of the collision system. */
    private final Query solids;
    /** The transformables. */
    private final TraitStorage<Transformable> transformables;
    /** The collidables. */
    private final TraitStorage<Collidable> collidables;
    /** The rigid bodies. */
    private final TraitStorage<RigidBody> bodies;
    /** The sorted IDs of the collision query. */
    private long[] sorted = new long[0];
    /** The IDs of the proxies, ascending. */
    private long[] ids = new long[0];
    /** The proxies. */
    private RigidBody[] proxies = new RigidBody[0];
    /** The half widths of the shapes of the proxies, in meters. */
    private double[] halfWidths = new double[0];
    /** The half heights of the shapes of the proxies, in meters. */
    private double[] halfHeights = new double[0];
    /** The horizontal centers at the start of the step, in meters. */
    private double[] startX = new double[0];
    /** The vertical centers at the start of the step, in meters. */
    private double[] startY = new double[0];
    /** The platform flags. */
    private boolean[] platforms = new boolean[0];
    /** The number of proxies of the step. */
    private int count;

    /**
     * Creates the proxies.
     *
     * @param solids The objects of the collision system: a {@link Transformable} and a {@link Collidable}.
     * @param transformables The transformables.
     * @param collidables The collidables.
     * @param bodies The rigid bodies.
     */
    SolidProxies(Query solids,
                 TraitStorage<Transformable> transformables,
                 TraitStorage<Collidable> collidables,
                 TraitStorage<RigidBody> bodies)
    {
        this.solids = solids;
        this.transformables = transformables;
        this.collidables = collidables;
        this.bodies = bodies;
    }

    /**
     * Collects the solid and platform objects of the step as kinematic boxes, in ascending ID.
     *
     * @param settings The settings.
     * @param step The step, in seconds, positive.
     */
    void collect(DynamicsSettings settings, double step)
    {
        final int total = solids.getCount();
        if (sorted.length < total)
        {
            sorted = new long[Math.max(total, sorted.length * 2)];
        }
        solids.copySortedIds(sorted);
        count = 0;
        for (int i = 0; i < total; i++)
        {
            final long id = sorted[i];
            final Collidable collidable = collidables.get(id);
            if (isSolid(collidable) && hasArea(collidable) && !bodies.has(id))
            {
                add(id, transformables.get(id), collidable, settings, step);
            }
        }
    }

    /**
     * Returns the number of proxies.
     *
     * @return The proxies of the last collect.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the object of a proxy.
     *
     * @param p The proxy index, in [0, {@link #getCount()}).
     * @return The object ID.
     */
    long getId(int p)
    {
        return ids[p];
    }

    /**
     * Returns a proxy.
     *
     * @param p The proxy index.
     * @return The kinematic body, its velocity set for the step.
     */
    RigidBody getProxy(int p)
    {
        return proxies[p];
    }

    /**
     * Returns the horizontal center of a proxy at the start of the step.
     *
     * @param p The proxy index.
     * @return The center, in meters.
     */
    double getStartX(int p)
    {
        return startX[p];
    }

    /**
     * Returns the vertical center of a proxy at the start of the step.
     *
     * @param p The proxy index.
     * @return The center, in meters.
     */
    double getStartY(int p)
    {
        return startY[p];
    }

    /**
     * Tells whether a proxy is a platform.
     *
     * @param p The proxy index.
     * @return {@code true} for an object of role {@link CollisionRole#PLATFORM}.
     */
    boolean isPlatform(int p)
    {
        return platforms[p];
    }

    /**
     * Tells whether a collidable is a solid or platform object.
     *
     * @param collidable The collidable.
     * @return {@code true} for a non-trigger of role {@link CollisionRole#SOLID} or {@link CollisionRole#PLATFORM}.
     */
    static boolean isSolid(Collidable collidable)
    {
        final CollisionRole role = collidable.getRole();
        return (role == CollisionRole.SOLID || role == CollisionRole.PLATFORM) && !collidable.isTrigger();
    }

    /**
     * Tells whether a collidable box has an area.
     *
     * @param collidable The collidable.
     * @return {@code true} if its width and height are positive.
     */
    private static boolean hasArea(Collidable collidable)
    {
        return collidable.getWidth() > 0.0 && collidable.getHeight() > 0.0;
    }

    /**
     * Adds a proxy, growing the arrays when they are full.
     *
     * @param id The object.
     * @param transformable Its position.
     * @param collidable Its box.
     * @param settings The settings.
     * @param step The step, in seconds.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private void add(long id,
                     Transformable transformable,
                     Collidable collidable,
                     DynamicsSettings settings,
                     double step)
    {
        if (count == ids.length)
        {
            grow(Math.max(1, count * 2));
        }
        final RigidBody proxy = proxies[count];
        final double halfWidth = collidable.getWidth() * HALF;
        final double halfHeight = collidable.getHeight() * HALF;
        if (Double.compare(halfWidth, halfWidths[count]) != 0 || Double.compare(halfHeight, halfHeights[count]) != 0)
        {
            proxy.setShape(new OrientedBox(0.0, 0.0, halfWidth, halfHeight, 0.0));
            halfWidths[count] = halfWidth;
            halfHeights[count] = halfHeight;
        }
        proxy.setLayer(collidable.getLayer());
        proxy.setMask(collidable.getMask());
        proxy.setFriction(settings.getTileFriction());
        proxy.setRestitution(settings.getTileRestitution());
        final double previousX = transformable.getPreviousX();
        final double previousY = transformable.getPreviousY();
        proxy.setVelocity((transformable.getX() - previousX) / step, (transformable.getY() - previousY) / step);
        ids[count] = id;
        startX[count] = previousX + collidable.getOffsetX();
        startY[count] = previousY + collidable.getOffsetY();
        platforms[count] = collidable.getRole() == CollisionRole.PLATFORM;
        count++;
    }

    /**
     * Grows the arrays, creating the new proxies.
     *
     * @param capacity The new capacity, greater than the current one.
     */
    private void grow(int capacity)
    {
        final int old = ids.length;
        ids = Arrays.copyOf(ids, capacity);
        proxies = Arrays.copyOf(proxies, capacity);
        halfWidths = Arrays.copyOf(halfWidths, capacity);
        halfHeights = Arrays.copyOf(halfHeights, capacity);
        startX = Arrays.copyOf(startX, capacity);
        startY = Arrays.copyOf(startY, capacity);
        platforms = Arrays.copyOf(platforms, capacity);
        for (int i = old; i < capacity; i++)
        {
            final RigidBody proxy = new RigidBody();
            proxy.setType(BodyType.KINEMATIC);
            proxies[i] = proxy;
        }
    }
}
