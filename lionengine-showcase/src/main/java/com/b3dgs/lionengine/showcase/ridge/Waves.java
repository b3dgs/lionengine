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
import com.b3dgs.lionengine.RandomSource;

/**
 * A sum of sines over the width of the map, their phases drawn from a random source.
 */
final class Waves
{
    /** Phases drawn at most. */
    static final int PHASES = 4;
    /** Full turn, in degrees. */
    private static final double TURN = 360.0;

    /** The phases, in degrees. */
    private final double[] phaseDegrees = new double[PHASES];
    /** The height of each wave in meters, then its turns over the width of the map. */
    private double[] shape = new double[0];

    /**
     * Creates the waves, flat.
     */
    Waves()
    {
        super();
    }

    /**
     * Draws the phases of new waves.
     *
     * @param newShape The height of each wave in meters, then its turns over the width of the map; not changed.
     * @param random The random source.
     */
    void draw(double[] newShape, RandomSource random)
    {
        shape = newShape;
        for (int i = 0; i < newShape.length / 2; i++)
        {
            phaseDegrees[i] = random.nextDouble(0.0, TURN);
        }
    }

    /**
     * Returns the height of the waves over a column.
     *
     * @param column The column.
     * @return The sum of the waves, in meters.
     */
    double get(int column)
    {
        final double part = (double) column / Tuning.COLUMNS;
        double sum = 0.0;
        for (int i = 0; i < shape.length / 2; i++)
        {
            sum += shape[i * 2] * Angles.sin(TURN * shape[i * 2 + 1] * part + phaseDegrees[i]);
        }
        return sum;
    }
}
