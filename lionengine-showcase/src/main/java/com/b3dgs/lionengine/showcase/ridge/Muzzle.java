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
package com.b3dgs.lionengine.showcase.ridge;

import com.b3dgs.lionengine.Angles;

/**
 * Where a shot leaves a cart: the end of its barrel, or the place where the ground stops the shot inside it.
 */
final class Muzzle
{
    /** The horizontal part of the direction. */
    private double directionX;
    /** The vertical part of the direction. */
    private double directionY;
    /** The horizontal place, in meters. */
    private double x;
    /** The vertical place, in meters. */
    private double y;
    /** Tells whether the ground stops the shot in the barrel. */
    private boolean blocked;

    /**
     * Creates the muzzle; {@link #set(Ground, Cart, double)} places it.
     */
    Muzzle()
    {
        super();
    }

    /**
     * Places the muzzle of a cart.
     *
     * @param ground The ground.
     * @param cart The cart.
     * @param angle The angle of its barrel, in degrees.
     */
    void set(Ground ground, Cart cart, double angle)
    {
        directionX = Angles.cos(angle);
        directionY = Angles.sin(angle);
        final double pivotY = cart.getY() + Tuning.PIVOT;
        final double barrelX = directionX * Tuning.BARREL;
        final double barrelY = directionY * Tuning.BARREL;
        final double part = ground.march(cart.getX(), pivotY, barrelX, barrelY, Tuning.SHOT_RADIUS);
        x = cart.getX() + barrelX * part;
        y = pivotY + barrelY * part;
        blocked = part < 1.0;
    }

    /**
     * Returns the horizontal part of the direction.
     *
     * @return The part, from {@code -1} to {@code 1}.
     */
    double getDirectionX()
    {
        return directionX;
    }

    /**
     * Returns the vertical part of the direction.
     *
     * @return The part, from {@code 0} to {@code 1}.
     */
    double getDirectionY()
    {
        return directionY;
    }

    /**
     * Returns the horizontal place.
     *
     * @return The place, in meters.
     */
    double getX()
    {
        return x;
    }

    /**
     * Returns the vertical place.
     *
     * @return The place, in meters.
     */
    double getY()
    {
        return y;
    }

    /**
     * Tells whether the ground stops the shot in the barrel.
     *
     * @return {@code true} if the shot ends at the muzzle.
     */
    boolean isBlocked()
    {
        return blocked;
    }
}
