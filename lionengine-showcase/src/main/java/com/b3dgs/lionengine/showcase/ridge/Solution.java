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
 * The best shot found so far with a crop.
 */
final class Solution
{
    /** The crop. */
    private final Crop crop;
    /** The angle, in degrees. */
    private double angle;
    /** The power. */
    private double power;
    /** The distance from the burst to the target, in meters. */
    private double miss;
    /** The miss with what makes a shot worse than another one, in meters. */
    private double cost;

    /**
     * Creates the solution, none found.
     *
     * @param crop The crop.
     */
    Solution(Crop crop)
    {
        super();

        this.crop = crop;
        clear();
    }

    /**
     * Forgets the shot found.
     */
    void clear()
    {
        miss = Double.POSITIVE_INFINITY;
        cost = Double.POSITIVE_INFINITY;
    }

    /**
     * Keeps a shot if it is better.
     *
     * @param newAngle The angle, in degrees.
     * @param newPower The power.
     * @param newMiss The distance from the burst to the target, in meters.
     * @param newCost The miss with what makes the shot worse than another one, in meters.
     */
    void offer(double newAngle, double newPower, double newMiss, double newCost)
    {
        if (newCost < cost)
        {
            angle = newAngle;
            power = newPower;
            miss = newMiss;
            cost = newCost;
        }
    }

    /**
     * Returns the crop.
     *
     * @return The crop.
     */
    Crop getCrop()
    {
        return crop;
    }

    /**
     * Returns the angle.
     *
     * @return The angle, in degrees.
     */
    double getAngle()
    {
        return angle;
    }

    /**
     * Returns the power.
     *
     * @return The power.
     */
    double getPower()
    {
        return power;
    }

    /**
     * Returns the miss.
     *
     * @return The distance from the burst to the target, in meters, infinite without a shot.
     */
    double getMiss()
    {
        return miss;
    }
}
