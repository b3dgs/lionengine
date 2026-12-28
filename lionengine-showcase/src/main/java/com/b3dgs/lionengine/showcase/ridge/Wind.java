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

import com.b3dgs.lionengine.RandomSource;

/**
 * The wind of a turn.
 */
final class Wind
{
    /** The level, negative to the left. */
    private int level;

    /**
     * Creates the wind, calm.
     */
    Wind()
    {
        super();
    }

    /**
     * Draws the wind of a turn.
     *
     * @param random The random source.
     */
    void draw(RandomSource random)
    {
        level = random.nextInt(-Tuning.WIND_MOST, Tuning.WIND_MOST);
    }

    /**
     * Sets the level.
     *
     * @param newLevel The level, from {@code -10} to {@code 10}.
     */
    void setLevel(int newLevel)
    {
        level = newLevel;
    }

    /**
     * Returns the level.
     *
     * @return The level, negative to the left, positive to the right.
     */
    int getLevel()
    {
        return level;
    }

    /**
     * Returns the acceleration of a crop.
     *
     * @param crop The numbers of the crop.
     * @return The acceleration, in meters per second squared, positive to the right.
     */
    double getAcceleration(CropData crop)
    {
        return level * Tuning.WIND_FORCE * crop.getWind();
    }
}
