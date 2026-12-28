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

import com.b3dgs.lionengine.Values;

/**
 * The water around the ridge, which the tide raises.
 */
final class Water
{
    /** The level, in meters. */
    private double level = Tuning.WATER_REST;
    /** The level it goes to, in meters. */
    private double target = Tuning.WATER_REST;

    /**
     * Creates the water at rest.
     */
    Water()
    {
        super();
    }

    /**
     * Raises the water by one tide, up to its highest level.
     */
    void raise()
    {
        target = Math.min(Tuning.WATER_MOST, target + Tuning.TIDE_RISE);
    }

    /**
     * Moves the level to where it goes.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        level = Values.approach(level, target, Tuning.TIDE_SPEED * stepSeconds);
    }

    /**
     * Tells whether the water rises.
     *
     * @return {@code true} until it is at the level it goes to.
     */
    boolean isRising()
    {
        return level < target;
    }

    /**
     * Returns the level.
     *
     * @return The height of the surface, in meters.
     */
    double getLevel()
    {
        return level;
    }

    /**
     * Returns the level the water goes to.
     *
     * @return The height of the surface once risen, in meters.
     */
    double getTarget()
    {
        return target;
    }
}
