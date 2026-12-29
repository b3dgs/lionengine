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

import com.b3dgs.lionengine.physics.ContactManifold;

/**
 * The contacts of one step, in ascending contact key, with the solver values of their points (REQ-DYN-002,
 * REQ-DYN-003, REQ-DYN-006, ADR-0224, ADR-0227, ADR-0233, ADR-0590).
 *
 * <p>
 * A contact joins a body {@code A} to a body {@code B} of greater ID, or to a solid tile; its key is the ID of
 * {@code A}, then its tiles before its bodies, the tiles by their center (vertical, then horizontal coordinate), the
 * bodies by ID, then the part of {@code B} and the part of {@code A} it joins, each part of a compound having contacts
 * of its own. It holds the normal of its manifold, from {@code A} toward {@code B}, the middle of its points, the
 * combined friction and restitution, its state ({@link #SOLVED}, {@link #RESTING} or {@link #TRIGGER}), and at most
 * {@link ContactManifold#MAX_POINTS} points. Per point: the feature key, the accumulated
 * normal and tangent impulses (newton seconds, kept from the previous step for warm starting), the arms from the
 * centers of mass, the effective masses, the restitution speed and the surface points of {@code A} and {@code B} in
 * their body frames (a tile in the world) for the position correction. Two sets are kept by the system, the current
 * one and the previous one, swapped at each step. The arrays double when a step has more contacts, keeping the
 * contacts added, and never shrink.
 * </p>
 */
final class ContactSet
{
    /** Points per contact. */
    static final int POINTS = ContactManifold.MAX_POINTS;
    /** Body index of a tile. */
    static final int TILE = -1;
    /** The values of the block matrix of a contact: its two diagonal terms and its off-diagonal term. */
    static final int BLOCK_VALUES = 3;
    /** State of a contact the step solves: no trigger in it and an awake dynamic body. */
    static final byte SOLVED = 0;
    /** State of a contact the step does not solve: its dynamic bodies all sleep. */
    static final byte RESTING = 1;
    /** State of a contact with a trigger in it: reported, never solved. */
    static final byte TRIGGER = 2;
    /** Half of a value. */
    private static final double HALF = 0.5;

    /** Body index of {@code A}. */
    int[] indexA;
    /** Body index of {@code B}, {@link #TILE} for a tile. */
    int[] indexB;
    /** ID of {@code A} then of {@code B}, two values per contact, {@code 0} for a tile. */
    long[] ids;
    /** Tile center, horizontal then vertical, two values per contact, in meters. */
    double[] tileCenter;
    /**
     * Part of {@code A} then of {@code B}, two values per contact: {@code 0} but for a compound, the kind of a tile
     * ({@link TileBuffer}).
     */
    int[] parts;
    /** Normal horizontal component. */
    double[] normalX;
    /** Normal vertical component. */
    double[] normalY;
    /** Combined friction. */
    double[] friction;
    /** Combined restitution. */
    double[] restitution;
    /** Middle of the points at the poses of the manifold, horizontal then vertical, two per contact, in meters. */
    double[] middle;
    /** State: {@link #SOLVED}, {@link #RESTING} or {@link #TRIGGER}. */
    byte[] state;
    /** Point count. */
    int[] pointCount;
    /**
     * Block matrix of the normal impulses of two points, three terms per contact: the first diagonal term, the cross
     * term, the second diagonal term, per kilogram.
     */
    double[] block;
    /** Feature key, per point. */
    int[] feature;
    /** Accumulated normal impulse, per point, in newton seconds. */
    double[] normalImpulse;
    /** Accumulated tangent impulse, per point, in newton seconds. */
    double[] tangentImpulse;
    /** Arm from the center of {@code A}, horizontal then vertical, two values per point, in meters. */
    double[] armA;
    /** Arm from the center of {@code B}, horizontal then vertical, two values per point, in meters. */
    double[] armB;
    /** Effective mass along the normal, per point, in kilograms. */
    double[] normalMass;
    /** Effective mass along the tangent, per point, in kilograms. */
    double[] tangentMass;
    /** Depth along the normal, per point, in meters, negative for a gap. */
    double[] depth;
    /** Target normal speed, per point, in meters per second: the restitution speed, or minus the gap per step. */
    double[] target;
    /** Surface point of {@code A} in its frame, horizontal then vertical, two values per point, in meters. */
    double[] surfaceA;
    /**
     * Surface point of {@code B} in its frame (the world for a tile), horizontal then vertical, two values per point,
     * in meters.
     */
    double[] surfaceB;
    /** Number of contacts. */
    int count;

    /**
     * Creates an empty set.
     *
     * @param capacity The initial capacity of contacts, positive.
     */
    ContactSet(int capacity)
    {
        super();
        allocate(capacity);
    }

    /**
     * Adds a contact and the geometry of its points: the arms from the centers of mass and the surface points of
     * {@code A} and {@code B} in their frames (a tile in the world).
     *
     * @param bodies The bodies, at the poses of the manifold.
     * @param a The body index of {@code A}.
     * @param b The body index of {@code B}, {@link #TILE} for a tile.
     * @param centerX The tile center horizontal coordinate, {@code 0} for a body, in meters.
     * @param centerY The tile center vertical coordinate, {@code 0} for a body, in meters.
     * @param manifold The manifold of the pair, {@code A} first, with at least one point.
     * @param shift The distance by which {@code B} was moved toward {@code A} along the normal of the previous step
     *            for the manifold, in meters, removed from the depths: {@code 0} for a new contact.
     * @return The contact index, its parts {@code 0}.
     */
    int add(Bodies bodies, int a, int b, double centerX, double centerY, ContactManifold manifold, double shift)
    {
        if (count == indexA.length)
        {
            grow();
        }
        final int c = count;
        indexA[c] = a;
        indexB[c] = b;
        ids[2 * c] = bodies.ids[a];
        ids[2 * c + 1] = b == TILE ? 0L : bodies.ids[b];
        tileCenter[2 * c] = centerX;
        tileCenter[2 * c + 1] = centerY;
        parts[2 * c] = 0;
        parts[2 * c + 1] = 0;
        normalX[c] = manifold.getNormalX();
        normalY[c] = manifold.getNormalY();
        pointCount[c] = manifold.getCount();
        middle[2 * c] = 0.0;
        middle[2 * c + 1] = 0.0;
        for (int k = 0; k < pointCount[c]; k++)
        {
            addPoint(bodies, c, k, manifold, shift);
        }
        middle[2 * c] /= pointCount[c];
        middle[2 * c + 1] /= pointCount[c];
        count++;
        return c;
    }

    /**
     * Adds a point of a contact: its feature key, its depth, its arms and its surface points.
     *
     * @param bodies The bodies, at the poses of the manifold.
     * @param c The contact, its bodies, tile center and normal set.
     * @param k The rank of the point in the manifold.
     * @param manifold The manifold of the pair.
     * @param shift The distance by which {@code B} was moved toward {@code A}, in meters.
     */
    private void addPoint(Bodies bodies, int c, int k, ContactManifold manifold, double shift)
    {
        final int a = indexA[c];
        final int b = indexB[c];
        final boolean onTile = b == TILE;
        final int p = c * POINTS + k;
        feature[p] = manifold.getFeature(k);
        normalImpulse[p] = 0.0;
        tangentImpulse[p] = 0.0;
        final double px = manifold.getPointX(k) + normalX[c] * shift * HALF;
        final double py = manifold.getPointY(k) + normalY[c] * shift * HALF;
        depth[p] = manifold.getDepth(k) - shift;
        middle[2 * c] += px;
        middle[2 * c + 1] += py;
        final double half = depth[p] * HALF;
        armA[2 * p] = px - bodies.x[a];
        armA[2 * p + 1] = py - bodies.y[a];
        armB[2 * p] = px - (onTile ? tileCenter[2 * c] : bodies.x[b]);
        armB[2 * p + 1] = py - (onTile ? tileCenter[2 * c + 1] : bodies.y[b]);
        setSurface(bodies, a, p, px + normalX[c] * half, py + normalY[c] * half, surfaceA);
        setSurface(bodies, b, p, px - normalX[c] * half, py - normalY[c] * half, surfaceB);
    }

    /**
     * Writes a surface point in the frame of its body, in the world for a tile.
     *
     * @param bodies The bodies.
     * @param body The body index, {@link #TILE} for a tile.
     * @param p The point index.
     * @param worldX The surface point horizontal coordinate, in meters.
     * @param worldY The surface point vertical coordinate, in meters.
     * @param out The coordinates receiving the point, horizontal then vertical, two values per point.
     */
    private static void setSurface(Bodies bodies,
                                   int body,
                                   int p,
                                   double worldX,
                                   double worldY,
                                   double[] out)
    {
        double localX = worldX;
        double localY = worldY;
        if (body != TILE)
        {
            final Rotations rotations = bodies.rotations;
            rotations.turn(body, bodies.angle[body]);
            final double cos = rotations.cos[body];
            final double sin = rotations.sin[body];
            final double dx = worldX - bodies.x[body];
            final double dy = worldY - bodies.y[body];
            localX = cos * dx + sin * dy;
            localY = cos * dy - sin * dx;
        }
        out[2 * p] = localX;
        out[2 * p + 1] = localY;
    }

    /**
     * Compares the keys of a contact of this set and of another one.
     *
     * @param c The contact of this set.
     * @param other The other set.
     * @param o The contact of the other set.
     * @return A negative number, zero or a positive number as this contact comes before, with or after the other one.
     */
    int compare(int c, ContactSet other, int o)
    {
        final int result = comparePairs(c, other, o);
        return result == 0 ? compareParts(c, other.parts[2 * o], other.parts[2 * o + 1]) : result;
    }

    /**
     * Compares the pairs of a contact of this set and of another one, whatever their parts.
     *
     * @param c The contact of this set.
     * @param other The other set.
     * @param o The contact of the other set.
     * @return A negative number, zero or a positive number as this pair comes before, with or after the other one.
     */
    int comparePairs(int c, ContactSet other, int o)
    {
        return comparePair(c,
                           other.ids[2 * o],
                           other.ids[2 * o + 1],
                           other.tileCenter[2 * o],
                           other.tileCenter[2 * o + 1]);
    }

    /**
     * Compares the pair of a contact of this set with a pair.
     *
     * @param c The contact of this set.
     * @param keyA The ID of {@code A}.
     * @param keyB The ID of {@code B}, {@code 0} for a tile.
     * @param centerX The tile center horizontal coordinate, {@code 0} for a body.
     * @param centerY The tile center vertical coordinate, {@code 0} for a body.
     * @return A negative number, zero or a positive number as the contact comes before, with or after the pair.
     */
    int comparePair(int c, long keyA, long keyB, double centerX, double centerY)
    {
        int result = Long.compare(ids[2 * c], keyA);
        if (result == 0)
        {
            result = Long.compare(ids[2 * c + 1], keyB);
        }
        if (result == 0)
        {
            result = Double.compare(tileCenter[2 * c + 1], centerY);
        }
        if (result == 0)
        {
            result = Double.compare(tileCenter[2 * c], centerX);
        }
        return result;
    }

    /**
     * Compares the parts of a contact of this set with two parts.
     *
     * @param c The contact of this set.
     * @param a The part of {@code A}.
     * @param b The part of {@code B}, compared first.
     * @return A negative number, zero or a positive number as the contact comes before, with or after the parts.
     */
    int compareParts(int c, int a, int b)
    {
        final int result = Integer.compare(parts[2 * c + 1], b);
        return result == 0 ? Integer.compare(parts[2 * c], a) : result;
    }

    /**
     * Returns the first contact of the next pair: the contacts of the parts of two bodies follow each other.
     *
     * @param c A contact.
     * @return The index of the first later contact of another pair, the number of contacts if there is none.
     */
    int nextPair(int c)
    {
        int next = c + 1;
        while (next < count && comparePairs(next, this, c) == 0)
        {
            next++;
        }
        return next;
    }

    /**
     * Doubles the capacity, keeping the contacts added: their keys, normals, middles, coefficients, states, features,
     * impulses, arms, depths and surface points (the solver fills the other values once the contacts are added).
     */
    private void grow()
    {
        final ContactSet larger = new ContactSet(indexA.length * 2);
        copyContacts(larger);
        copyPoints(larger);
        indexA = larger.indexA;
        indexB = larger.indexB;
        ids = larger.ids;
        tileCenter = larger.tileCenter;
        parts = larger.parts;
        normalX = larger.normalX;
        normalY = larger.normalY;
        middle = larger.middle;
        friction = larger.friction;
        restitution = larger.restitution;
        state = larger.state;
        pointCount = larger.pointCount;
        adopt(larger);
    }

    /**
     * Copies the values of the contacts into a larger set: their keys, normals, middles, coefficients and states.
     *
     * @param larger The larger set.
     */
    private void copyContacts(ContactSet larger)
    {
        System.arraycopy(indexA, 0, larger.indexA, 0, count);
        System.arraycopy(indexB, 0, larger.indexB, 0, count);
        System.arraycopy(ids, 0, larger.ids, 0, count * 2);
        System.arraycopy(tileCenter, 0, larger.tileCenter, 0, count * 2);
        System.arraycopy(parts, 0, larger.parts, 0, count * 2);
        System.arraycopy(normalX, 0, larger.normalX, 0, count);
        System.arraycopy(normalY, 0, larger.normalY, 0, count);
        System.arraycopy(middle, 0, larger.middle, 0, count * 2);
        System.arraycopy(friction, 0, larger.friction, 0, count);
        System.arraycopy(restitution, 0, larger.restitution, 0, count);
        System.arraycopy(state, 0, larger.state, 0, count);
        System.arraycopy(pointCount, 0, larger.pointCount, 0, count);
    }

    /**
     * Copies the values of the points of the contacts into a larger set: their features, impulses, arms, depths and
     * surface points.
     *
     * @param larger The larger set.
     */
    private void copyPoints(ContactSet larger)
    {
        final int n = count * POINTS;
        System.arraycopy(feature, 0, larger.feature, 0, n);
        System.arraycopy(normalImpulse, 0, larger.normalImpulse, 0, n);
        System.arraycopy(tangentImpulse, 0, larger.tangentImpulse, 0, n);
        System.arraycopy(depth, 0, larger.depth, 0, n);
        System.arraycopy(armA, 0, larger.armA, 0, n * 2);
        System.arraycopy(armB, 0, larger.armB, 0, n * 2);
        System.arraycopy(surfaceA, 0, larger.surfaceA, 0, n * 2);
        System.arraycopy(surfaceB, 0, larger.surfaceB, 0, n * 2);
    }

    /**
     * Takes the per-point arrays of a larger set.
     *
     * @param larger The larger set.
     */
    private void adopt(ContactSet larger)
    {
        block = larger.block;
        feature = larger.feature;
        normalImpulse = larger.normalImpulse;
        tangentImpulse = larger.tangentImpulse;
        armA = larger.armA;
        armB = larger.armB;
        normalMass = larger.normalMass;
        tangentMass = larger.tangentMass;
        depth = larger.depth;
        target = larger.target;
        surfaceA = larger.surfaceA;
        surfaceB = larger.surfaceB;
    }

    /**
     * Tells whether a trigger is in a contact.
     *
     * @param c The contact.
     * @return {@code true} for a trigger contact: reported, never solved.
     */
    boolean isTrigger(int c)
    {
        return state[c] == TRIGGER;
    }

    /**
     * Tells whether the step solves a contact.
     *
     * @param c The contact.
     * @return {@code true} when no trigger is in it and one of its dynamic bodies is awake.
     */
    boolean isSolved(int c)
    {
        return state[c] == SOLVED;
    }

    /**
     * Returns the sum of the normal impulses of the points of a contact.
     *
     * @param c The contact.
     * @return The sum, in newton seconds.
     */
    double getNormalImpulse(int c)
    {
        double sum = 0.0;
        for (int k = 0; k < pointCount[c]; k++)
        {
            sum += normalImpulse[c * POINTS + k];
        }
        return sum;
    }

    /**
     * Allocates the arrays.
     *
     * @param capacity The capacity of contacts.
     */
    private void allocate(int capacity)
    {
        indexA = new int[capacity];
        indexB = new int[capacity];
        ids = new long[capacity * 2];
        tileCenter = new double[capacity * 2];
        parts = new int[capacity * 2];
        normalX = new double[capacity];
        normalY = new double[capacity];
        middle = new double[capacity * 2];
        friction = new double[capacity];
        restitution = new double[capacity];
        state = new byte[capacity];
        pointCount = new int[capacity];
        block = new double[capacity * BLOCK_VALUES];
        final int n = capacity * POINTS;
        feature = new int[n];
        normalImpulse = new double[n];
        tangentImpulse = new double[n];
        armA = new double[n * 2];
        armB = new double[n * 2];
        normalMass = new double[n];
        tangentMass = new double[n];
        depth = new double[n];
        target = new double[n];
        surfaceA = new double[n * 2];
        surfaceB = new double[n * 2];
    }
}
