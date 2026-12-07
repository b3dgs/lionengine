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

package com.b3dgs.lionengine.physics;

/**
 * The narrow phase of {@link ContactManifold}: separating axes and clipping for two hulls, closest points for a circle
 * (REQ-PHYS-003, ADR-0221, ADR-0222).
 *
 * <p>
 * Two hulls: the edge of each hull whose vertices of the other hull are the least behind it gives the separation of
 * that hull, positive when they do not meet; the edge of {@code A} is the reference unless the edge of {@code B}
 * penetrates less by more than {@link ContactManifold#FACE_TOLERANCE}. The edge of the other hull most opposed to the
 * reference normal is the incident edge; it is clipped to the side planes of the reference edge and its points behind
 * the reference edge are the contact points. Feature keys pack, from the low bits: the vertex index (3 bits), the kind
 * (an incident vertex, or a point cut by the side plane of a reference vertex), the incident edge (3 bits), the
 * reference edge (3 bits) and whether {@code B} holds the reference edge. A circle and a hull: the key of a face is its
 * index, the key of a vertex its index plus {@link Hull#MAX_VERTICES}.
 * </p>
 *
 * <p>
 * Holds the clipping buffers of one manifold; allocates nothing after its creation.
 * </p>
 */
final class HullCollider
{
    /** Shift of the kind in a feature key. */
    private static final int KIND_SHIFT = 3;
    /** Shift of the incident edge in a feature key. */
    private static final int INCIDENT_SHIFT = 4;
    /** Shift of the reference edge in a feature key. */
    private static final int REFERENCE_SHIFT = 7;
    /** Shift of the reference side in a feature key. */
    private static final int FLIP_SHIFT = 10;
    /** Half of a value. */
    private static final double HALF = 0.5;

    /** Clipped points horizontal coordinates. */
    private final double[] clipX = new double[ContactManifold.MAX_POINTS];
    /** Clipped points vertical coordinates. */
    private final double[] clipY = new double[ContactManifold.MAX_POINTS];
    /** Clipped points feature keys. */
    private final int[] clipKey = new int[ContactManifold.MAX_POINTS];
    /** Edge of the last separation search. */
    private int edge;
    /** Separation of the last separation search, in meters. */
    private double separation;

    /**
     * Creates the collider.
     */
    HullCollider()
    {
        super();
    }

    /**
     * Fills a cleared manifold for two circles.
     *
     * @param xa The center X of {@code A}, in meters.
     * @param ya The center Y of {@code A}, in meters.
     * @param ra The radius of {@code A}, in meters.
     * @param xb The center X of {@code B}, in meters.
     * @param yb The center Y of {@code B}, in meters.
     * @param rb The radius of {@code B}, in meters.
     * @param manifold The manifold.
     */
    static void circles(double xa, double ya, double ra, double xb, double yb, double rb, ContactManifold manifold)
    {
        final double dx = xb - xa;
        final double dy = yb - ya;
        final double squared = dx * dx + dy * dy;
        final double sum = ra + rb;
        if (squared <= sum * sum)
        {
            final double distance = Math.sqrt(squared);
            final boolean apart = squared > 0.0;
            final double nx = apart ? dx / distance : 0.0;
            final double ny = apart ? dy / distance : 1.0;
            final double ax = xa + nx * ra;
            final double ay = ya + ny * ra;
            final double bx = xb - nx * rb;
            final double by = yb - ny * rb;
            manifold.setNormal(nx, ny);
            manifold.addPoint((ax + bx) * HALF, (ay + by) * HALF, sum - distance, 0);
        }
    }

    /**
     * Fills a cleared manifold for a hull as {@code A} and a circle as {@code B}.
     *
     * @param hull The hull.
     * @param cx The circle center X, in meters.
     * @param cy The circle center Y, in meters.
     * @param radius The circle radius, in meters.
     * @param manifold The manifold.
     */
    static void circle(Hull hull, double cx, double cy, double radius, ContactManifold manifold)
    {
        final int count = hull.getCount();
        double best = Double.NEGATIVE_INFINITY;
        int face = 0;
        for (int i = 0; i < count; i++)
        {
            final double s = hull.normalX[i] * (cx - hull.x[i]) + hull.normalY[i] * (cy - hull.y[i]);
            if (s > best)
            {
                best = s;
                face = i;
            }
        }
        if (best > radius)
        {
            return;
        }
        final int next = face + 1 < count ? face + 1 : 0;
        if (best <= 0.0)
        {
            face(hull, face, best, cx, cy, radius, manifold);
        }
        else if ((cx - hull.x[face]) * (hull.x[next] - hull.x[face])
                 + (cy - hull.y[face]) * (hull.y[next] - hull.y[face]) <= 0.0)
        {
            vertex(hull, face, cx, cy, radius, manifold);
        }
        else if ((cx - hull.x[next]) * (hull.x[face] - hull.x[next])
                 + (cy - hull.y[next]) * (hull.y[face] - hull.y[next]) <= 0.0)
        {
            vertex(hull, next, cx, cy, radius, manifold);
        }
        else
        {
            face(hull, face, best, cx, cy, radius, manifold);
        }
    }

    /**
     * Fills a cleared manifold for two hulls.
     *
     * @param a The hull {@code A}.
     * @param b The hull {@code B}.
     * @param manifold The manifold.
     */
    void collide(Hull a, Hull b, ContactManifold manifold)
    {
        maxSeparation(a, b);
        final int edgeA = edge;
        final double separationA = separation;
        if (separationA <= 0.0)
        {
            maxSeparation(b, a);
        }
        final boolean meet = separationA <= 0.0 && separation <= 0.0;
        if (meet && separation > separationA + ContactManifold.FACE_TOLERANCE)
        {
            clip(b, edge, a, true, manifold);
        }
        else if (meet)
        {
            clip(a, edgeA, b, false, manifold);
        }
    }

    /**
     * Writes the contact of a circle on a face of a hull.
     *
     * @param hull The hull.
     * @param face The face index.
     * @param distance The signed distance of the center to the face, in meters.
     * @param cx The circle center X, in meters.
     * @param cy The circle center Y, in meters.
     * @param radius The circle radius, in meters.
     * @param manifold The manifold.
     */
    private static void face(Hull hull,
                             int face,
                             double distance,
                             double cx,
                             double cy,
                             double radius,
                             ContactManifold manifold)
    {
        final double nx = hull.normalX[face];
        final double ny = hull.normalY[face];
        final double depth = radius - distance;
        final double offset = distance + depth * HALF;
        manifold.setNormal(nx, ny);
        manifold.addPoint(cx - nx * offset, cy - ny * offset, depth, face);
    }

    /**
     * Writes the contact of a circle on a vertex of a hull, if the circle reaches it.
     *
     * @param hull The hull.
     * @param vertex The vertex index.
     * @param cx The circle center X, in meters.
     * @param cy The circle center Y, in meters.
     * @param radius The circle radius, in meters.
     * @param manifold The manifold.
     */
    private static void vertex(Hull hull, int vertex, double cx, double cy, double radius, ContactManifold manifold)
    {
        final double dx = cx - hull.x[vertex];
        final double dy = cy - hull.y[vertex];
        final double squared = dx * dx + dy * dy;
        if (squared <= radius * radius)
        {
            final double distance = Math.sqrt(squared);
            final double nx = dx / distance;
            final double ny = dy / distance;
            final double depth = radius - distance;
            final double offset = distance + depth * HALF;
            manifold.setNormal(nx, ny);
            manifold.addPoint(cx - nx * offset, cy - ny * offset, depth, Hull.MAX_VERTICES + vertex);
        }
    }

    /**
     * Finds the edge of a hull with the largest separation from another hull, the first one on a tie.
     *
     * @param hull The hull whose edges are tested.
     * @param other The other hull.
     */
    private void maxSeparation(Hull hull, Hull other)
    {
        final int count = hull.getCount();
        final int otherCount = other.getCount();
        double best = Double.NEGATIVE_INFINITY;
        int bestEdge = 0;
        for (int i = 0; i < count; i++)
        {
            final double nx = hull.normalX[i];
            final double ny = hull.normalY[i];
            final double vx = hull.x[i];
            final double vy = hull.y[i];
            double least = Double.POSITIVE_INFINITY;
            for (int j = 0; j < otherCount; j++)
            {
                least = Math.min(least, nx * (other.x[j] - vx) + ny * (other.y[j] - vy));
            }
            if (least > best)
            {
                best = least;
                bestEdge = i;
            }
        }
        edge = bestEdge;
        separation = best;
    }

    /**
     * Clips the incident edge to the reference edge and writes the points behind it.
     *
     * @param reference The hull of the reference edge.
     * @param referenceEdge The reference edge index.
     * @param incident The other hull.
     * @param flip {@code true} if the reference hull is {@code B}.
     * @param manifold The manifold.
     */
    private void clip(Hull reference, int referenceEdge, Hull incident, boolean flip, ContactManifold manifold)
    {
        final double nx = reference.normalX[referenceEdge];
        final double ny = reference.normalY[referenceEdge];
        final int referenceNext = referenceEdge + 1 < reference.getCount() ? referenceEdge + 1 : 0;
        final int incidentEdge = incidentEdge(incident, nx, ny);
        final int incidentNext = incidentEdge + 1 < incident.getCount() ? incidentEdge + 1 : 0;
        final int base = ((flip ? 1 : 0) << FLIP_SHIFT)
                         | (referenceEdge << REFERENCE_SHIFT)
                         | (incidentEdge << INCIDENT_SHIFT);
        clipX[0] = incident.x[incidentEdge];
        clipY[0] = incident.y[incidentEdge];
        clipKey[0] = base | incidentEdge;
        clipX[1] = incident.x[incidentNext];
        clipY[1] = incident.y[incidentNext];
        clipKey[1] = base | incidentNext;

        final double tx = -ny;
        final double ty = nx;
        final double start = tx * reference.x[referenceEdge] + ty * reference.y[referenceEdge];
        final double end = tx * reference.x[referenceNext] + ty * reference.y[referenceNext];
        final int cut = base | (1 << KIND_SHIFT);
        if (clipSide(-tx, -ty, -start, cut | referenceEdge) && clipSide(tx, ty, end, cut | referenceNext))
        {
            final double front = nx * reference.x[referenceEdge] + ny * reference.y[referenceEdge];
            manifold.setNormal(flip ? -nx : nx, flip ? -ny : ny);
            writePoints(nx, ny, front, manifold);
        }
    }

    /**
     * Writes the clipped points behind the reference edge.
     *
     * @param nx The reference normal horizontal component.
     * @param ny The reference normal vertical component.
     * @param front The offset of the reference edge along its normal.
     * @param manifold The manifold, its normal set.
     */
    private void writePoints(double nx, double ny, double front, ContactManifold manifold)
    {
        for (int i = 0; i < ContactManifold.MAX_POINTS; i++)
        {
            final double depth = front - (nx * clipX[i] + ny * clipY[i]);
            if (depth >= 0.0)
            {
                final double offset = depth * HALF;
                manifold.addPoint(clipX[i] + nx * offset, clipY[i] + ny * offset, depth, clipKey[i]);
            }
        }
        if (manifold.getCount() == 0)
        {
            manifold.clear();
        }
    }

    /**
     * Finds the edge of a hull most opposed to a normal, the first one on a tie.
     *
     * @param incident The hull.
     * @param nx The normal horizontal component.
     * @param ny The normal vertical component.
     * @return The edge index.
     */
    private static int incidentEdge(Hull incident, double nx, double ny)
    {
        double least = Double.POSITIVE_INFINITY;
        int found = 0;
        for (int i = 0; i < incident.getCount(); i++)
        {
            final double dot = nx * incident.normalX[i] + ny * incident.normalY[i];
            if (dot < least)
            {
                least = dot;
                found = i;
            }
        }
        return found;
    }

    /**
     * Clips the two buffered points to the half plane {@code nx * x + ny * y <= offset}.
     *
     * @param nx The plane normal horizontal component.
     * @param ny The plane normal vertical component.
     * @param offset The plane offset.
     * @param key The feature key of a point cut by the plane.
     * @return {@code true} if two points remain.
     */
    private boolean clipSide(double nx, double ny, double offset, int key)
    {
        final double d0 = nx * clipX[0] + ny * clipY[0] - offset;
        final double d1 = nx * clipX[1] + ny * clipY[1] - offset;
        final boolean keep0 = d0 <= 0.0;
        final boolean keep1 = d1 <= 0.0;
        final boolean result;
        if (keep0 == keep1)
        {
            result = keep0;
        }
        else
        {
            final double t = d0 / (d0 - d1);
            final double x = clipX[0] + t * (clipX[1] - clipX[0]);
            final double y = clipY[0] + t * (clipY[1] - clipY[0]);
            final int cut = keep0 ? 1 : 0;
            clipX[cut] = x;
            clipY[cut] = y;
            clipKey[cut] = key;
            result = true;
        }
        return result;
    }
}
