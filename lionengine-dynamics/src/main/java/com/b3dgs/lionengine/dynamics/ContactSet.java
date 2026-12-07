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
 * The contacts of one step, in ascending contact key, with the solver values of their points (REQ-DYN-002, ADR-0224,
 * ADR-0225).
 *
 * <p>
 * A contact joins a body {@code A} to a body {@code B} of greater ID, or to a solid tile; its key is the ID of
 * {@code A}, then its tiles before its bodies, the tiles by their center (vertical, then horizontal coordinate), the
 * bodies by ID. It holds the normal of its manifold, from {@code A} toward {@code B}, the combined friction and
 * restitution and at most {@link ContactManifold#MAX_POINTS} points. Per point: the feature key, the accumulated
 * normal and tangent impulses (newton seconds, kept from the previous step for warm starting), the arms from the
 * centers of mass, the effective masses, the restitution speed and the surface points of {@code A} and {@code B} in
 * their body frames (a tile in the world) for the position correction. Two sets are kept by the system, the current
 * one and the previous one, swapped at each step. The arrays double when a step has more contacts and never shrink.
 * </p>
 */
final class ContactSet
{
    /** Points per contact. */
    static final int POINTS = ContactManifold.MAX_POINTS;
    /** Body index of a tile. */
    static final int TILE = -1;
    /** Half of a value. */
    private static final double HALF = 0.5;

    /** Body index of {@code A}. */
    int[] indexA;
    /** Body index of {@code B}, {@link #TILE} for a tile. */
    int[] indexB;
    /** ID of {@code A}. */
    long[] idA;
    /** ID of {@code B}, {@code 0} for a tile. */
    long[] idB;
    /** Tile center horizontal coordinate, in meters. */
    double[] tileX;
    /** Tile center vertical coordinate, in meters. */
    double[] tileY;
    /** Normal horizontal component. */
    double[] normalX;
    /** Normal vertical component. */
    double[] normalY;
    /** Combined friction. */
    double[] friction;
    /** Combined restitution. */
    double[] restitution;
    /** Point count. */
    int[] points;
    /** Block matrix of the normal impulses of two points, first diagonal term, per kilogram. */
    double[] block11;
    /** Block matrix of the normal impulses of two points, cross term, per kilogram. */
    double[] block12;
    /** Block matrix of the normal impulses of two points, second diagonal term, per kilogram. */
    double[] block22;
    /** Feature key, per point. */
    int[] feature;
    /** Accumulated normal impulse, per point, in newton seconds. */
    double[] normalImpulse;
    /** Accumulated tangent impulse, per point, in newton seconds. */
    double[] tangentImpulse;
    /** Arm from the center of {@code A}, horizontal, per point, in meters. */
    double[] armAx;
    /** Arm from the center of {@code A}, vertical, per point, in meters. */
    double[] armAy;
    /** Arm from the center of {@code B}, horizontal, per point, in meters. */
    double[] armBx;
    /** Arm from the center of {@code B}, vertical, per point, in meters. */
    double[] armBy;
    /** Effective mass along the normal, per point, in kilograms. */
    double[] normalMass;
    /** Effective mass along the tangent, per point, in kilograms. */
    double[] tangentMass;
    /** Depth along the normal, per point, in meters, negative for a gap. */
    double[] depth;
    /** Target normal speed, per point, in meters per second: the restitution speed, or minus the gap per step. */
    double[] target;
    /** Surface point of {@code A} in its frame, horizontal, per point, in meters. */
    double[] surfaceAx;
    /** Surface point of {@code A} in its frame, vertical, per point, in meters. */
    double[] surfaceAy;
    /** Surface point of {@code B} in its frame (the world for a tile), horizontal, per point, in meters. */
    double[] surfaceBx;
    /** Surface point of {@code B} in its frame (the world for a tile), vertical, per point, in meters. */
    double[] surfaceBy;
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
     * @return The contact index.
     */
    int add(Bodies bodies, int a, int b, double centerX, double centerY, ContactManifold manifold, double shift)
    {
        if (count == indexA.length)
        {
            grow();
        }
        final int c = count;
        final boolean tile = b == TILE;
        indexA[c] = a;
        indexB[c] = b;
        idA[c] = bodies.ids[a];
        idB[c] = tile ? 0L : bodies.ids[b];
        tileX[c] = centerX;
        tileY[c] = centerY;
        normalX[c] = manifold.getNormalX();
        normalY[c] = manifold.getNormalY();
        points[c] = manifold.getCount();
        for (int k = 0; k < points[c]; k++)
        {
            addPoint(bodies, c, k, manifold, shift);
        }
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
        final boolean tile = b == TILE;
        final int p = c * POINTS + k;
        feature[p] = manifold.getFeature(k);
        normalImpulse[p] = 0.0;
        tangentImpulse[p] = 0.0;
        final double px = manifold.getPointX(k) + normalX[c] * shift * HALF;
        final double py = manifold.getPointY(k) + normalY[c] * shift * HALF;
        depth[p] = manifold.getDepth(k) - shift;
        final double half = depth[p] * HALF;
        armAx[p] = px - bodies.x[a];
        armAy[p] = py - bodies.y[a];
        armBx[p] = px - (tile ? tileX[c] : bodies.x[b]);
        armBy[p] = py - (tile ? tileY[c] : bodies.y[b]);
        setSurface(bodies, a, p, px + normalX[c] * half, py + normalY[c] * half, surfaceAx, surfaceAy);
        setSurface(bodies, b, p, px - normalX[c] * half, py - normalY[c] * half, surfaceBx, surfaceBy);
    }

    /**
     * Writes a surface point in the frame of its body, in the world for a tile.
     *
     * @param bodies The bodies.
     * @param body The body index, {@link #TILE} for a tile.
     * @param p The point index.
     * @param worldX The surface point horizontal coordinate, in meters.
     * @param worldY The surface point vertical coordinate, in meters.
     * @param outX The horizontal coordinates receiving the point.
     * @param outY The vertical coordinates receiving the point.
     */
    private static void setSurface(Bodies bodies,
                                   int body,
                                   int p,
                                   double worldX,
                                   double worldY,
                                   double[] outX,
                                   double[] outY)
    {
        double localX = worldX;
        double localY = worldY;
        if (body != TILE)
        {
            final double cos = Math.cos(bodies.angle[body]);
            final double sin = Math.sin(bodies.angle[body]);
            final double dx = worldX - bodies.x[body];
            final double dy = worldY - bodies.y[body];
            localX = cos * dx + sin * dy;
            localY = cos * dy - sin * dx;
        }
        outX[p] = localX;
        outY[p] = localY;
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
        return -other.compare(o, idA[c], idB[c], tileX[c], tileY[c]);
    }

    /**
     * Compares the key of a contact of this set with a key.
     *
     * @param c The contact of this set.
     * @param keyA The ID of {@code A}.
     * @param keyB The ID of {@code B}, {@code 0} for a tile.
     * @param centerX The tile center horizontal coordinate, {@code 0} for a body.
     * @param centerY The tile center vertical coordinate, {@code 0} for a body.
     * @return A negative number, zero or a positive number as the contact comes before, with or after the key.
     */
    int compare(int c, long keyA, long keyB, double centerX, double centerY)
    {
        int result = Long.compare(idA[c], keyA);
        if (result == 0)
        {
            result = Long.compare(idB[c], keyB);
        }
        if (result == 0)
        {
            result = Double.compare(tileY[c], centerY);
        }
        if (result == 0)
        {
            result = Double.compare(tileX[c], centerX);
        }
        return result;
    }

    /**
     * Doubles the capacity, keeping the contacts.
     */
    private void grow()
    {
        final ContactSet larger = new ContactSet(indexA.length * 2);
        copyContacts(larger);
        indexA = larger.indexA;
        indexB = larger.indexB;
        idA = larger.idA;
        idB = larger.idB;
        tileX = larger.tileX;
        tileY = larger.tileY;
        normalX = larger.normalX;
        normalY = larger.normalY;
        friction = larger.friction;
        restitution = larger.restitution;
        points = larger.points;
        feature = larger.feature;
        normalImpulse = larger.normalImpulse;
        tangentImpulse = larger.tangentImpulse;
        adopt(larger);
    }

    /**
     * Copies the contacts into a larger set: their keys, normals, coefficients, features and impulses.
     *
     * @param larger The larger set.
     */
    private void copyContacts(ContactSet larger)
    {
        System.arraycopy(indexA, 0, larger.indexA, 0, count);
        System.arraycopy(indexB, 0, larger.indexB, 0, count);
        System.arraycopy(idA, 0, larger.idA, 0, count);
        System.arraycopy(idB, 0, larger.idB, 0, count);
        System.arraycopy(tileX, 0, larger.tileX, 0, count);
        System.arraycopy(tileY, 0, larger.tileY, 0, count);
        System.arraycopy(normalX, 0, larger.normalX, 0, count);
        System.arraycopy(normalY, 0, larger.normalY, 0, count);
        System.arraycopy(friction, 0, larger.friction, 0, count);
        System.arraycopy(restitution, 0, larger.restitution, 0, count);
        System.arraycopy(points, 0, larger.points, 0, count);
        final int n = count * POINTS;
        System.arraycopy(feature, 0, larger.feature, 0, n);
        System.arraycopy(normalImpulse, 0, larger.normalImpulse, 0, n);
        System.arraycopy(tangentImpulse, 0, larger.tangentImpulse, 0, n);
    }

    /**
     * Takes the per-point solver arrays of a larger set, filled by the solver after the contacts are added.
     *
     * @param larger The larger set.
     */
    private void adopt(ContactSet larger)
    {
        block11 = larger.block11;
        block12 = larger.block12;
        block22 = larger.block22;
        armAx = larger.armAx;
        armAy = larger.armAy;
        armBx = larger.armBx;
        armBy = larger.armBy;
        normalMass = larger.normalMass;
        tangentMass = larger.tangentMass;
        depth = larger.depth;
        target = larger.target;
        surfaceAx = larger.surfaceAx;
        surfaceAy = larger.surfaceAy;
        surfaceBx = larger.surfaceBx;
        surfaceBy = larger.surfaceBy;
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
        idA = new long[capacity];
        idB = new long[capacity];
        tileX = new double[capacity];
        tileY = new double[capacity];
        normalX = new double[capacity];
        normalY = new double[capacity];
        friction = new double[capacity];
        restitution = new double[capacity];
        points = new int[capacity];
        block11 = new double[capacity];
        block12 = new double[capacity];
        block22 = new double[capacity];
        final int n = capacity * POINTS;
        feature = new int[n];
        normalImpulse = new double[n];
        tangentImpulse = new double[n];
        armAx = new double[n];
        armAy = new double[n];
        armBx = new double[n];
        armBy = new double[n];
        normalMass = new double[n];
        tangentMass = new double[n];
        depth = new double[n];
        target = new double[n];
        surfaceAx = new double[n];
        surfaceAy = new double[n];
        surfaceBx = new double[n];
        surfaceBy = new double[n];
    }
}
