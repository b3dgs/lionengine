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
package com.b3dgs.lionengine.showcase.fell.app.stage;

/**
 * The weathers of the moor, and what each one does at its full strength.
 */
enum Climate
{
    /** A clear sky: a breath of wind. */
    CLEAR(new double[]
    {
        0.0, 0.0, 0.0, 0.0, 0.05, 0.05, 0.0, 0.0
    }, 45.0, 90.0),
    /** A plain rain under a grey cover. */
    RAIN(new double[]
    {
        0.85, 0.6, 0.6, 0.0, 0.30, 0.12, 0.0, 0.0
    }, 30.0, 70.0),
    /** A storm: the heaviest rain, gusts, a black cover and lightnings. */
    STORM(new double[]
    {
        1.0, 1.0, 1.0, 0.0, 0.68, 0.32, 0.0, 0.0
    }, 30.0, 50.0),
    /** A snowfall under a pale cover: nothing settles. */
    SNOW(new double[]
    {
        0.85, 0.0, 0.0, 1.0, 0.47, 0.11, 0.0, 0.0
    }, 30.0, 75.0),
    /** A fog in a still air, thicker with the distance. */
    FOG(new double[]
    {
        0.0, 0.0, 0.0, 0.0, 0.0, 0.03, 1.0, 0.0
    }, 35.0, 75.0),
    /** A dry gale full of dust, in gusts. */
    DUST(new double[]
    {
        0.0, 0.0, 0.0, 0.0, 0.62, 0.38, 0.0, 1.0
    }, 30.0, 60.0);

    /** Strength: how much of the sky the clouds cover. */
    static final int COVER = 0;
    /** Strength: how dark the cover is. */
    static final int DARK = 1;
    /** Strength of the rain. */
    static final int WATER = 2;
    /** Strength of the snow. */
    static final int FLAKES = 3;
    /** Strength of the wind between its gusts. */
    static final int WIND = 4;
    /** Strength a gust adds. */
    static final int GUST = 5;
    /** Strength of the fog. */
    static final int MIST = 6;
    /** Strength of the dust. */
    static final int GRIT = 7;
    /** Number of strengths. */
    static final int STRENGTHS = 8;

    /** Every weather. */
    private static final Climate[] VALUES = values();

    /**
     * Returns a weather.
     *
     * @param index Its ordinal, which is the constant of the stage for it.
     * @return The weather.
     */
    static Climate get(int index)
    {
        return VALUES[index];
    }

    /** The strengths, in {@code [0, 1]}. */
    private final double[] force;
    /** Shortest time it lasts, in seconds. */
    private final double shortest;
    /** Longest time it lasts, in seconds. */
    private final double longest;

    /**
     * Creates a weather.
     *
     * @param strengths Its strengths.
     * @param shortest The shortest time it lasts once it is there, in seconds.
     * @param longest The longest time, in seconds.
     */
    Climate(double[] strengths, double shortest, double longest)
    {
        this.force = strengths;
        this.shortest = shortest;
        this.longest = longest;
    }

    /**
     * Returns a strength.
     *
     * @param index Which one.
     * @return The strength, in {@code [0, 1]}.
     */
    double getStrength(int index)
    {
        return force[index];
    }

    /**
     * Returns the shortest time it lasts.
     *
     * @return The time, in seconds.
     */
    double getShortest()
    {
        return shortest;
    }

    /**
     * Returns the longest time it lasts.
     *
     * @return The time, in seconds.
     */
    double getLongest()
    {
        return longest;
    }
}
