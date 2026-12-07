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
 * A box turned by an angle in world coordinates: a center, a half width, a half height and an angle (REQ-PHYS-003,
 * ADR-0013, ADR-0014, ADR-0016, ADR-0221, ADR-0222).
 *
 * <p>
 * A plain mutable value like {@link Box}, reused by its owner so that collision paths allocate nothing: the center
 * ({@link #getX()}, {@link #getY()}) in meters, X right and Y up; the half extents ({@link #getHalfWidth()},
 * {@link #getHalfHeight()}) in meters, positive, along the axes of the box; the angle ({@link #getAngle()}) in degrees,
 * counter-clockwise from {@code +X}, kept as given (any finite value; {@code 90} and {@code 450} place the box the same
 * way, and normalizing it is the caller's choice, ADR-0016). The box covers the closed area of the points whose
 * coordinates along its axes are within its half extents.
 * </p>
 *
 * <p>
 * Its four vertices ({@link #getVertexX(int)}, {@link #getVertexY(int)}) are in counter-clockwise order from the corner
 * at {@code (-halfWidth, -halfHeight)} along its axes; the bounds {@link #getMinX()} to {@link #getMaxY()} are those of
 * the axis-aligned box around it, for a broad phase. The vertices are computed when the box is set, with
 * {@link Math#cos(double)} and {@link Math#sin(double)}: a box at {@code 90} degrees is turned within the last bits of
 * a {@code double}, not exactly. The mass properties are given by {@link MassData}, the contacts by
 * {@link ContactManifold}.
 * </p>
 *
 * <p>
 * Not thread-safe; a box is owned by one caller at a time. No ECS, tile map or platform type.
 * </p>
 *
 * @since 11.0.0
 */
public final class OrientedBox
{
    /** Vertex count of a box. */
    public static final int VERTICES = 4;

    /** Message of a {@code null} box. */
    private static final String NULL_BOX = "Oriented box is null";
    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";

    /** Vertices and normals. */
    private final Hull hull = new Hull();
    /** Center horizontal coordinate, in meters. */
    private double x;
    /** Center vertical coordinate, in meters. */
    private double y;
    /** Half width, in meters. */
    private double halfWidth;
    /** Half height, in meters. */
    private double halfHeight;
    /** Angle, in degrees. */
    private double angle;

    /**
     * Creates a box.
     *
     * @param x The center horizontal coordinate, in meters, finite.
     * @param y The center vertical coordinate, in meters, finite.
     * @param halfWidth The half width, in meters, positive and finite.
     * @param halfHeight The half height, in meters, positive and finite.
     * @param angle The angle, in degrees, counter-clockwise from {@code +X}, finite.
     * @throws IllegalArgumentException If a value is not finite or a half extent is not positive.
     */
    public OrientedBox(double x, double y, double halfWidth, double halfHeight, double angle)
    {
        super();
        set(x, y, halfWidth, halfHeight, angle);
    }

    /**
     * Sets the box.
     *
     * @param x The center horizontal coordinate, in meters, finite.
     * @param y The center vertical coordinate, in meters, finite.
     * @param halfWidth The half width, in meters, positive and finite.
     * @param halfHeight The half height, in meters, positive and finite.
     * @param angle The angle, in degrees, counter-clockwise from {@code +X}, finite.
     * @throws IllegalArgumentException If a value is not finite or a half extent is not positive; the box is left
     *             unchanged.
     */
    public void set(double x, double y, double halfWidth, double halfHeight, double angle)
    {
        checkPose(x, y, angle);
        if (!isExtent(halfWidth) || !isExtent(halfHeight))
        {
            throw new IllegalArgumentException("Oriented box half extents are not positive and finite: "
                                               + halfWidth
                                               + SEPARATOR
                                               + halfHeight);
        }
        this.halfWidth = halfWidth;
        this.halfHeight = halfHeight;
        hull.setBox(halfWidth, halfHeight);
        place(x, y, angle);
    }

    /**
     * Moves the box, keeping its half extents.
     *
     * @param x The center horizontal coordinate, in meters, finite.
     * @param y The center vertical coordinate, in meters, finite.
     * @param angle The angle, in degrees, counter-clockwise from {@code +X}, finite.
     * @throws IllegalArgumentException If a value is not finite; the box is left unchanged.
     */
    public void setPose(double x, double y, double angle)
    {
        checkPose(x, y, angle);
        place(x, y, angle);
    }

    /**
     * Copies another box.
     *
     * @param other The box copied.
     * @throws IllegalArgumentException If the box is {@code null}.
     */
    public void set(OrientedBox other)
    {
        if (other == null)
        {
            throw new IllegalArgumentException(NULL_BOX);
        }
        x = other.x;
        y = other.y;
        halfWidth = other.halfWidth;
        halfHeight = other.halfHeight;
        angle = other.angle;
        hull.set(other.hull);
    }

    /**
     * Returns the center horizontal coordinate.
     *
     * @return The center X, in meters.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the center vertical coordinate.
     *
     * @return The center Y, in meters, Y up.
     */
    public double getY()
    {
        return y;
    }

    /**
     * Returns the half width, along the first axis of the box.
     *
     * @return The half width, in meters, positive.
     */
    public double getHalfWidth()
    {
        return halfWidth;
    }

    /**
     * Returns the half height, along the second axis of the box.
     *
     * @return The half height, in meters, positive.
     */
    public double getHalfHeight()
    {
        return halfHeight;
    }

    /**
     * Returns the angle, as given.
     *
     * @return The angle, in degrees, counter-clockwise from {@code +X}.
     */
    public double getAngle()
    {
        return angle;
    }

    /**
     * Returns the horizontal coordinate of a vertex.
     *
     * @param index The vertex index, from {@code 0} (the corner at {@code (-halfWidth, -halfHeight)}) to {@code 3},
     *            counter-clockwise.
     * @return The vertex X, in meters.
     * @throws IllegalArgumentException If the index is outside {@code [0, 4)}.
     */
    public double getVertexX(int index)
    {
        checkVertex(index);
        return hull.x[index];
    }

    /**
     * Returns the vertical coordinate of a vertex.
     *
     * @param index The vertex index, from {@code 0} (the corner at {@code (-halfWidth, -halfHeight)}) to {@code 3},
     *            counter-clockwise.
     * @return The vertex Y, in meters.
     * @throws IllegalArgumentException If the index is outside {@code [0, 4)}.
     */
    public double getVertexY(int index)
    {
        checkVertex(index);
        return hull.y[index];
    }

    /**
     * Returns the left bound of the bounding box.
     *
     * @return The smallest vertex X, in meters.
     */
    public double getMinX()
    {
        return hull.getMinX();
    }

    /**
     * Returns the right bound of the bounding box.
     *
     * @return The largest vertex X, in meters.
     */
    public double getMaxX()
    {
        return hull.getMaxX();
    }

    /**
     * Returns the bottom bound of the bounding box.
     *
     * @return The smallest vertex Y, in meters.
     */
    public double getMinY()
    {
        return hull.getMinY();
    }

    /**
     * Returns the top bound of the bounding box.
     *
     * @return The largest vertex Y, in meters.
     */
    public double getMaxY()
    {
        return hull.getMaxY();
    }

    /**
     * Describes the box.
     *
     * @return The center, the half extents and the angle.
     */
    @Override
    public String toString()
    {
        return "OrientedBox[x="
               + x
               + SEPARATOR
               + "y="
               + y
               + SEPARATOR
               + "halfWidth="
               + halfWidth
               + SEPARATOR
               + "halfHeight="
               + halfHeight
               + SEPARATOR
               + "angle="
               + angle
               + "]";
    }

    /**
     * Returns the vertices and normals.
     *
     * @return The hull, owned by this box.
     */
    Hull getHull()
    {
        return hull;
    }

    /**
     * Places the box, its values checked.
     *
     * @param x The center horizontal coordinate, in meters.
     * @param y The center vertical coordinate, in meters.
     * @param angle The angle, in degrees.
     */
    private void place(double x, double y, double angle)
    {
        this.x = x;
        this.y = y;
        this.angle = angle;
        final double radians = Math.toRadians(angle);
        hull.place(x, y, Math.cos(radians), Math.sin(radians));
    }

    /**
     * Checks a vertex index.
     *
     * @param index The index.
     * @throws IllegalArgumentException If the index is outside {@code [0, 4)}.
     */
    private static void checkVertex(int index)
    {
        if (index < 0 || index >= VERTICES)
        {
            throw new IllegalArgumentException("Vertex outside [0, " + VERTICES + "): " + index);
        }
    }

    /**
     * Checks a pose.
     *
     * @param x The center horizontal coordinate.
     * @param y The center vertical coordinate.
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
     * Tells whether a half extent is positive and finite.
     *
     * @param value The value.
     * @return {@code true} if it is positive and finite.
     */
    private static boolean isExtent(double value)
    {
        return value > 0.0 && value < Double.POSITIVE_INFINITY;
    }
}
