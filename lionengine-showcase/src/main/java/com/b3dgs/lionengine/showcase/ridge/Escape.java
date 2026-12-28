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

/**
 * The leap of a cart of the computer out of a pit: the throw that lands the highest, on dry ground.
 */
final class Escape
{
    /** Powers tried at each angle. */
    private static final int POWERS = 3;
    /** Step between two powers tried. */
    private static final double POWER_STEP = 0.2;

    /** The field. */
    private final Field field;
    /** The arcs. */
    private final Ballistics ballistics;
    /** The angle of the best throw, in degrees. */
    private double angle;
    /** The power of the best throw. */
    private double power;

    /**
     * Creates the escape.
     *
     * @param field The field.
     * @param ballistics The arcs.
     */
    Escape(Field field, Ballistics ballistics)
    {
        super();

        this.field = field;
        this.ballistics = ballistics;
    }

    /**
     * Finds the throw of a cart that lands the highest.
     *
     * @param cart The cart.
     * @param stepSeconds The step of the match, in seconds.
     * @return {@code true} if it lands out of a pit.
     */
    boolean find(Cart cart, double stepSeconds)
    {
        double highest = cart.getFeet() + Tuning.PIT_DEPTH / 2.0;
        boolean found = false;
        for (double tried = Tuning.SEARCH_ANGLE; tried <= Tuning.ANGLE_MOST
                                                         - Tuning.SEARCH_ANGLE; tried += Tuning.SEARCH_TURN)
        {
            for (int i = 0; i < POWERS; i++)
            {
                final double strength = 1.0 - i * POWER_STEP;
                ballistics.follow(stepSeconds, cart, Crop.BEAN, tried, strength);
                final double feet = ballistics.getY() - Tuning.CART_HEIGHT / 2.0;
                if (feet > highest && isLanding(feet))
                {
                    highest = feet;
                    angle = tried;
                    power = strength;
                    found = true;
                }
            }
        }
        return found;
    }

    /**
     * Tells whether the last throw ends on its wheels.
     *
     * @param feet The height of the wheels at its end, in meters.
     * @return {@code true} with the ground just under the cart and not only at its side.
     */
    private boolean isLanding(double feet)
    {
        final double floor = field.getSite().ground().getFloor(ballistics.getX(), feet);
        return ballistics.getLanding() == Landing.GROUND && feet - floor < Tuning.TILE;
    }

    /**
     * Returns the angle of the throw found.
     *
     * @return The angle, in degrees.
     */
    double getAngle()
    {
        return angle;
    }

    /**
     * Returns the power of the throw found.
     *
     * @return The power.
     */
    double getPower()
    {
        return power;
    }
}
