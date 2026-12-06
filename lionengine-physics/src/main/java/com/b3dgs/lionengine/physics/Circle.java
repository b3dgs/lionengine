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
 * A circle in world coordinates: a center and a radius, in meters (REQ-PHYS-002, ADR-0013, ADR-0210).
 *
 * <p>
 * A plain mutable value like {@link Box}, reused by its owner so that collision paths allocate nothing: the center
 * ({@link #getX()}, {@link #getY()}) in meters, X right and Y up, and the radius ({@link #getRadius()}) in meters,
 * positive or zero. The circle covers the open disc of the points closer to its center than its radius, its edge
 * excluded: two shapes <em>overlap</em> when their interiors share an area, so a circle that only touches another
 * shape does not overlap it, and a circle of radius {@code 0} overlaps only a shape that strictly contains its center.
 * </p>
 *
 * <ul>
 * <li>Circle and circle ({@link #overlaps(double, double, double, double, double, double)}): the distance of the
 * centers is under the sum of the radii, {@code dx * dx + dy * dy < (ra + rb) * (ra + rb)}.</li>
 * <li>Circle and box ({@link #overlaps(double, double, double, Box)}): the center is strictly inside the box, or the
 * distance from the center to the box is under the radius, {@code ex * ex + ey * ey < r * r}, {@code ex} and
 * {@code ey} the distances of the center out of the box on each axis ({@code 0} inside its bounds).</li>
 * </ul>
 *
 * <p>
 * The tests are exact {@code double} arithmetic, the same on every platform. Invariants checked by
 * {@link #set(double, double, double)}: every value is finite and the radius is positive or zero. A new circle is at
 * {@code (0, 0)} with a radius of {@code 0}.
 * </p>
 *
 * <p>
 * Not thread-safe; a circle is owned by one caller at a time. No ECS, tile map or platform type.
 * </p>
 *
 * @since 11.0.0
 */
public final class Circle
{
    /** Message of a {@code null} circle. */
    private static final String NULL_CIRCLE = "Circle is null";
    /** Message of a {@code null} box. */
    private static final String NULL_BOX = "Box is null";
    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";

    /** Center horizontal coordinate, in meters. */
    private double x;
    /** Center vertical coordinate, in meters. */
    private double y;
    /** Radius, in meters. */
    private double radius;

    /**
     * Creates a circle at {@code (0, 0)} with a radius of {@code 0}.
     */
    public Circle()
    {
        super();
    }

    /**
     * Creates a circle.
     *
     * @param x The center horizontal coordinate, in meters, finite.
     * @param y The center vertical coordinate, in meters, finite.
     * @param radius The radius, in meters, positive or zero, finite.
     * @throws IllegalArgumentException If a value is not finite or the radius is negative.
     */
    public Circle(double x, double y, double radius)
    {
        super();
        set(x, y, radius);
    }

    /**
     * Tells whether two circles overlap: whether the distance of their centers is under the sum of their radii.
     *
     * <p>
     * Circles that only touch do not overlap. Allocates nothing; the values are not checked.
     * </p>
     *
     * @param xa The center X of the first circle, in meters.
     * @param ya The center Y of the first circle, in meters.
     * @param radiusA The radius of the first circle, in meters, positive or zero.
     * @param xb The center X of the second circle, in meters.
     * @param yb The center Y of the second circle, in meters.
     * @param radiusB The radius of the second circle, in meters, positive or zero.
     * @return {@code true} if the circles overlap.
     */
    public static boolean overlaps(double xa, double ya, double radiusA, double xb, double yb, double radiusB)
    {
        final double dx = xb - xa;
        final double dy = yb - ya;
        final double sum = radiusA + radiusB;
        return dx * dx + dy * dy < sum * sum;
    }

    /**
     * Tells whether a circle overlaps a box: whether its center is strictly inside the box or nearer to the box than
     * its radius.
     *
     * <p>
     * A circle that only touches the box by an edge or a corner does not overlap it. Allocates nothing; the values are
     * not checked.
     * </p>
     *
     * @param x The center X of the circle, in meters.
     * @param y The center Y of the circle, in meters.
     * @param radius The radius of the circle, in meters, positive or zero.
     * @param box The box.
     * @return {@code true} if the circle overlaps the box.
     * @throws IllegalArgumentException If the box is {@code null}.
     */
    public static boolean overlaps(double x, double y, double radius, Box box)
    {
        if (box == null)
        {
            throw new IllegalArgumentException(NULL_BOX);
        }
        final double minX = box.getMinX();
        final double maxX = box.getMaxX();
        final double minY = box.getMinY();
        final double maxY = box.getMaxY();
        final boolean inside = Box.overlaps(x, x, minX, maxX) && Box.overlaps(y, y, minY, maxY);
        final double ex = Math.max(Math.max(minX - x, x - maxX), 0.0);
        final double ey = Math.max(Math.max(minY - y, y - maxY), 0.0);
        return inside || ex * ex + ey * ey < radius * radius;
    }

    /**
     * Sets the circle.
     *
     * @param x The center horizontal coordinate, in meters, finite.
     * @param y The center vertical coordinate, in meters, finite.
     * @param radius The radius, in meters, positive or zero, finite.
     * @throws IllegalArgumentException If a value is not finite or the radius is negative; the circle is left
     *             unchanged.
     */
    public void set(double x, double y, double radius)
    {
        if (!Double.isFinite(x) || !Double.isFinite(y))
        {
            throw new IllegalArgumentException("Circle center is not finite: " + x + SEPARATOR + y);
        }
        if (radius < 0.0 || radius >= Double.POSITIVE_INFINITY || Double.isNaN(radius))
        {
            throw new IllegalArgumentException("Circle radius is negative or not finite: " + radius);
        }
        this.x = x;
        this.y = y;
        this.radius = radius;
    }

    /**
     * Copies another circle.
     *
     * @param other The circle copied.
     * @throws IllegalArgumentException If the circle is {@code null}.
     */
    public void set(Circle other)
    {
        if (other == null)
        {
            throw new IllegalArgumentException(NULL_CIRCLE);
        }
        x = other.x;
        y = other.y;
        radius = other.radius;
    }

    /**
     * Tells whether this circle overlaps another one (circles that only touch do not count).
     *
     * @param other The other circle.
     * @return {@code true} if the circles overlap.
     * @throws IllegalArgumentException If the circle is {@code null}.
     */
    public boolean overlaps(Circle other)
    {
        if (other == null)
        {
            throw new IllegalArgumentException(NULL_CIRCLE);
        }
        return overlaps(x, y, radius, other.x, other.y, other.radius);
    }

    /**
     * Tells whether this circle overlaps a box (touching by an edge or a corner does not count).
     *
     * @param box The box.
     * @return {@code true} if the circle overlaps the box.
     * @throws IllegalArgumentException If the box is {@code null}.
     */
    public boolean overlaps(Box box)
    {
        return overlaps(x, y, radius, box);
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
     * Returns the radius.
     *
     * @return The radius, in meters, positive or zero.
     */
    public double getRadius()
    {
        return radius;
    }

    /**
     * Returns the left bound of the bounding box.
     *
     * @return {@code x - radius}, in meters.
     */
    public double getMinX()
    {
        return x - radius;
    }

    /**
     * Returns the right bound of the bounding box.
     *
     * @return {@code x + radius}, in meters.
     */
    public double getMaxX()
    {
        return x + radius;
    }

    /**
     * Returns the bottom bound of the bounding box.
     *
     * @return {@code y - radius}, in meters.
     */
    public double getMinY()
    {
        return y - radius;
    }

    /**
     * Returns the top bound of the bounding box.
     *
     * @return {@code y + radius}, in meters.
     */
    public double getMaxY()
    {
        return y + radius;
    }

    /**
     * Describes the circle.
     *
     * @return The center and the radius.
     */
    @Override
    public String toString()
    {
        return "Circle[x=" + x + SEPARATOR + "y=" + y + SEPARATOR + "radius=" + radius + "]";
    }
}
