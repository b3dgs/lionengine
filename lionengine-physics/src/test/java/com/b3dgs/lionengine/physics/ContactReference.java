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

import java.util.Arrays;
import java.util.Comparator;

import com.b3dgs.lionengine.RandomSource;

/**
 * A shape of a manifold test with its brute-force reference: support function, signed distance and penetration depth
 * computed from the public vertices and values only, independently of the separating axes and the clipping of
 * {@link ContactManifold} (REQ-PHYS-003, ADR-0224).
 *
 * <p>
 * The penetration depth of two shapes is the length of the shortest translation of {@code B} that leaves them only
 * touching, negative (minus their distance) when they do not meet: for two convex polygons, the distance from the
 * origin to the boundary of their Minkowski difference {@code A - B}, built as the convex hull of every difference of
 * their vertices; for a circle, its radius minus the signed distance of its center to the other shape.
 * </p>
 */
final class ContactReference
{
    /** Shape kinds. */
    static final int KINDS = 3;
    /** Kind of a circle. */
    static final int CIRCLE = 0;
    /** Kind of an oriented box. */
    static final int BOX = 1;
    /** Kind of a convex polygon. */
    static final int POLYGON = 2;

    /** Range of a random center, in meters. */
    private static final double RANGE = 2.5;

    /** The kind. */
    private final int kind;
    /** The circle, if the kind is a circle. */
    private final Circle circle;
    /** The box, if the kind is a box. */
    private final OrientedBox box;
    /** The polygon, if the kind is a polygon. */
    private final ConvexPolygon polygon;

    /**
     * Creates a reference shape.
     *
     * @param circle The circle, or {@code null}.
     * @param box The box, or {@code null}.
     * @param polygon The polygon, or {@code null}.
     */
    private ContactReference(Circle circle, OrientedBox box, ConvexPolygon polygon)
    {
        this.circle = circle;
        this.box = box;
        this.polygon = polygon;
        if (circle != null)
        {
            kind = CIRCLE;
        }
        else if (box != null)
        {
            kind = BOX;
        }
        else
        {
            kind = POLYGON;
        }
    }

    /**
     * Wraps a circle.
     *
     * @param circle The circle.
     * @return The shape.
     */
    static ContactReference of(Circle circle)
    {
        return new ContactReference(circle, null, null);
    }

    /**
     * Wraps a box.
     *
     * @param box The box.
     * @return The shape.
     */
    static ContactReference of(OrientedBox box)
    {
        return new ContactReference(null, box, null);
    }

    /**
     * Wraps a polygon.
     *
     * @param polygon The polygon.
     * @return The shape.
     */
    static ContactReference of(ConvexPolygon polygon)
    {
        return new ContactReference(null, null, polygon);
    }

    /**
     * Creates a random shape of a kind.
     *
     * @param random The random source.
     * @param kind The kind.
     * @return The shape.
     */
    static ContactReference random(RandomSource random, int kind)
    {
        final double x = coordinate(random);
        final double y = coordinate(random);
        final ContactReference shape;
        if (kind == CIRCLE)
        {
            shape = of(new Circle(x, y, 0.1 + random.nextDouble() * 1.5));
        }
        else if (kind == BOX)
        {
            shape = of(new OrientedBox(x,
                                       y,
                                       0.1 + quarter(random, random.nextDouble() * 1.5),
                                       0.1 + quarter(random, random.nextDouble() * 1.5),
                                       angle(random)));
        }
        else
        {
            final ConvexPolygon created = new ConvexPolygon(polygon(random));
            created.setPose(x, y, angle(random));
            shape = of(created);
        }
        return shape;
    }

    /**
     * Returns random local vertices of a convex polygon: 3 to 8 points of an ellipse in counter-clockwise order,
     * around a random offset of the local origin.
     *
     * @param random The random source.
     * @return The coordinates.
     */
    static double[] polygon(RandomSource random)
    {
        final int count = ConvexPolygon.MIN_VERTICES
                          + random.nextInt(ConvexPolygon.MAX_VERTICES - ConvexPolygon.MIN_VERTICES + 1);
        final double[] angles = new double[count];
        final double gap = 0.2;
        final double free = 2.0 * Math.PI - gap * count;
        double total = 0.0;
        for (int i = 0; i < count; i++)
        {
            angles[i] = random.nextDouble();
            total += angles[i];
        }
        final double start = random.nextDouble() * 2.0 * Math.PI;
        final double radiusX = 0.2 + random.nextDouble() * 1.5;
        final double radiusY = 0.2 + random.nextDouble() * 1.5;
        final double offsetX = random.nextDouble() - 0.5;
        final double offsetY = random.nextDouble() - 0.5;
        final double[] coordinates = new double[count * 2];
        double at = start;
        for (int i = 0; i < count; i++)
        {
            coordinates[i * 2] = offsetX + radiusX * Math.cos(at);
            coordinates[i * 2 + 1] = offsetY + radiusY * Math.sin(at);
            at += gap + free * angles[i] / total;
        }
        return coordinates;
    }

    /**
     * Returns a random coordinate, a multiple of a quarter for a quarter of the calls.
     *
     * @param random The random source.
     * @return The coordinate.
     */
    private static double coordinate(RandomSource random)
    {
        return quarter(random, (random.nextDouble() * 2.0 - 1.0) * RANGE);
    }

    /**
     * Rounds a value to a multiple of a quarter for a quarter of the calls, so that edges meet exactly.
     *
     * @param random The random source.
     * @param value The value.
     * @return The value, maybe rounded.
     */
    private static double quarter(RandomSource random, double value)
    {
        return random.nextInt(4) == 0 ? Math.round(value * 4.0) / 4.0 : value;
    }

    /**
     * Returns a random angle, a multiple of 90 degrees for a quarter of the calls.
     *
     * @param random The random source.
     * @return The angle, in degrees.
     */
    private static double angle(RandomSource random)
    {
        return random.nextInt(4) == 0 ? 90.0 * random.nextInt(4) : (random.nextDouble() * 2.0 - 1.0) * 360.0;
    }

    /**
     * Returns the reference penetration depth of two shapes.
     *
     * @param a The shape {@code A}.
     * @param b The shape {@code B}.
     * @return The depth, in meters, negative when they do not meet.
     */
    static double penetration(ContactReference a, ContactReference b)
    {
        final double depth;
        if (a.kind == CIRCLE && b.kind == CIRCLE)
        {
            final double dx = b.circle.getX() - a.circle.getX();
            final double dy = b.circle.getY() - a.circle.getY();
            depth = a.circle.getRadius() + b.circle.getRadius() - Math.sqrt(dx * dx + dy * dy);
        }
        else if (a.kind == CIRCLE)
        {
            depth = a.circle.getRadius() - b.signedDistance(a.circle.getX(), a.circle.getY());
        }
        else if (b.kind == CIRCLE)
        {
            depth = b.circle.getRadius() - a.signedDistance(b.circle.getX(), b.circle.getY());
        }
        else
        {
            final double[] difference = minkowski(a.vertices(), b.vertices());
            depth = -polygonDistance(difference, 0.0, 0.0);
        }
        return depth;
    }

    /**
     * Fills a manifold with this shape as {@code A}.
     *
     * @param manifold The manifold.
     * @param b The shape {@code B}.
     * @return The result of the collide method.
     */
    boolean collide(ContactManifold manifold, ContactReference b)
    {
        final boolean met;
        if (kind == CIRCLE)
        {
            met = collideCircle(manifold, b);
        }
        else if (kind == BOX)
        {
            met = collideBox(manifold, b);
        }
        else
        {
            met = collidePolygon(manifold, b);
        }
        return met;
    }

    /**
     * Returns the support of the shape: the largest projection of its points on a direction.
     *
     * @param ux The direction horizontal component, unit.
     * @param uy The direction vertical component, unit.
     * @return The support, in meters.
     */
    double support(double ux, double uy)
    {
        final double result;
        if (kind == CIRCLE)
        {
            result = circle.getX() * ux + circle.getY() * uy + circle.getRadius();
        }
        else
        {
            final double[] vertices = vertices();
            double best = Double.NEGATIVE_INFINITY;
            for (int i = 0; i < vertices.length; i += 2)
            {
                best = Math.max(best, vertices[i] * ux + vertices[i + 1] * uy);
            }
            result = best;
        }
        return result;
    }

    /**
     * Returns the signed distance of a point to the shape: negative inside.
     *
     * @param x The point X, in meters.
     * @param y The point Y, in meters.
     * @return The signed distance, in meters.
     */
    double signedDistance(double x, double y)
    {
        final double result;
        if (kind == CIRCLE)
        {
            final double dx = x - circle.getX();
            final double dy = y - circle.getY();
            result = Math.sqrt(dx * dx + dy * dy) - circle.getRadius();
        }
        else
        {
            result = polygonDistance(vertices(), x, y);
        }
        return result;
    }

    /**
     * Returns the kind.
     *
     * @return The kind.
     */
    int getKind()
    {
        return kind;
    }

    /**
     * Returns the world vertices of a box or a polygon.
     *
     * @return The coordinates, counter-clockwise.
     */
    double[] vertices()
    {
        final double[] result;
        if (kind == BOX)
        {
            result = new double[OrientedBox.VERTICES * 2];
            for (int i = 0; i < OrientedBox.VERTICES; i++)
            {
                result[i * 2] = box.getVertexX(i);
                result[i * 2 + 1] = box.getVertexY(i);
            }
        }
        else
        {
            result = new double[polygon.getVertexCount() * 2];
            for (int i = 0; i < polygon.getVertexCount(); i++)
            {
                result[i * 2] = polygon.getVertexX(i);
                result[i * 2 + 1] = polygon.getVertexY(i);
            }
        }
        return result;
    }

    @Override
    public String toString()
    {
        final String result;
        if (kind == CIRCLE)
        {
            result = circle.toString();
        }
        else if (kind == BOX)
        {
            result = box.toString();
        }
        else
        {
            result = polygon + " " + Arrays.toString(vertices());
        }
        return result;
    }

    /**
     * Fills a manifold with a circle as {@code A}.
     *
     * @param manifold The manifold.
     * @param b The shape {@code B}.
     * @return The result.
     */
    private boolean collideCircle(ContactManifold manifold, ContactReference b)
    {
        final boolean met;
        if (b.kind == CIRCLE)
        {
            met = manifold.collide(circle, b.circle);
        }
        else if (b.kind == BOX)
        {
            met = manifold.collide(circle, b.box);
        }
        else
        {
            met = manifold.collide(circle, b.polygon);
        }
        return met;
    }

    /**
     * Fills a manifold with a box as {@code A}.
     *
     * @param manifold The manifold.
     * @param b The shape {@code B}.
     * @return The result.
     */
    private boolean collideBox(ContactManifold manifold, ContactReference b)
    {
        final boolean met;
        if (b.kind == CIRCLE)
        {
            met = manifold.collide(box, b.circle);
        }
        else if (b.kind == BOX)
        {
            met = manifold.collide(box, b.box);
        }
        else
        {
            met = manifold.collide(box, b.polygon);
        }
        return met;
    }

    /**
     * Fills a manifold with a polygon as {@code A}.
     *
     * @param manifold The manifold.
     * @param b The shape {@code B}.
     * @return The result.
     */
    private boolean collidePolygon(ContactManifold manifold, ContactReference b)
    {
        final boolean met;
        if (b.kind == CIRCLE)
        {
            met = manifold.collide(polygon, b.circle);
        }
        else if (b.kind == BOX)
        {
            met = manifold.collide(polygon, b.box);
        }
        else
        {
            met = manifold.collide(polygon, b.polygon);
        }
        return met;
    }

    /**
     * Returns the signed distance of a point to a convex polygon: negative inside, by every edge segment.
     *
     * @param vertices The polygon, counter-clockwise.
     * @param x The point X.
     * @param y The point Y.
     * @return The signed distance.
     */
    static double polygonDistance(double[] vertices, double x, double y)
    {
        final int count = vertices.length / 2;
        boolean inside = true;
        double nearest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < count; i++)
        {
            final int next = (i + 1) % count;
            final double ax = vertices[i * 2];
            final double ay = vertices[i * 2 + 1];
            final double ex = vertices[next * 2] - ax;
            final double ey = vertices[next * 2 + 1] - ay;
            final double px = x - ax;
            final double py = y - ay;
            if (ex * py - ey * px < 0.0)
            {
                inside = false;
            }
            final double t = Math.max(0.0, Math.min(1.0, (px * ex + py * ey) / (ex * ex + ey * ey)));
            final double dx = px - t * ex;
            final double dy = py - t * ey;
            nearest = Math.min(nearest, Math.sqrt(dx * dx + dy * dy));
        }
        return inside ? -nearest : nearest;
    }

    /**
     * Returns the Minkowski difference of two convex polygons: the convex hull of every difference of their vertices,
     * by the monotone chain.
     *
     * @param a The polygon {@code A}.
     * @param b The polygon {@code B}.
     * @return The hull of {@code A - B}, counter-clockwise.
     */
    private static double[] minkowski(double[] a, double[] b)
    {
        final int countA = a.length / 2;
        final int countB = b.length / 2;
        final double[][] points = new double[countA * countB][];
        for (int i = 0; i < countA; i++)
        {
            for (int j = 0; j < countB; j++)
            {
                points[i * countB + j] = new double[]
                {
                    a[i * 2] - b[j * 2], a[i * 2 + 1] - b[j * 2 + 1]
                };
            }
        }
        Arrays.sort(points, Comparator.<double[]> comparingDouble(p -> p[0]).thenComparingDouble(p -> p[1]));
        final double[][] hull = new double[points.length * 2][];
        int size = 0;
        for (final double[] point : points)
        {
            while (size >= 2 && cross(hull[size - 2], hull[size - 1], point) <= 0.0)
            {
                size--;
            }
            hull[size++] = point;
        }
        final int lower = size + 1;
        for (int i = points.length - 2; i >= 0; i--)
        {
            while (size >= lower && cross(hull[size - 2], hull[size - 1], points[i]) <= 0.0)
            {
                size--;
            }
            hull[size++] = points[i];
        }
        final double[] result = new double[(size - 1) * 2];
        for (int i = 0; i < size - 1; i++)
        {
            result[i * 2] = hull[i][0];
            result[i * 2 + 1] = hull[i][1];
        }
        return result;
    }

    /**
     * Returns the cross product of {@code b - a} and {@code c - a}.
     *
     * @param a The first point.
     * @param b The second point.
     * @param c The third point.
     * @return The cross product, positive for a left turn.
     */
    private static double cross(double[] a, double[] b, double[] c)
    {
        return (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
    }
}
