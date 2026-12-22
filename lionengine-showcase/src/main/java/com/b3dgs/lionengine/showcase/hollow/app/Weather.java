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
package com.b3dgs.lionengine.showcase.hollow.app;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.showcase.hollow.Events;

/**
 * The weather over the hollow: it changes by itself between a clear sky, rain, a storm and wind, and tells what is
 * to be heard (ADR-0188, ADR-0305).
 *
 * <p>
 * A weather lasts between {@value #SHORTEST} and {@value #LONGEST} s, then another one is drawn; the rain and the wind
 * ease toward what the weather asks instead of starting at once. While at least {@value #HEARD_DROPS} drops are drawn,
 * {@link Events#RAIN} is told every {@value #RAIN_PERIOD} s, at the volume of the rain ({@link #getRainVolume()}, which
 * is {@code 0} with fewer drops so that no rain is heard without drops falling), and {@link Events#WIND} every
 * {@value #WIND_PERIOD} s while the wind blows hard: the sounds are short and overlap. In a storm a lightning
 * whitens the sky every few seconds and {@link Events#THUNDER} follows it. The weather changes nothing in the rules of
 * the hunt.
 * </p>
 *
 * <p>
 * The rain drops and the falling leaves are kept here as points of a square of side {@code 1}: the horizontal
 * coordinate grows to the right and the vertical one downward, and both wrap around. The same seed gives the same
 * weather.
 * </p>
 */
final class Weather
{
    /** Most rain drops shown. */
    static final int DROPS = 96;
    /** Most leaves shown. */
    static final int LEAVES = 24;
    /** Shortest weather, in seconds. */
    static final double SHORTEST = 12.0;
    /** Longest weather, in seconds. */
    static final double LONGEST = 30.0;
    /** Time between two sounds of rain, in seconds. */
    static final double RAIN_PERIOD = 2.6;
    /** Time between two sounds of wind, in seconds. */
    static final double WIND_PERIOD = 2.2;
    /** Fewest drops drawn for the rain to be heard: a quarter of them. */
    static final int HEARD_DROPS = DROPS / 4;
    /** The climates, in the order the next one is drawn from. */
    private static final Climate[] CLIMATES = Climate.values();
    /** Longest first clear sky, in seconds: the weather shows itself early. */
    private static final double FIRST = 8.0;
    /** Change of the rain and of the wind, per second. */
    private static final double EASE = 0.25;
    /** Wind above which it is heard. */
    private static final double HEARD_WIND = 0.55;
    /** Fade of a lightning, per second. */
    private static final double FADE = 3.5;
    /** Shortest time between two lightnings, in seconds. */
    private static final double CALM_LEAST = 3.5;
    /** What a draw adds to the time between two lightnings, in seconds. */
    private static final double CALM_SPAN = 6.0;
    /** Shortest time between a lightning and its thunder, in seconds. */
    private static final double ECHO_LEAST = 0.3;
    /** What a draw adds to the time between a lightning and its thunder, in seconds. */
    private static final double ECHO_SPAN = 0.9;
    /** Slowest fall of a drop, in squares per second. */
    private static final double DROP_FALL = 1.7;
    /** Slant the full wind gives to the rain, in squares per second. */
    private static final double SLANT = 0.5;
    /** Slowest fall of a leaf, in squares per second. */
    private static final double LEAF_FALL = 0.1;
    /** Drift the full wind gives to a leaf, in squares per second. */
    private static final double DRIFT = 0.45;
    /** Sway of a leaf, in squares per second. */
    private static final double SWAY = 0.05;
    /** Speed of the sway of a leaf, in radians per second. */
    private static final double SWAY_SPEED = 2.2;
    /** Part of the leaves that fall whatever the wind. */
    private static final double CALM_LEAVES = 0.25;

    /** Horizontal position of each drop. */
    private final double[] dropX = new double[DROPS];
    /** Vertical position of each drop. */
    private final double[] dropY = new double[DROPS];
    /** Horizontal position of each leaf. */
    private final double[] leafX = new double[LEAVES];
    /** Vertical position of each leaf. */
    private final double[] leafY = new double[LEAVES];
    /** The random source. */
    private RandomSource random = new RandomSource(0L);
    /** {@code true} while the weather changes; a still weather is clear and silent. */
    private boolean lively;
    /** The climate. */
    private Climate climate = Climate.CLEAR;
    /** Time left of the weather, in seconds. */
    private double left;
    /** Rain, from {@code 0} to {@code 1}. */
    private double rain;
    /** Wind, from {@code 0} to {@code 1}. */
    private double wind;
    /** Light of the last lightning, from {@code 0} to {@code 1}. */
    private double flash;
    /** Time left before the next lightning of a storm, in seconds. */
    private double calm;
    /** Time left before the thunder of the last lightning, in seconds; not positive when none is due. */
    private double echo;
    /** Time left before the next sound of rain, in seconds. */
    private double rainWait;
    /** Time left before the next sound of wind, in seconds. */
    private double windWait;
    /** Time since the start, in seconds. */
    private double time;

    /**
     * Creates a still weather.
     */
    Weather()
    {
        super();
    }

    /**
     * Starts the weather again under a clear sky.
     *
     * @param seed The seed: the same seed gives the same weather.
     * @param changing {@code true} for a weather that changes, {@code false} for a clear sky that stays.
     */
    void reset(long seed, boolean changing)
    {
        random = new RandomSource(seed);
        lively = changing;
        climate = Climate.CLEAR;
        left = FIRST * (1.0 + random.nextDouble()) / 2.0;
        rain = 0.0;
        wind = changing ? climate.wind : 0.0;
        flash = 0.0;
        calm = 0.0;
        echo = 0.0;
        rainWait = 0.0;
        windWait = 0.0;
        time = 0.0;
        for (int i = 0; i < DROPS; i++)
        {
            dropX[i] = random.nextDouble();
            dropY[i] = random.nextDouble();
        }
        for (int i = 0; i < LEAVES; i++)
        {
            leafX[i] = random.nextDouble();
            leafY[i] = random.nextDouble();
        }
    }

    /**
     * Lets the time pass.
     *
     * @param seconds The time elapsed, in seconds.
     * @return The events to hear: {@link Events#RAIN}, {@link Events#WIND}, {@link Events#THUNDER}.
     */
    int update(double seconds)
    {
        int events = 0;
        if (lively)
        {
            time += seconds;
            left -= seconds;
            if (left <= 0.0)
            {
                climate = CLIMATES[(climate.ordinal() + 1 + random.nextInt(CLIMATES.length - 1)) % CLIMATES.length];
                left = SHORTEST + random.nextDouble() * (LONGEST - SHORTEST);
                calm = CALM_LEAST * random.nextDouble();
            }
            rain = approach(rain, climate.rain, EASE * seconds);
            wind = approach(wind, climate.wind, EASE * seconds);
            events = storm(seconds) | sound(seconds);
            move(seconds);
        }
        return events;
    }

    /**
     * Moves a value toward another.
     *
     * @param value The value.
     * @param target The value to reach.
     * @param step The largest change.
     * @return The value moved, never past its target.
     */
    private static double approach(double value, double target, double step)
    {
        return value < target ? Math.min(target, value + step) : Math.max(target, value - step);
    }

    /**
     * Strikes the lightnings of a storm, and lets the thunder follow.
     *
     * @param seconds The time elapsed, in seconds.
     * @return {@link Events#THUNDER} when the thunder of the last lightning comes, {@code 0} otherwise.
     */
    private int storm(double seconds)
    {
        int events = 0;
        flash = Math.max(0.0, flash - FADE * seconds);
        if (echo > 0.0)
        {
            echo -= seconds;
            if (echo <= 0.0)
            {
                events = Events.THUNDER;
            }
        }
        if (climate == Climate.STORM)
        {
            calm -= seconds;
            if (calm <= 0.0)
            {
                flash = 1.0;
                echo = ECHO_LEAST + random.nextDouble() * ECHO_SPAN;
                calm = CALM_LEAST + random.nextDouble() * CALM_SPAN;
            }
        }
        return events;
    }

    /**
     * Tells the sounds of the rain and of the wind, each at its period.
     *
     * @param seconds The time elapsed, in seconds.
     * @return {@link Events#RAIN}, {@link Events#WIND}, both or {@code 0}.
     */
    private int sound(double seconds)
    {
        int events = 0;
        rainWait -= seconds;
        windWait -= seconds;
        if (getRainVolume() > 0.0 && rainWait <= 0.0)
        {
            rainWait = RAIN_PERIOD;
            events |= Events.RAIN;
        }
        if (wind > HEARD_WIND && windWait <= 0.0)
        {
            windWait = WIND_PERIOD;
            events |= Events.WIND;
        }
        return events;
    }

    /**
     * Moves the drops and the leaves.
     *
     * @param seconds The time elapsed, in seconds.
     */
    private void move(double seconds)
    {
        for (int i = 0; i < DROPS; i++)
        {
            final double fall = DROP_FALL * (1.0 + (double) (i % LEAVES) / DROPS);
            dropX[i] = wrap(dropX[i] + wind * SLANT * seconds);
            dropY[i] = wrap(dropY[i] + fall * seconds);
        }
        for (int i = 0; i < LEAVES; i++)
        {
            final double fall = LEAF_FALL * (1.0 + (double) i / LEAVES);
            leafX[i] = wrap(leafX[i] + (wind * DRIFT + Math.sin(time * SWAY_SPEED + i) * SWAY) * seconds);
            leafY[i] = wrap(leafY[i] + fall * seconds);
        }
    }

    /**
     * Wraps a coordinate around the square.
     *
     * @param value The coordinate.
     * @return The coordinate, from {@code 0} included to {@code 1} excluded.
     */
    private static double wrap(double value)
    {
        return value - Math.floor(value);
    }

    /**
     * Returns the rain.
     *
     * @return The rain, from {@code 0} (none) to {@code 1} (a storm).
     */
    double getRain()
    {
        return rain;
    }

    /**
     * Returns the volume of the sound of the rain: it follows the drops drawn.
     *
     * @return The rain, from {@code 0} to {@code 1}, while at least {@value #HEARD_DROPS} drops are drawn; {@code 0}
     *         with fewer drops, under a clear sky and under a still weather.
     */
    double getRainVolume()
    {
        return getDropCount() >= HEARD_DROPS ? rain : 0.0;
    }

    /**
     * Returns the wind.
     *
     * @return The wind, from {@code 0} (none) to {@code 1}.
     */
    double getWind()
    {
        return wind;
    }

    /**
     * Returns the light of the last lightning.
     *
     * @return The light, from {@code 1} when it strikes down to {@code 0}.
     */
    double getFlash()
    {
        return flash;
    }

    /**
     * Returns the count of drops to show.
     *
     * @return The count, from {@code 0} to {@value #DROPS}: the first drops are shown.
     */
    int getDropCount()
    {
        return (int) (rain * DROPS);
    }

    /**
     * Returns the count of leaves to show.
     *
     * @return The count, from {@code 0} to {@value #LEAVES}: the first leaves are shown; none under a still weather.
     */
    int getLeafCount()
    {
        return lively ? (int) (Math.min(1.0, CALM_LEAVES + wind) * LEAVES) : 0;
    }

    /**
     * Returns the horizontal position of a drop.
     *
     * @param index The drop.
     * @return The position in the square.
     */
    double getDropX(int index)
    {
        return dropX[index];
    }

    /**
     * Returns the vertical position of a drop.
     *
     * @param index The drop.
     * @return The position in the square, downward.
     */
    double getDropY(int index)
    {
        return dropY[index];
    }

    /**
     * Returns the horizontal position of a leaf.
     *
     * @param index The leaf.
     * @return The position in the square.
     */
    double getLeafX(int index)
    {
        return leafX[index];
    }

    /**
     * Returns the vertical position of a leaf.
     *
     * @param index The leaf.
     * @return The position in the square, downward.
     */
    double getLeafY(int index)
    {
        return leafY[index];
    }

    /**
     * Returns the time since the weather started.
     *
     * @return The time, in seconds.
     */
    double getTime()
    {
        return time;
    }

    /**
     * The climates the weather changes between, each with the rain and the wind it asks.
     */
    private enum Climate
    {
        /** A clear sky. */
        CLEAR(0.0, 0.15),
        /** Rain. */
        RAINY(0.6, 0.3),
        /** A storm, with its lightnings. */
        STORM(1.0, 0.7),
        /** Wind. */
        WINDY(0.0, 1.0);

        /** Rain, from {@code 0} to {@code 1}. */
        private final double rain;
        /** Wind, from {@code 0} to {@code 1}. */
        private final double wind;

        /**
         * Creates a climate.
         *
         * @param rain The rain, from {@code 0} to {@code 1}.
         * @param wind The wind, from {@code 0} to {@code 1}.
         */
        Climate(double rain, double wind)
        {
            this.rain = rain;
            this.wind = wind;
        }
    }
}
