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
import com.b3dgs.lionengine.scenery.ThemeCycle;

/**
 * The weathers of a match, one after the other, drawn from its seed and from the hour. A clear sky comes back between
 * the others and is the most frequent. A storm only comes out of a rain and goes back to it. A snow, a fog and a dust
 * come and go by a clear sky; the fog in the calm hours, at dawn above all and in the night, the dust by day and at
 * dusk.
 */
final class Forecast
{
    /** Chance that a match starts under a clear sky, before the weather that follows one. */
    private static final double START_CLEAR = 0.5;
    /** Chance that a rain comes after a clear sky, and not a snow, when neither a fog nor a dust does. */
    private static final double RAIN_AFTER_CLEAR = 0.6;
    /** Chance that a rain turns into a storm. */
    private static final double STORM_AFTER_RAIN = 0.4;
    /** Chance that a fog comes after a clear sky, at each hour of the cycle. */
    private static final double[] FOG_AFTER_CLEAR =
    {
        0.6, 0.0, 0.0, 0.28
    };
    /** Chance that a dust comes after a clear sky, at each hour. */
    private static final double[] DUST_AFTER_CLEAR =
    {
        0.0, 0.3, 0.3, 0.0
    };
    /** Presence from which the hours of a weather are there. */
    private static final double THERE = 0.5;

    /** The source. */
    private final RandomSource random = new RandomSource(0L);
    /** The cycle of the hours. */
    private final ThemeCycle cycle;

    /**
     * Creates the forecast.
     *
     * @param cycle The cycle of the hours.
     */
    Forecast(ThemeCycle cycle)
    {
        super();

        this.cycle = cycle;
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
        return random.nextDouble() < START_CLEAR ? Climate.CLEAR : next(Climate.CLEAR);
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
     * Draws the weather that follows another one, at the hour it is.
     *
     * @param climate The weather that ends.
     * @return The next one.
     */
    Climate next(Climate climate)
    {
        final double chance = random.nextDouble();
        return switch (climate)
        {
            case CLEAR -> leaveClear(chance);
            case RAIN -> chance < STORM_AFTER_RAIN ? Climate.STORM : Climate.CLEAR;
            case STORM -> Climate.RAIN;
            default -> Climate.CLEAR;
        };
    }

    /**
     * Returns the weather that follows a clear sky.
     *
     * @param chance A number drawn in {@code [0, 1)}.
     * @return The weather.
     */
    private Climate leaveClear(double chance)
    {
        final double fog = getChance(FOG_AFTER_CLEAR);
        final double dry = fog + getChance(DUST_AFTER_CLEAR);
        final Climate next;
        if (chance < fog)
        {
            next = Climate.FOG;
        }
        else if (chance < dry)
        {
            next = Climate.DUST;
        }
        else if (chance < dry + (1.0 - dry) * RAIN_AFTER_CLEAR)
        {
            next = Climate.RAIN;
        }
        else
        {
            next = Climate.SNOW;
        }
        return next;
    }

    /**
     * Returns a chance at the hour it is: none unless its own hours are there for more than a half.
     *
     * @param chances The chance at each hour.
     * @return The chance.
     */
    private double getChance(double... chances)
    {
        double chance = 0.0;
        double share = 0.0;
        for (int i = 0; i < chances.length; i++)
        {
            final double presence = cycle.getPresence(i);
            chance += chances[i] * presence;
            share += chances[i] > 0.0 ? presence : 0.0;
        }
        return share > THERE ? chance : 0.0;
    }
}
