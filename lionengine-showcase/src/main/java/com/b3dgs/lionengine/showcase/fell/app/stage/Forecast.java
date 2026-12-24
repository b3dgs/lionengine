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

import com.b3dgs.lionengine.RandomSource;

/**
 * The weathers of a match, one after the other, drawn from its seed. A clear sky comes back between the others and is
 * the most frequent; a storm is the rarest, and only comes out of a rain and goes back to it; a snow comes and goes by
 * a clear sky.
 */
final class Forecast
{
    /** Chance that a match starts under a clear sky. */
    private static final double START_CLEAR = 0.5;
    /** Chance that a match starts under a clear sky or a rain. */
    private static final double START_RAIN = 0.78;
    /** Chance that a rain comes after a clear sky, and not a snow. */
    private static final double RAIN_AFTER_CLEAR = 0.6;
    /** Chance that a rain turns into a storm. */
    private static final double STORM_AFTER_RAIN = 0.4;

    /** The source. */
    private final RandomSource random = new RandomSource(0L);

    /**
     * Creates the forecast.
     */
    Forecast()
    {
        super();
    }

    /**
     * Draws the weather a match starts in.
     *
     * @param seed The seed.
     * @return The weather, never a storm.
     */
    Climate start(long seed)
    {
        random.reseed(seed);
        final double chance = random.nextDouble();
        final Climate first;
        if (chance < START_CLEAR)
        {
            first = Climate.CLEAR;
        }
        else if (chance < START_RAIN)
        {
            first = Climate.RAIN;
        }
        else
        {
            first = Climate.SNOW;
        }
        return first;
    }

    /**
     * Draws the time a weather lasts.
     *
     * @param climate The weather.
     * @return The time, in seconds.
     */
    double drawTime(Climate climate)
    {
        return random.nextDouble(climate.getShortest(), climate.getLongest());
    }

    /**
     * Draws the weather that follows another one.
     *
     * @param climate The weather that ends.
     * @return The next one.
     */
    Climate next(Climate climate)
    {
        final double chance = random.nextDouble();
        return switch (climate)
        {
            case CLEAR -> chance < RAIN_AFTER_CLEAR ? Climate.RAIN : Climate.SNOW;
            case RAIN -> chance < STORM_AFTER_RAIN ? Climate.STORM : Climate.CLEAR;
            case STORM -> Climate.RAIN;
            default -> Climate.CLEAR;
        };
    }
}
