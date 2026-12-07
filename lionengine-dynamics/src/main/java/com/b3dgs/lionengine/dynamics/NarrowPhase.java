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

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BroadPhase;
import com.b3dgs.lionengine.physics.ContactManifold;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.physics.ShapeQuery;

/**
 * The broad and narrow phases of a step: finds the contacts of the bodies with each other and with the solid tiles, in
 * ascending contact key (REQ-DYN-002, REQ-DYN-003, ADR-0082, ADR-0224, ADR-0227, ADR-0233).
 *
 * <p>
 * Each body's bounding box, grown by the slop on each side so that touching bodies are candidates, goes to a {@link
 * BroadPhase}; its pairs are kept when a dynamic body is in them, the layers and masks accept each other and no joint
 * keeps them from colliding ({@link Joint#isCollideConnected()}, ADR-0239), then sorted by body index (the ID order). A
 * contact with the kinematic box of a platform object of a collision system is one-way (ADR-0132, ADR-0257): it begins
 * only for a body above it at the previous step, pushed up, and lasts while they touch. The solid tiles of a {@link
 * ShapeQuery} overlapping the grown box of a dynamic body are static boxes of angle {@code 0}, met whatever the layer
 * and mask of the body, sorted by their center. Each candidate gives a contact when its {@link ContactManifold} has a
 * point, marked as a sensor contact when one of its bodies is a sensor. Sleeping bodies take part as the others, so
 * that their contacts begin and end (ADR-0233). Every buffer is reused; the pair and tile buffers double when a step
 * needs more.
 * </p>
 */
final class NarrowPhase
{
    /** Shift of the first index in a packed pair. */
    private static final int SHIFT = 32;
    /** Mask of the second index in a packed pair. */
    private static final long LOW = 0xFFFF_FFFFL;

    /** The manifold of the pair being tested. */
    private final ContactManifold manifold = new ContactManifold();
    /** The tile being tested. */
    private final OrientedBox tile = new OrientedBox(0.0, 0.0, 1.0, 1.0, 0.0);
    /** The grown bounding box of a body. */
    private final Box bounds = new Box();
    /** The broad phase. */
    private final BroadPhase broadPhase;
    /** The kept pairs, packed first index then second, sorted. */
    private long[] pairs;
    /** The tiles found for a body. */
    private final TileBuffer tiles = new TileBuffer();
    /** The contacts of the previous step. */
    private ContactSet previous;
    /** The first contact of the previous step not yet passed by the keys of the step. */
    private int cursor;
    /** The normal of the contact of the previous step found last, horizontal component. */
    private double shiftX;
    /** The normal of the contact of the previous step found last, vertical component. */
    private double shiftY;

    /**
     * Creates the phases.
     *
     * @param cellSize The cell size of the broad phase, in meters, positive and finite.
     * @param capacity The initial capacity of bodies and pairs, positive.
     */
    NarrowPhase(double cellSize, int capacity)
    {
        super();
        broadPhase = new BroadPhase(cellSize, capacity);
        pairs = new long[capacity];
    }

    /**
     * Finds the contacts of a step, the shapes placed at the poses of the bodies.
     *
     * @param bodies The bodies, their shapes placed.
     * @param query The solid tiles, {@code null} for none.
     * @param settings The settings.
     * @param previous The contacts of the previous step, in ascending key.
     * @param joints The joints, bound to the bodies of the step: the pairs they keep from colliding are skipped.
     * @param out The contacts, cleared then filled.
     * @param step The step, in seconds.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    void find(Bodies bodies,
              ShapeQuery query,
              DynamicsSettings settings,
              ContactSet previous,
              Joints joints,
              ContactSet out,
              double step)
    {
        out.count = 0;
        this.previous = previous;
        cursor = 0;
        final double margin = settings.getSlop();
        broadPhase.clear();
        for (int i = 0; i < bodies.count; i++)
        {
            setBounds(bodies.traits[i], margin);
            broadPhase.add(bounds);
        }
        final int pairCount = collectPairs(bodies, joints);
        int p = 0;
        for (int i = 0; i < bodies.count; i++)
        {
            final RigidBody body = bodies.traits[i];
            if (query != null && body.getType() == BodyType.DYNAMIC)
            {
                findTiles(bodies, i, query, settings, out);
            }
            while (p < pairCount && (int) (pairs[p] >>> SHIFT) == i)
            {
                final int other = (int) (pairs[p] & LOW);
                final double shift = find(bodies.ids[i], bodies.ids[other], 0.0, 0.0, margin);
                final RigidBody target = bodies.traits[other];
                final double degrees = Math.toDegrees(bodies.angle[other]);
                target.geometry.place(bodies.x[other] - shiftX * shift, bodies.y[other] - shiftY * shift, degrees);
                final boolean meet = collide(body, target);
                target.geometry.place(bodies.x[other], bodies.y[other], degrees);
                if (meet && (shift > 0.0 || isKept(bodies, i, other, manifold.getNormalY(), margin, step)))
                {
                    final int c = out.add(bodies, i, other, 0.0, 0.0, manifold, shift);
                    combine(out, c, body, target);
                }
                p++;
            }
        }
    }

    /**
     * Finds the contact of a key at the previous step, the keys being asked in ascending order: when it exists, its
     * normal goes to {@link #shiftX} and {@link #shiftY}, and {@code B} is tested moved toward {@code A} by the margin
     * along it, so that the contact keeps its points while a gap under the margin opens (speculative contact).
     *
     * @param keyA The ID of {@code A}.
     * @param keyB The ID of {@code B}, {@code 0} for a tile.
     * @param centerX The tile center horizontal coordinate, {@code 0} for a body.
     * @param centerY The tile center vertical coordinate, {@code 0} for a body.
     * @param margin The margin, in meters.
     * @return The margin if the contact existed, {@code 0} otherwise.
     */
    private double find(long keyA, long keyB, double centerX, double centerY, double margin)
    {
        while (cursor < previous.count && previous.compare(cursor, keyA, keyB, centerX, centerY) < 0)
        {
            cursor++;
        }
        final boolean found = cursor < previous.count && previous.compare(cursor, keyA, keyB, centerX, centerY) == 0;
        shiftX = found ? previous.normalX[cursor] : 0.0;
        shiftY = found ? previous.normalY[cursor] : 0.0;
        return found ? margin : 0.0;
    }

    /**
     * Keeps the pairs of the broad phase that a dynamic body is in, whose layers and masks accept each other and that
     * no joint keeps from colliding, then sorts them.
     *
     * @param bodies The bodies.
     * @param joints The joints, bound to the bodies of the step.
     * @return The number of kept pairs.
     */
    private int collectPairs(Bodies bodies, Joints joints)
    {
        final int found = broadPhase.findPairs();
        if (pairs.length < found)
        {
            pairs = new long[Math.max(found, pairs.length * 2)];
        }
        int kept = 0;
        for (int i = 0; i < found; i++)
        {
            final int first = broadPhase.getFirst(i);
            final int second = broadPhase.getSecond(i);
            if (accepts(bodies.traits[first], bodies.traits[second]) && !joints.excludes(first, second))
            {
                pairs[kept] = (long) first << SHIFT | second;
                kept++;
            }
        }
        sort(pairs, kept);
        return kept;
    }

    /**
     * Finds the contacts of a dynamic body with the solid tiles, by tile center.
     *
     * @param bodies The bodies.
     * @param i The body index.
     * @param query The solid tiles.
     * @param settings The settings.
     * @param out The contacts.
     */
    private void findTiles(Bodies bodies, int i, ShapeQuery query, DynamicsSettings settings, ContactSet out)
    {
        final RigidBody body = bodies.traits[i];
        setBounds(body, settings.getSlop());
        final int count = tiles.query(query, bounds);
        for (int t = 0; t < count; t++)
        {
            final Box found = tiles.get(t);
            final double shift = find(bodies.ids[i], 0L, found.getX(), found.getY(), settings.getSlop());
            tile.set(found.getX() - shiftX * shift,
                     found.getY() - shiftY * shift,
                     found.getWidth() / 2.0,
                     found.getHeight() / 2.0,
                     0.0);
            final boolean meet = body.isCircle() ? manifold.collide(body.getCircle(), tile)
                                                 : manifold.collide(body.getConvexShape(), tile);
            if (meet)
            {
                final int c = out.add(bodies, i, ContactSet.TILE, found.getX(), found.getY(), manifold, shift);
                out.friction[c] = Math.sqrt(body.getFriction() * settings.getTileFriction());
                out.restitution[c] = Math.max(body.getRestitution(), settings.getTileRestitution());
                out.state[c] = body.isSensor() ? ContactSet.SENSOR : ContactSet.SOLVED;
            }
        }
    }

    /**
     * Tells whether a new contact is kept by the one-way rule of a platform object (ADR-0132, ADR-0257): a contact
     * with a platform begins only if its normal pushes the other body up and the other body was above the platform at
     * the previous step: its bottom, at the start of the step, at or above the top of the platform less twice the slop
     * and the distance it moves down toward the platform in a step at their relative speed; any other contact is kept,
     * and so is a contact of the previous step.
     *
     * @param bodies The bodies, their shapes placed at the start of the step.
     * @param a The index of {@code A}.
     * @param b The index of {@code B}.
     * @param normalY The vertical component of the normal from {@code A} toward {@code B}.
     * @param slop The slop, in meters.
     * @param step The step, in seconds.
     * @return {@code true} if the contact is kept.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private static boolean isKept(Bodies bodies, int a, int b, double normalY, double slop, double step)
    {
        if (!bodies.platform[a] && !bodies.platform[b])
        {
            return true;
        }
        final boolean below = bodies.platform[a];
        final int platform = below ? a : b;
        final int other = below ? b : a;
        final double up = below ? normalY : -normalY;
        final double falling = Math.max(0.0, bodies.velocityY[platform] - bodies.velocityY[other]) * step;
        final double top = bodies.traits[platform].getConvexShape().getMaxY();
        return up > 0.0 && bottom(bodies.traits[other]) >= top - 2.0 * slop - falling;
    }

    /**
     * Returns the bottom of a body, its shape placed.
     *
     * @param body The body.
     * @return The lowest vertical coordinate of its shape, in meters.
     */
    private static double bottom(RigidBody body)
    {
        final double bottom;
        if (body.isCircle())
        {
            bottom = body.getCircle().getY() - body.getCircle().getRadius();
        }
        else
        {
            bottom = body.getConvexShape().getMinY();
        }
        return bottom;
    }

    /**
     * Fills the manifold of two bodies.
     *
     * @param a The body {@code A}.
     * @param b The body {@code B}.
     * @return {@code true} if they meet.
     */
    private boolean collide(RigidBody a, RigidBody b)
    {
        final boolean meet;
        if (a.isCircle())
        {
            meet = b.isCircle() ? manifold.collide(a.getCircle(), b.getCircle())
                                : manifold.collide(a.getCircle(), b.getConvexShape());
        }
        else
        {
            meet = b.isCircle() ? manifold.collide(a.getConvexShape(), b.getCircle())
                                : manifold.collide(a.getConvexShape(), b.getConvexShape());
        }
        return meet;
    }

    /**
     * Writes the bounding box of a body, grown on each side.
     *
     * @param body The body, its shape placed.
     * @param margin The growth on each side, in meters.
     */
    private void setBounds(RigidBody body, double margin)
    {
        final double minX;
        final double minY;
        final double maxX;
        final double maxY;
        if (body.isCircle())
        {
            final double radius = body.getCircle().getRadius();
            minX = body.getCircle().getX() - radius;
            maxX = body.getCircle().getX() + radius;
            minY = body.getCircle().getY() - radius;
            maxY = body.getCircle().getY() + radius;
        }
        else
        {
            minX = body.getConvexShape().getMinX();
            maxX = body.getConvexShape().getMaxX();
            minY = body.getConvexShape().getMinY();
            maxY = body.getConvexShape().getMaxY();
        }
        bounds.set((minX + maxX) / 2.0, (minY + maxY) / 2.0, maxX - minX + margin * 2.0, maxY - minY + margin * 2.0);
    }

    /**
     * Writes the combined friction and restitution of a contact of two bodies, and whether a sensor is in it.
     *
     * @param out The contacts.
     * @param c The contact index.
     * @param a The body {@code A}.
     * @param b The body {@code B}.
     */
    private static void combine(ContactSet out, int c, RigidBody a, RigidBody b)
    {
        out.friction[c] = Math.sqrt(a.getFriction() * b.getFriction());
        out.restitution[c] = Math.max(a.getRestitution(), b.getRestitution());
        final boolean sensor = a.isSensor() || b.isSensor();
        out.state[c] = sensor ? ContactSet.SENSOR : ContactSet.SOLVED;
    }

    /**
     * Returns the broad phase, holding the grown bounding box of each body of the step at its index.
     *
     * @return The broad phase.
     */
    BroadPhase getBroadPhase()
    {
        return broadPhase;
    }

    /**
     * Tells whether two bodies may touch: one of them dynamic, and each mask including the other one's layer.
     *
     * @param a The first body.
     * @param b The second body.
     * @return {@code true} if the pair is kept.
     */
    static boolean accepts(RigidBody a, RigidBody b)
    {
        final boolean moving = a.getType() == BodyType.DYNAMIC || b.getType() == BodyType.DYNAMIC;
        final boolean seen = (a.getMask() & b.getLayer()) != 0;
        return moving && seen && (b.getMask() & a.getLayer()) != 0;
    }

    /**
     * Sorts the first values of an array in ascending order, in place (heapsort, no allocation).
     *
     * @param values The values.
     * @param count The number of values sorted.
     */
    static void sort(long[] values, int count)
    {
        for (int i = count / 2 - 1; i >= 0; i--)
        {
            sift(values, i, count);
        }
        for (int end = count - 1; end > 0; end--)
        {
            final long top = values[0];
            values[0] = values[end];
            values[end] = top;
            sift(values, 0, end);
        }
    }

    /**
     * Moves a value down a heap.
     *
     * @param values The heap.
     * @param start The index of the value.
     * @param end The end of the heap, exclusive.
     */
    private static void sift(long[] values, int start, int end)
    {
        int root = start;
        int child = root * 2 + 1;
        while (child < end)
        {
            if (child + 1 < end && values[child + 1] > values[child])
            {
                child++;
            }
            if (values[root] >= values[child])
            {
                child = end;
            }
            else
            {
                final long swap = values[root];
                values[root] = values[child];
                values[child] = swap;
                root = child;
                child = root * 2 + 1;
            }
        }
    }
}
