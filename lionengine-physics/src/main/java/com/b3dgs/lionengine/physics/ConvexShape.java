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
 * A convex shape placed in world coordinates by a pose: an {@link OrientedBox} or a {@link ConvexPolygon}
 * (REQ-PHYS-003, ADR-0013, ADR-0014, ADR-0016, ADR-0221, ADR-0224, ADR-0227).
 *
 * <p>
 * The common type of the two shapes, so that a contact manifold, a rigid body or a broad phase takes either one: the
 * pose ({@link #getX()}, {@link #getY()}, {@link #getAngle()}) places the local vertices in the world, each vertex
 * turned about the local origin by the angle, in degrees counter-clockwise from {@code +X}, then moved by the position,
 * in meters, X right and Y up; the local origin of a box is its center. The angle is kept as given, any finite value
 * (ADR-0016). The world vertices ({@link #getVertexX(int)}, {@link #getVertexY(int)}) are in counter-clockwise order;
 * the bounds {@link #getMinX()} to {@link #getMaxY()} are those of the axis-aligned box around them, for a broad phase.
 * They are computed when the shape is set or moved ({@link #setPose(double, double, double)}), with the cosine and the
 * sine of {@link com.b3dgs.lionengine.Angles}, so they have the same bits on every platform (ADR-0476).
 * </p>
 *
 * <p>
 * Only the two shapes of this package extend it (its constructor is package-private). Not thread-safe; a shape is owned
 * by one caller at a time. No ECS, tile map or platform type.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class ConvexShape
{
    /** Separator of two values in a message. */
    static final String SEPARATOR = ", ";

    /** Vertices and normals. */
    private final Hull hull = new Hull();
    /** Position horizontal coordinate, in meters. */
    private double x;
    /** Position vertical coordinate, in meters. */
    private double y;
    /** Angle, in degrees. */
    private double angle;

    /**
     * Creates a shape with no vertex at {@code (0, 0)} with an angle of {@code 0}; the subclass sets its vertices.
     */
    ConvexShape()
    {
        super();
    }

    /**
     * Moves the shape, keeping its local vertices.
     *
     * @param x The position of the local origin (the center of a box), horizontal, in meters, finite.
     * @param y The position of the local origin (the center of a box), vertical, in meters, finite.
     * @param angle The angle, in degrees, counter-clockwise from {@code +X}, finite.
     * @throws IllegalArgumentException If a value is not finite; the shape is left unchanged.
     */
    public final void setPose(double x, double y, double angle)
    {
        checkPose(x, y, angle);
        place(x, y, angle);
    }

    /**
     * Returns the position horizontal coordinate.
     *
     * @return The world X of the local origin (the center of a box), in meters.
     */
    public final double getX()
    {
        return x;
    }

    /**
     * Returns the position vertical coordinate.
     *
     * @return The world Y of the local origin (the center of a box), in meters, Y up.
     */
    public final double getY()
    {
        return y;
    }

    /**
     * Returns the angle, as given.
     *
     * @return The angle, in degrees, counter-clockwise from {@code +X}.
     */
    public final double getAngle()
    {
        return angle;
    }

    /**
     * Returns the vertex count.
     *
     * @return The vertex count, {@code 4} for a box, from {@code 3} to {@code 8} for a polygon.
     */
    public final int getVertexCount()
    {
        return hull.getCount();
    }

    /**
     * Returns the world horizontal coordinate of a vertex.
     *
     * @param index The vertex index, counter-clockwise: for a box from {@code 0}, the corner at
     *            {@code (-halfWidth, -halfHeight)} along its axes; for a polygon in the order of its local vertices.
     * @return The vertex X, in meters.
     * @throws IllegalArgumentException If the index is outside {@code [0, getVertexCount())}.
     */
    public final double getVertexX(int index)
    {
        return hull.getVertexX(index);
    }

    /**
     * Returns the world vertical coordinate of a vertex.
     *
     * @param index The vertex index, counter-clockwise: for a box from {@code 0}, the corner at
     *            {@code (-halfWidth, -halfHeight)} along its axes; for a polygon in the order of its local vertices.
     * @return The vertex Y, in meters.
     * @throws IllegalArgumentException If the index is outside {@code [0, getVertexCount())}.
     */
    public final double getVertexY(int index)
    {
        return hull.getVertexY(index);
    }

    /**
     * Returns the left bound of the bounding box.
     *
     * @return The smallest vertex X, in meters.
     */
    public final double getMinX()
    {
        return hull.getMinX();
    }

    /**
     * Returns the right bound of the bounding box.
     *
     * @return The largest vertex X, in meters.
     */
    public final double getMaxX()
    {
        return hull.getMaxX();
    }

    /**
     * Returns the bottom bound of the bounding box.
     *
     * @return The smallest vertex Y, in meters.
     */
    public final double getMinY()
    {
        return hull.getMinY();
    }

    /**
     * Returns the top bound of the bounding box.
     *
     * @return The largest vertex Y, in meters.
     */
    public final double getMaxY()
    {
        return hull.getMaxY();
    }

    /**
     * Returns the vertices and normals.
     *
     * @return The hull, owned by this shape.
     */
    final Hull getHull()
    {
        return hull;
    }

    /**
     * Copies the pose and the hull of another shape.
     *
     * @param other The shape copied, not {@code null}.
     */
    final void copy(ConvexShape other)
    {
        x = other.x;
        y = other.y;
        angle = other.angle;
        hull.set(other.hull);
    }

    /**
     * Places the shape, its values checked.
     *
     * @param x The position horizontal coordinate, in meters.
     * @param y The position vertical coordinate, in meters.
     * @param angle The angle, in degrees.
     */
    final void place(double x, double y, double angle)
    {
        this.x = x;
        this.y = y;
        this.angle = angle;
        hull.place(x, y, angle);
    }

    /**
     * Checks a pose.
     *
     * @param x The horizontal coordinate.
     * @param y The vertical coordinate.
     * @param angle The angle.
     * @throws IllegalArgumentException If a value is not finite.
     */
    static void checkPose(double x, double y, double angle)
    {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(angle))
        {
            throw new IllegalArgumentException("Pose is not finite: " + x + SEPARATOR + y + SEPARATOR + angle);
        }
    }

    /**
     * Describes the shape, its pose and its dimensions.
     *
     * @return The description.
     */
    @Override
    public abstract String toString();
}
