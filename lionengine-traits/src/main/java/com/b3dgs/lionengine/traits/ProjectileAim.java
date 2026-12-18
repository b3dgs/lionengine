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
package com.b3dgs.lionengine.traits;

/**
 * The velocity of a shot aimed at a point under a gravity (REQ-STD-025, ADR-0428 decision 2): the lower of the two
 * arcs at the given speed that pass through the point, the arc of 45 degrees toward it when it is out of reach.
 *
 * <p>
 * With a gravity {@code g} pulling down (the opposite of the acceleration of a {@link Gravity}, Y up), a horizontal
 * distance {@code h = |dx|}, a height {@code dy} and a speed {@code v}, the point is in reach when
 * {@code D = v^4 - g (g h^2 + 2 dy v^2)} is positive or zero; the direction of the lower arc is then
 * {@code (h (v^2 + sqrt(D)), g h^2 + 2 dy v^2)}, the form of {@code tan(angle) = (v^2 - sqrt(D)) / (g h)} without its
 * cancellation, toward the side of {@code dx}. A point straight above or under ({@code h = 0}) in reach is shot
 * straight at; out of reach, straight up against the gravity. A gravity pulling up is the same mirrored on Y; no
 * gravity shoots straight at the point. Only {@code sqrt} is used: the result is the same on every platform.
 * </p>
 */
final class ProjectileAim
{
    /** Half. */
    private static final double HALF = 0.5;
    /** The horizontal and vertical part of a direction of 45 degrees. */
    private static final double DIAGONAL = Math.sqrt(HALF);

    /**
     * Sets the velocity of a shot fired along a direction.
     *
     * @param movable The velocity set.
     * @param speed The speed, in meters per second.
     * @param dx The horizontal part of the direction.
     * @param dy The vertical part of the direction.
     * @throws IllegalArgumentException If the direction is zero or not finite.
     */
    static void fire(Movable movable, double speed, double dx, double dy)
    {
        final double length = checkLength(dx, dy);
        movable.setVelocity(speed * dx / length, speed * dy / length);
    }

    /**
     * Sets the velocity of a shot aimed at a point under a gravity.
     *
     * @param movable The velocity set.
     * @param speed The speed, in meters per second, positive.
     * @param dx The horizontal distance to the point, in meters.
     * @param dy The vertical distance to the point, in meters, Y up.
     * @param acceleration The vertical acceleration of the gravity, in meters per second squared, negative pulls
     *            down.
     * @throws IllegalArgumentException If the point is the start, or a distance is not finite.
     */
    static void aim(Movable movable, double speed, double dx, double dy, double acceleration)
    {
        checkLength(dx, dy);
        if (Double.compare(Math.abs(acceleration), 0.0) == 0)
        {
            fire(movable, speed, dx, dy);
        }
        else
        {
            final double flip = acceleration < 0.0 ? 1.0 : -1.0;
            final double g = -acceleration * flip;
            final double h = Math.abs(dx);
            final double rise = dy * flip;
            final double v2 = speed * speed;
            final double discriminant = v2 * v2 - g * (g * h * h + 2.0 * rise * v2);
            final double side = Math.signum(dx);
            if (discriminant >= 0.0)
            {
                final double ux = h * (v2 + Math.sqrt(discriminant));
                final double uy = g * h * h + 2.0 * rise * v2;
                final double length = Math.sqrt(ux * ux + uy * uy);
                movable.setVelocity(side * speed * ux / length, flip * speed * uy / length);
            }
            else if (h > 0.0)
            {
                movable.setVelocity(side * speed * DIAGONAL, flip * speed * DIAGONAL);
            }
            else
            {
                movable.setVelocity(0.0, flip * speed);
            }
        }
    }

    /**
     * Returns the length of a direction, checked.
     *
     * @param dx The horizontal part of the direction.
     * @param dy The vertical part of the direction.
     * @return The length, positive and finite.
     * @throws IllegalArgumentException If the direction is zero or not finite.
     */
    private static double checkLength(double dx, double dy)
    {
        final double length = Math.sqrt(dx * dx + dy * dy);
        if (Double.isNaN(length) || length <= 0.0 || Double.isInfinite(length))
        {
            throw new IllegalArgumentException("Direction zero or not finite: " + dx + ", " + dy);
        }
        return length;
    }

    /**
     * Private constructor.
     */
    private ProjectileAim()
    {
        throw new UnsupportedOperationException();
    }
}
