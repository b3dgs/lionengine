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
 * The mass, the center of mass and the moment of inertia of a shape of uniform area density (REQ-PHYS-003, ADR-0221,
 * ADR-0224).
 *
 * <p>
 * A plain mutable value, reused by its owner, written by {@link #compute(Circle, double)},
 * {@link #compute(OrientedBox, double)} and {@link #compute(ConvexPolygon, double)} from a shape and a density in
 * kilograms per square meter (an area density of a 2D world):
 * </p>
 * <ul>
 * <li>the mass ({@link #getMass()}), in kilograms: the area times the density;</li>
 * <li>the center of mass ({@link #getCenterX()}, {@link #getCenterY()}), in meters, in world coordinates: the center
 * of a circle or a box, the centroid of a polygon placed by its pose;</li>
 * <li>the moment of inertia ({@link #getInertia()}), in kilogram square meters, about the axis through the center of
 * mass, perpendicular to the plane; it does not depend on the angle of the shape.</li>
 * </ul>
 *
 * <p>
 * Closed forms: a circle of radius {@code r} has the mass {@code m = density * PI * r * r} and the inertia
 * {@code m * r * r / 2}; a box of full size {@code w} by {@code h} has {@code m = density * w * h} and
 * {@code m * (w * w + h * h) / 12}; a polygon sums the triangles of a fan from its first vertex. A density of
 * {@code 0} gives a mass and an inertia of {@code 0}. A new value is all {@code 0}. Allocates nothing. Not thread-safe;
 * owned by one caller at a time.
 * </p>
 *
 * @since 11.0.0
 */
public final class MassData
{
    /** Divisor of the inertia of a rectangle. */
    private static final double RECTANGLE_INERTIA = 12.0;
    /** Divisor of a centroid of a triangle. */
    private static final double TRIANGLE = 3.0;
    /** Factor of the inertia of a triangle of the fan, {@code 1 / 12}. */
    private static final double TRIANGLE_INERTIA = 1.0 / 12.0;
    /** Half of a value. */
    private static final double HALF = 0.5;

    /** Mass, in kilograms. */
    private double mass;
    /** Center of mass horizontal coordinate, in meters. */
    private double centerX;
    /** Center of mass vertical coordinate, in meters. */
    private double centerY;
    /** Moment of inertia about the center of mass, in kilogram square meters. */
    private double inertia;

    /**
     * Creates mass properties all {@code 0}.
     */
    public MassData()
    {
        super();
    }

    /**
     * Computes the mass properties of a circle.
     *
     * @param circle The circle, not kept.
     * @param density The area density, in kilograms per square meter, positive or zero, finite.
     * @throws IllegalArgumentException If the circle is {@code null} or the density is negative or not finite; the
     *             values are left unchanged.
     */
    public void compute(Circle circle, double density)
    {
        checkDensity(circle, density);
        final double radius = circle.getRadius();
        final double squared = radius * radius;
        mass = density * Math.PI * squared;
        centerX = circle.getX();
        centerY = circle.getY();
        inertia = mass * squared * HALF;
    }

    /**
     * Computes the mass properties of an oriented box.
     *
     * @param box The box, not kept.
     * @param density The area density, in kilograms per square meter, positive or zero, finite.
     * @throws IllegalArgumentException If the box is {@code null} or the density is negative or not finite; the values
     *             are left unchanged.
     */
    public void compute(OrientedBox box, double density)
    {
        checkDensity(box, density);
        final double width = box.getHalfWidth() * 2.0;
        final double height = box.getHalfHeight() * 2.0;
        mass = density * width * height;
        centerX = box.getX();
        centerY = box.getY();
        inertia = mass * (width * width + height * height) / RECTANGLE_INERTIA;
    }

    /**
     * Computes the mass properties of a convex polygon, at its pose.
     *
     * @param polygon The polygon, not kept.
     * @param density The area density, in kilograms per square meter, positive or zero, finite.
     * @throws IllegalArgumentException If the polygon is {@code null} or the density is negative or not finite; the
     *             values are left unchanged.
     */
    public void compute(ConvexPolygon polygon, double density)
    {
        checkDensity(polygon, density);
        final Hull hull = polygon.getHull();
        final int count = hull.getCount();
        final double originX = hull.x[0];
        final double originY = hull.y[0];
        double area = 0.0;
        double cx = 0.0;
        double cy = 0.0;
        double moment = 0.0;
        for (int i = 1; i < count - 1; i++)
        {
            final double e1x = hull.x[i] - originX;
            final double e1y = hull.y[i] - originY;
            final double e2x = hull.x[i + 1] - originX;
            final double e2y = hull.y[i + 1] - originY;
            final double cross = e1x * e2y - e1y * e2x;
            final double triangle = cross * HALF;
            area += triangle;
            cx += triangle * (e1x + e2x) / TRIANGLE;
            cy += triangle * (e1y + e2y) / TRIANGLE;
            final double xx = e1x * e1x + e2x * e1x + e2x * e2x;
            final double yy = e1y * e1y + e2y * e1y + e2y * e2y;
            moment += TRIANGLE_INERTIA * cross * (xx + yy);
        }
        cx /= area;
        cy /= area;
        mass = density * area;
        centerX = originX + cx;
        centerY = originY + cy;
        inertia = density * moment - mass * (cx * cx + cy * cy);
    }

    /**
     * Returns the mass.
     *
     * @return The mass, in kilograms, positive or zero.
     */
    public double getMass()
    {
        return mass;
    }

    /**
     * Returns the center of mass horizontal coordinate.
     *
     * @return The center X, in meters, in world coordinates.
     */
    public double getCenterX()
    {
        return centerX;
    }

    /**
     * Returns the center of mass vertical coordinate.
     *
     * @return The center Y, in meters, in world coordinates, Y up.
     */
    public double getCenterY()
    {
        return centerY;
    }

    /**
     * Returns the moment of inertia about the center of mass.
     *
     * @return The moment of inertia, in kilogram square meters, positive or zero.
     */
    public double getInertia()
    {
        return inertia;
    }

    /**
     * Describes the mass properties.
     *
     * @return The mass, the center and the inertia.
     */
    @Override
    public String toString()
    {
        return "MassData[mass=" + mass + ", center=" + centerX + ", " + centerY + ", inertia=" + inertia + "]";
    }

    /**
     * Checks a shape and a density.
     *
     * @param shape The shape.
     * @param density The density.
     * @throws IllegalArgumentException If the shape is {@code null} or the density is negative or not finite.
     */
    private static void checkDensity(Object shape, double density)
    {
        if (shape == null)
        {
            throw new IllegalArgumentException("Shape is null");
        }
        if (density < 0.0 || density >= Double.POSITIVE_INFINITY || Double.isNaN(density))
        {
            throw new IllegalArgumentException("Density is negative or not finite: " + density);
        }
    }
}
