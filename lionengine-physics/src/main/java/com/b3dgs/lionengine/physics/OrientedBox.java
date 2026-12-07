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
 * ADR-0013, ADR-0014, ADR-0016, ADR-0221, ADR-0224, ADR-0225).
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
public final class OrientedBox extends ConvexShape
{
    /** Vertex count of a box. */
    public static final int VERTICES = 4;

    /** Half width, in meters. */
    private double halfWidth;
    /** Half height, in meters. */
    private double halfHeight;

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
        getHull().setBox(halfWidth, halfHeight);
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
            throw new IllegalArgumentException("Oriented box is null");
        }
        halfWidth = other.halfWidth;
        halfHeight = other.halfHeight;
        copy(other);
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
     * Describes the box.
     *
     * @return The center, the half extents and the angle.
     */
    @Override
    public String toString()
    {
        return "OrientedBox[x="
               + getX()
               + SEPARATOR
               + "y="
               + getY()
               + SEPARATOR
               + "halfWidth="
               + halfWidth
               + SEPARATOR
               + "halfHeight="
               + halfHeight
               + SEPARATOR
               + "angle="
               + getAngle()
               + "]";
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
