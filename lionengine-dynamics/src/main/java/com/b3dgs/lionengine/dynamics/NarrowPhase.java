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

import com.b3dgs.lionengine.Sorts;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BroadPhase;
import com.b3dgs.lionengine.physics.ShapeQuery;

/**
 * The broad and narrow phases of a step: finds the contacts of the bodies with each other and with the solid tiles, in
 * ascending contact key (REQ-DYN-002, REQ-DYN-003, REQ-DYN-006, ADR-0082, ADR-0224, ADR-0227, ADR-0233,
 * ADR-0590).
 *
 * <p>
 * Each body's bounding box, grown by the slop on each side so that touching bodies are candidates, goes to a {@link
 * BroadPhase}; its pairs are kept when a dynamic body is in them, the layers and masks accept each other and no joint
 * keeps them from colliding ({@link Joint#isCollideConnected()}, ADR-0239), then sorted by body index (the ID order). A
 * contact with the kinematic box of a platform object of a collision system is one-way (ADR-0132, ADR-0257): it begins
 * only for a body above it at the previous step, pushed up, and lasts while they touch. The tiles of a {@link
 * ShapeQuery} are met by a {@link TilePhase}. Each part of a body is tested with each part of the other one, and each
 * two parts give a contact when their manifold has a point, marked as a trigger contact when one of its bodies is a
 * trigger. Sleeping bodies take part as the others, so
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

    /** The collider of the parts. */
    private final PartCollider collider = new PartCollider();
    /** The grown bounding box of a body. */
    private final Box bounds = new Box();
    /** The broad phase. */
    private final BroadPhase broadPhase;
    /** The kept pairs, packed first index then second, sorted. */
    private long[] pairs;
    /** The phase of the tiles. */
    private final TilePhase tiles = new TilePhase();
    /** The contacts of the previous step. */
    private final PreviousContacts before = new PreviousContacts();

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
        before.begin(previous);
        final double margin = settings.getSlop();
        broadPhase.clear();
        for (int i = 0; i < bodies.count; i++)
        {
            PartCollider.toBounds(bodies.traits[i].geometry, margin, bounds);
            broadPhase.add(bounds);
        }
        final int pairCount = collectPairs(bodies, joints);
        int p = 0;
        for (int i = 0; i < bodies.count; i++)
        {
            final RigidBody body = bodies.traits[i];
            if (query != null && body.getType() == BodyType.DYNAMIC)
            {
                tiles.find(bodies, i, query, settings, before, out, step);
            }
            while (p < pairCount && (int) (pairs[p] >>> SHIFT) == i)
            {
                findParts(bodies, i, (int) (pairs[p] & LOW), out, margin, step);
                p++;
            }
        }
    }

    /**
     * Finds the contacts of the parts of two bodies, the parts of {@code B} first.
     *
     * @param bodies The bodies.
     * @param a The index of {@code A}.
     * @param b The index of {@code B}.
     * @param out The contacts.
     * @param margin The slop, in meters.
     * @param step The step, in seconds.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private void findParts(Bodies bodies, int a, int b, ContactSet out, double margin, double step)
    {
        final BodyShape shape = bodies.traits[a].geometry;
        final BodyShape target = bodies.traits[b].geometry;
        for (int partB = 0; partB < target.getPartCount(); partB++)
        {
            final double minX = target.getMinX(partB) - 2.0 * margin;
            final double minY = target.getMinY(partB) - 2.0 * margin;
            final double maxX = target.getMaxX(partB) + 2.0 * margin;
            final double maxY = target.getMaxY(partB) + 2.0 * margin;
            for (int partA = 0; partA < shape.getPartCount(); partA++)
            {
                if (PartCollider.isNear(shape, partA, minX, minY, maxX, maxY))
                {
                    findPart(bodies, a, partA, b, partB, out, margin, step);
                }
            }
        }
    }

    /**
     * Finds the contact of two parts.
     *
     * @param bodies The bodies.
     * @param a The index of {@code A}.
     * @param partA The part of {@code A}.
     * @param b The index of {@code B}.
     * @param partB The part of {@code B}.
     * @param out The contacts.
     * @param margin The slop, in meters.
     * @param step The step, in seconds.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private void findPart(Bodies bodies,
                          int a,
                          int partA,
                          int b,
                          int partB,
                          ContactSet out,
                          double margin,
                          double step)
    {
        final RigidBody body = bodies.traits[a];
        final RigidBody target = bodies.traits[b];
        final double shift = before.find(bodies.ids[a], bodies.ids[b], 0.0, 0.0, partA, partB, margin);
        final boolean moved = shift > 0.0;
        final double degrees = Radians.toDegrees(bodies.angle[b]);
        if (moved)
        {
            target.geometry.place(bodies.x[b] - before.getShiftX(), bodies.y[b] - before.getShiftY(), degrees);
        }
        final boolean meet = collider.collide(body.geometry, partA, target.geometry, partB);
        if (moved)
        {
            target.geometry.place(bodies.x[b], bodies.y[b], degrees);
        }
        if (meet && (moved || isKept(bodies, a, b, collider.getManifold().getNormalY(), margin, step)))
        {
            final int c = out.add(bodies, a, b, 0.0, 0.0, collider.getManifold(), shift);
            out.parts[2 * c] = partA;
            out.parts[2 * c + 1] = partB;
            combine(out, c, body, target);
        }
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
        Sorts.sort(pairs, kept);
        return kept;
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
        final double top = bodies.traits[platform].geometry.getMaxY();
        return up > 0.0 && bodies.traits[other].geometry.getMinY() >= top - 2.0 * slop - falling;
    }

    /**
     * Writes the combined friction and restitution of a contact of two bodies, and whether a trigger is in it.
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
        final boolean trigger = a.isTrigger() || b.isTrigger();
        out.state[c] = trigger ? ContactSet.TRIGGER : ContactSet.SOLVED;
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
}
