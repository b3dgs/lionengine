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
 * The first contact of a ray or a sweep with a shape (REQ-PHYS-002, ADR-0210).
 *
 * <p>
 * A plain mutable value, reused by its owner so that casts allocate nothing, written by the tests of {@link Ray}, by
 * {@link RayCaster} and by the collision systems that cast rays:
 * </p>
 * <ul>
 * <li>the fraction ({@link #getFraction()}) of the ray or the displacement at the contact, from {@code 0} (the
 * origin) to {@code 1} (the end), no unit;</li>
 * <li>the point ({@link #getX()}, {@link #getY()}), in meters: the contact point of a ray, the center of the moving
 * shape at the contact of a sweep;</li>
 * <li>the normal ({@link #getNormalX()}, {@link #getNormalY()}): the unit vector of the surface met, out of the shape
 * met and toward the ray or the moving shape, or {@code (0, 0)} when the origin or the moving shape was already inside
 * the shape at the start (a contact at the fraction {@code 0}).</li>
 * </ul>
 *
 * <p>
 * A new hit is at the fraction {@code 0}, at {@code (0, 0)} with a normal of {@code (0, 0)}. A test that meets
 * nothing leaves the hit unchanged. Not thread-safe; a hit is owned by one caller at a time.
 * </p>
 *
 * @since 11.0.0
 */
public final class RayHit
{
    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";

    /** Fraction of the ray at the contact. */
    private double fraction;
    /** Contact point horizontal coordinate, in meters. */
    private double x;
    /** Contact point vertical coordinate, in meters. */
    private double y;
    /** Normal horizontal component. */
    private double normalX;
    /** Normal vertical component. */
    private double normalY;

    /**
     * Creates a hit at the fraction {@code 0}, at {@code (0, 0)} with a normal of {@code (0, 0)}.
     */
    public RayHit()
    {
        super();
    }

    /**
     * Sets the hit.
     *
     * @param fraction The fraction of the ray at the contact, in [0, 1].
     * @param x The contact point horizontal coordinate, in meters, finite.
     * @param y The contact point vertical coordinate, in meters, finite.
     * @param normalX The normal horizontal component, finite.
     * @param normalY The normal vertical component, finite.
     * @throws IllegalArgumentException If the fraction is outside [0, 1] or a value is not finite; the hit is left
     *             unchanged.
     */
    public void set(double fraction, double x, double y, double normalX, double normalY)
    {
        if (!(fraction >= 0.0 && fraction <= 1.0))
        {
            throw new IllegalArgumentException("Fraction outside [0, 1]: " + fraction);
        }
        if (!Double.isFinite(x) || !Double.isFinite(y))
        {
            throw new IllegalArgumentException("Point is not finite: " + x + SEPARATOR + y);
        }
        if (!Double.isFinite(normalX) || !Double.isFinite(normalY))
        {
            throw new IllegalArgumentException("Normal is not finite: " + normalX + SEPARATOR + normalY);
        }
        this.fraction = fraction;
        this.x = x;
        this.y = y;
        this.normalX = normalX;
        this.normalY = normalY;
    }

    /**
     * Copies another hit.
     *
     * @param other The hit copied.
     * @throws IllegalArgumentException If the hit is {@code null}.
     */
    public void set(RayHit other)
    {
        if (other == null)
        {
            throw new IllegalArgumentException("Hit is null");
        }
        fraction = other.fraction;
        x = other.x;
        y = other.y;
        normalX = other.normalX;
        normalY = other.normalY;
    }

    /**
     * Returns the fraction of the ray at the contact.
     *
     * @return The fraction, in [0, 1].
     */
    public double getFraction()
    {
        return fraction;
    }

    /**
     * Returns the contact point horizontal coordinate.
     *
     * @return The point X, in meters: the contact point of a ray, the center of the moving shape for a sweep.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the contact point vertical coordinate.
     *
     * @return The point Y, in meters, Y up: the contact point of a ray, the center of the moving shape for a sweep.
     */
    public double getY()
    {
        return y;
    }

    /**
     * Returns the normal horizontal component.
     *
     * @return The X of the unit normal out of the shape met, {@code 0} with {@link #getNormalY()} from inside.
     */
    public double getNormalX()
    {
        return normalX;
    }

    /**
     * Returns the normal vertical component.
     *
     * @return The Y of the unit normal out of the shape met, Y up, {@code 0} with {@link #getNormalX()} from inside.
     */
    public double getNormalY()
    {
        return normalY;
    }

    /**
     * Describes the hit.
     *
     * @return The fraction, the point and the normal.
     */
    @Override
    public String toString()
    {
        return "RayHit[fraction=" + fraction + SEPARATOR + "x=" + x + SEPARATOR + "y=" + y + SEPARATOR + "normalX="
               + normalX + SEPARATOR + "normalY=" + normalY + "]";
    }
}
