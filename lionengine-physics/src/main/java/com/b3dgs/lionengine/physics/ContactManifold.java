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
 * The contact of two shapes: a unit normal and at most two points with their depths and feature keys (REQ-PHYS-003,
 * ADR-0221, ADR-0224).
 *
 * <p>
 * A plain mutable value, reused by its owner, filled by the {@code collide} methods for every pair of {@link Circle},
 * {@link OrientedBox} and {@link ConvexPolygon}, the first argument called {@code A} and the second {@code B}:
 * </p>
 * <ul>
 * <li>the count ({@link #getCount()}): {@code 0} when the shapes do not meet, otherwise {@code 1} (a circle in the
 * pair) or {@code 1} to {@link #MAX_POINTS} (two boxes or polygons, by clipping);</li>
 * <li>the normal ({@link #getNormalX()}, {@link #getNormalY()}): the unit vector from {@code A} toward {@code B}
 * along which {@code B} leaves {@code A} by the shortest move: exactly for a pair with a circle; for two boxes or
 * polygons, the normal of an edge of one of them, found by the separating axes of both, whose move is at most
 * {@link #FACE_TOLERANCE} longer than the shortest one;</li>
 * <li>each point ({@link #getPointX(int)}, {@link #getPointY(int)}), in meters: the middle of the two surfaces there,
 * so that the point minus half the depth along the normal is on the surface of {@code B} inside {@code A}, and the
 * point plus half the depth along the normal is on the surface of {@code A};</li>
 * <li>each depth ({@link #getDepth(int)}), in meters, positive or zero: how far the shapes overlap at that point along
 * the normal; the deepest point of two boxes or polygons can be shallower than their overlap along the normal, by at
 * most {@link #FACE_TOLERANCE}, when the clipping cuts the deepest vertex off the reference edge;</li>
 * <li>each feature key ({@link #getFeature(int)}): an opaque {@code int} naming the edges and vertices that made the
 * point, the same while the same features touch, so that a solver keeps the impulses of a contact from one step to the
 * next; two points of one manifold have different keys.</li>
 * </ul>
 *
 * <p>
 * Shapes meet when their closed areas share a point: touching shapes give a contact of depth {@code 0}, unlike the
 * strict overlap of {@link Box} and {@link Circle} used by detection, so that a body resting on another keeps its
 * contact. Two circles meet when the distance of their centers is at most the sum of their radii, their normal along
 * the line of their centers, {@code (0, 1)} for equal centers; a circle and a box or a polygon by the closest point of
 * the shape to the center, or the edge of least penetration when the center is inside. Swapping the circle and the
 * other shape of a pair negates the normal and keeps the point, the depth and the key. Every choice is made in a
 * fixed order (edges by index, the first one on a tie), so the same shapes give the same manifold on one machine. Two
 * boxes or polygons whose edges of least penetration differ by less than {@link #FACE_TOLERANCE} take the edge of
 * {@code A}, so that the reference edge of a resting pair does not switch from step to step.
 * </p>
 *
 * <p>
 * Filling a manifold allocates nothing. A new manifold has no point. Not thread-safe; a manifold is owned by one
 * caller at a time. No ECS, tile map or platform type.
 * </p>
 *
 * @since 11.0.0
 */
public final class ContactManifold
{
    /** Most points of a manifold. */
    public static final int MAX_POINTS = 2;
    /** Margin by which the edge of {@code B} must penetrate less to be preferred to that of {@code A}, in meters. */
    public static final double FACE_TOLERANCE = 0.0005;

    /** Message of a {@code null} shape. */
    private static final String NULL_SHAPE = "Shape is null";

    /** Point horizontal coordinates, in meters. */
    private final double[] pointX = new double[MAX_POINTS];
    /** Point vertical coordinates, in meters. */
    private final double[] pointY = new double[MAX_POINTS];
    /** Depths, in meters. */
    private final double[] depth = new double[MAX_POINTS];
    /** Feature keys. */
    private final int[] feature = new int[MAX_POINTS];
    /** Separating axes and clipping of boxes and polygons. */
    private final HullCollider collider = new HullCollider();
    /** Point count. */
    private int count;
    /** Normal horizontal component. */
    private double normalX;
    /** Normal vertical component. */
    private double normalY;

    /**
     * Creates a manifold with no point.
     */
    public ContactManifold()
    {
        super();
    }

    /**
     * Fills the manifold of two circles.
     *
     * @param a The first circle, not kept.
     * @param b The second circle, not kept.
     * @return {@code true} if the circles meet.
     * @throws IllegalArgumentException If a circle is {@code null}; the manifold is left unchanged.
     */
    public boolean collide(Circle a, Circle b)
    {
        check(a, b);
        clear();
        HullCollider.circles(a.getX(), a.getY(), a.getRadius(), b.getX(), b.getY(), b.getRadius(), this);
        return count > 0;
    }

    /**
     * Fills the manifold of a circle and a box.
     *
     * @param a The circle, not kept.
     * @param b The box, not kept.
     * @return {@code true} if the shapes meet.
     * @throws IllegalArgumentException If a shape is {@code null}; the manifold is left unchanged.
     */
    public boolean collide(Circle a, OrientedBox b)
    {
        check(a, b);
        return circleHull(a, b.getHull());
    }

    /**
     * Fills the manifold of a circle and a polygon.
     *
     * @param a The circle, not kept.
     * @param b The polygon, not kept.
     * @return {@code true} if the shapes meet.
     * @throws IllegalArgumentException If a shape is {@code null}; the manifold is left unchanged.
     */
    public boolean collide(Circle a, ConvexPolygon b)
    {
        check(a, b);
        return circleHull(a, b.getHull());
    }

    /**
     * Fills the manifold of a box and a circle.
     *
     * @param a The box, not kept.
     * @param b The circle, not kept.
     * @return {@code true} if the shapes meet.
     * @throws IllegalArgumentException If a shape is {@code null}; the manifold is left unchanged.
     */
    public boolean collide(OrientedBox a, Circle b)
    {
        check(a, b);
        return hullCircle(a.getHull(), b);
    }

    /**
     * Fills the manifold of two boxes.
     *
     * @param a The first box, not kept.
     * @param b The second box, not kept.
     * @return {@code true} if the boxes meet.
     * @throws IllegalArgumentException If a box is {@code null}; the manifold is left unchanged.
     */
    public boolean collide(OrientedBox a, OrientedBox b)
    {
        check(a, b);
        return hulls(a.getHull(), b.getHull());
    }

    /**
     * Fills the manifold of a box and a polygon.
     *
     * @param a The box, not kept.
     * @param b The polygon, not kept.
     * @return {@code true} if the shapes meet.
     * @throws IllegalArgumentException If a shape is {@code null}; the manifold is left unchanged.
     */
    public boolean collide(OrientedBox a, ConvexPolygon b)
    {
        check(a, b);
        return hulls(a.getHull(), b.getHull());
    }

    /**
     * Fills the manifold of a polygon and a circle.
     *
     * @param a The polygon, not kept.
     * @param b The circle, not kept.
     * @return {@code true} if the shapes meet.
     * @throws IllegalArgumentException If a shape is {@code null}; the manifold is left unchanged.
     */
    public boolean collide(ConvexPolygon a, Circle b)
    {
        check(a, b);
        return hullCircle(a.getHull(), b);
    }

    /**
     * Fills the manifold of a polygon and a box.
     *
     * @param a The polygon, not kept.
     * @param b The box, not kept.
     * @return {@code true} if the shapes meet.
     * @throws IllegalArgumentException If a shape is {@code null}; the manifold is left unchanged.
     */
    public boolean collide(ConvexPolygon a, OrientedBox b)
    {
        check(a, b);
        return hulls(a.getHull(), b.getHull());
    }

    /**
     * Fills the manifold of two polygons.
     *
     * @param a The first polygon, not kept.
     * @param b The second polygon, not kept.
     * @return {@code true} if the polygons meet.
     * @throws IllegalArgumentException If a polygon is {@code null}; the manifold is left unchanged.
     */
    public boolean collide(ConvexPolygon a, ConvexPolygon b)
    {
        check(a, b);
        return hulls(a.getHull(), b.getHull());
    }

    /**
     * Removes every point and sets the normal to {@code (0, 0)}.
     */
    public void clear()
    {
        count = 0;
        normalX = 0.0;
        normalY = 0.0;
    }

    /**
     * Returns the point count.
     *
     * @return The point count, from {@code 0} (the shapes do not meet) to {@link #MAX_POINTS}.
     */
    public int getCount()
    {
        return count;
    }

    /**
     * Returns the normal horizontal component.
     *
     * @return The horizontal component of the unit normal from {@code A} toward {@code B}, {@code 0} without point.
     */
    public double getNormalX()
    {
        return normalX;
    }

    /**
     * Returns the normal vertical component.
     *
     * @return The vertical component of the unit normal from {@code A} toward {@code B}, {@code 0} without point.
     */
    public double getNormalY()
    {
        return normalY;
    }

    /**
     * Returns the horizontal coordinate of a point.
     *
     * @param index The point index.
     * @return The point X, in meters: the middle of the two surfaces.
     * @throws IllegalArgumentException If the index is outside {@code [0, getCount())}.
     */
    public double getPointX(int index)
    {
        checkPoint(index);
        return pointX[index];
    }

    /**
     * Returns the vertical coordinate of a point.
     *
     * @param index The point index.
     * @return The point Y, in meters: the middle of the two surfaces.
     * @throws IllegalArgumentException If the index is outside {@code [0, getCount())}.
     */
    public double getPointY(int index)
    {
        checkPoint(index);
        return pointY[index];
    }

    /**
     * Returns the depth of a point.
     *
     * @param index The point index.
     * @return The depth along the normal, in meters, positive or zero.
     * @throws IllegalArgumentException If the index is outside {@code [0, getCount())}.
     */
    public double getDepth(int index)
    {
        checkPoint(index);
        return depth[index];
    }

    /**
     * Returns the feature key of a point.
     *
     * @param index The point index.
     * @return The opaque key of the features that made the point, the same while they touch.
     * @throws IllegalArgumentException If the index is outside {@code [0, getCount())}.
     */
    public int getFeature(int index)
    {
        checkPoint(index);
        return feature[index];
    }

    /**
     * Describes the manifold.
     *
     * @return The normal and the points.
     */
    @Override
    public String toString()
    {
        final StringBuilder builder = new StringBuilder("ContactManifold[normal=").append(normalX)
                                                                                  .append(", ")
                                                                                  .append(normalY);
        for (int i = 0; i < count; i++)
        {
            builder.append(" | point=")
                   .append(pointX[i])
                   .append(' ')
                   .append(pointY[i])
                   .append(" depth=")
                   .append(depth[i])
                   .append(" feature=")
                   .append(feature[i]);
        }
        return builder.append(']').toString();
    }

    /**
     * Sets the normal, before the points.
     *
     * @param x The normal horizontal component, unit vector from {@code A} toward {@code B}.
     * @param y The normal vertical component.
     */
    void setNormal(double x, double y)
    {
        normalX = x;
        normalY = y;
    }

    /**
     * Adds a point, the count under {@link #MAX_POINTS}.
     *
     * @param x The point horizontal coordinate, in meters.
     * @param y The point vertical coordinate, in meters.
     * @param pointDepth The depth, in meters, positive or zero.
     * @param key The feature key.
     */
    void addPoint(double x, double y, double pointDepth, int key)
    {
        pointX[count] = x;
        pointY[count] = y;
        depth[count] = pointDepth;
        feature[count] = key;
        count++;
    }

    /**
     * Fills the manifold of a circle and a hull: the hull as {@code A}, then the normal negated.
     *
     * @param a The circle.
     * @param b The hull.
     * @return {@code true} if the shapes meet.
     */
    private boolean circleHull(Circle a, Hull b)
    {
        clear();
        HullCollider.circle(b, a.getX(), a.getY(), a.getRadius(), this);
        normalX = -normalX;
        normalY = -normalY;
        return count > 0;
    }

    /**
     * Fills the manifold of a hull and a circle.
     *
     * @param a The hull.
     * @param b The circle.
     * @return {@code true} if the shapes meet.
     */
    private boolean hullCircle(Hull a, Circle b)
    {
        clear();
        HullCollider.circle(a, b.getX(), b.getY(), b.getRadius(), this);
        return count > 0;
    }

    /**
     * Fills the manifold of two hulls.
     *
     * @param a The first hull.
     * @param b The second hull.
     * @return {@code true} if the hulls meet.
     */
    private boolean hulls(Hull a, Hull b)
    {
        clear();
        collider.collide(a, b, this);
        return count > 0;
    }

    /**
     * Checks a point index.
     *
     * @param index The index.
     * @throws IllegalArgumentException If the index is outside {@code [0, count)}.
     */
    private void checkPoint(int index)
    {
        if (index < 0 || index >= count)
        {
            throw new IllegalArgumentException("Point outside [0, " + count + "): " + index);
        }
    }

    /**
     * Checks the shapes of a pair.
     *
     * @param a The first shape.
     * @param b The second shape.
     * @throws IllegalArgumentException If a shape is {@code null}.
     */
    private static void check(Object a, Object b)
    {
        if (a == null || b == null)
        {
            throw new IllegalArgumentException(NULL_SHAPE);
        }
    }
}
