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

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.graphics.Argb;
import com.b3dgs.lionengine.scenery.ThemeCycle;

/**
 * The weather of the stage: the sequence of the match, or the weather held, each fading into the next; the strengths
 * of the rain, of the snow and of the wind; and the light, that of the hour under the cover, or that of a lightning.
 */
final class Weather
{
    /** Seconds a weather of the sequence takes to come. */
    static final double FADE = 8.0;
    /** Seconds a weather the player chose takes to come. */
    static final double QUICK_FADE = 3.0;

    /** Darkness the storm lightnings start at. */
    private static final double STORM = 0.95;
    /** Strength from which what lives on the moor minds a weather. */
    private static final double SHELTER = 0.8;
    /** How soon the clouds hide the sky. */
    private static final double EARLY = 1.18;
    /** Light left by the darkest cover, by day: red, green and blue. */
    private static final double[] BLACK_COVER =
    {
        0.47, 0.54, 0.66
    };
    /** Light left by the cover of a snow. */
    private static final double[] PALE_COVER =
    {
        0.86, 0.91, 1.0
    };
    /** Light left by a fog. */
    private static final double[] PALE_FOG =
    {
        0.90, 0.94, 0.96
    };
    /** Light left by a dust. */
    private static final double[] WARM_DUST =
    {
        0.94, 0.82, 0.66
    };
    /** Part of the darkness the night does not take, so that the fight stays readable. */
    private static final double NIGHT_PART = 0.45;
    /** Light under which a lightning shows no more. */
    private static final double FLASH_MIN = 0.25;
    /** Light of a lightning that ends. */
    private static final double FLASH_LOW = 0.55;
    /** Color of a lightning. */
    private static final double[] FLASH =
    {
        0.74, 0.87, 1.0
    };
    /** How much faster the time of what the wind moves goes in the strongest wind. */
    private static final double BLOW = 1.8;
    /** Degrees in a second of the two waves the gusts are made of. */
    private static final double[] WAVES =
    {
        68.0, 113.0
    };
    /** A turn, in degrees. */
    private static final double TURN = 360.0;
    /** Largest value of a channel. */
    private static final double CHANNEL = 255.0;
    /** Bits of a channel. */
    private static final int BITS = 8;
    /** Channels of a color without its alpha. */
    private static final int CHANNELS = 3;

    /** The cycle of the hours. */
    private final ThemeCycle cycle;
    /** The sequence. */
    private final Forecast forecast;
    /** The lightnings. */
    private final Lightning lightning = new Lightning();
    /** The strengths the weather comes from. */
    private final double[] from = new double[Climate.STRENGTHS];
    /** The strengths now. */
    private final double[] now = new double[Climate.STRENGTHS];
    /** The weather that is there or comes. */
    private Climate climate = Climate.CLEAR;
    /** The weather asked for, or that of a sequence. */
    private int asked = Stage.WEATHER_RANDOM;
    /** Seconds of the fade. */
    private double coming = FADE;
    /** Seconds since the weather started to come. */
    private double age;
    /** Seconds the weather lasts once it is there, in a sequence. */
    private double lasting;
    /** Phase of the gusts, in degrees. */
    private double phase;
    /** Strength of the wind now. */
    private double wind;
    /** Time of what the wind moves, in seconds. */
    private double blown;
    /** Light on the moor now, {@code 0xAARRGGBB}. */
    private int light = Argb.OPAQUE;

    /**
     * Creates a clear weather.
     *
     * @param cycle The cycle of the hours.
     */
    Weather(ThemeCycle cycle)
    {
        super();

        this.cycle = cycle;
        forecast = new Forecast(cycle);
        start(0L);
    }

    /**
     * Starts a match: the weather asked for, or the first one of the sequence, comes over a clear sky.
     *
     * @param seed The seed of the sequence, of the gusts and of the lightnings.
     */
    void start(long seed)
    {
        final Climate first = forecast.start(seed);
        phase = Math.floorMod(seed, (int) TURN);
        lightning.start(~seed);
        climate = Climate.CLEAR;
        for (int i = 0; i < now.length; i++)
        {
            now[i] = climate.getStrength(i);
        }
        blown = 0.0;
        turn(asked == Stage.WEATHER_RANDOM ? first : Climate.get(asked), QUICK_FADE);
        lasting = forecast.drawTime(climate);
        blow(0.0);
        sample();
    }

    /**
     * Chooses the weather, from this step on.
     *
     * @param kind The constant of the stage: a weather to hold, or the sequence, which goes on from the weather shown.
     */
    void choose(int kind)
    {
        if (kind != asked)
        {
            asked = kind;
            if (kind == Stage.WEATHER_RANDOM)
            {
                lasting = age + forecast.drawTime(climate);
            }
            else
            {
                turn(Climate.get(kind), QUICK_FADE);
            }
        }
    }

    /**
     * Returns the weather asked for.
     *
     * @return The constant of the stage.
     */
    int getAsked()
    {
        return asked;
    }

    /**
     * Makes a weather come.
     *
     * @param next The weather.
     * @param seconds The seconds it takes.
     */
    private void turn(Climate next, double seconds)
    {
        System.arraycopy(now, 0, from, 0, now.length);
        climate = next;
        coming = seconds;
        age = 0.0;
    }

    /**
     * Advances the weather by a step.
     *
     * @param step The step, in seconds.
     */
    void update(double step)
    {
        age += step;
        if (asked == Stage.WEATHER_RANDOM && age >= coming + lasting)
        {
            turn(forecast.next(climate), FADE);
            lasting = forecast.drawTime(climate);
        }
        final double part = Easing.SMOOTHSTEP.apply(Math.min(1.0, age / coming));
        for (int i = 0; i < now.length; i++)
        {
            now[i] = from[i] + (climate.getStrength(i) - from[i]) * part;
        }
        blow(step);
        lightning.update(step, now[Climate.DARK] >= STORM);
    }

    /**
     * Makes the wind blow.
     *
     * @param step The step, in seconds.
     */
    private void blow(double step)
    {
        phase += step;
        double gust = 1.0 / 2.0;
        for (int i = 0; i < WAVES.length; i++)
        {
            gust += Angles.sin(phase * WAVES[i] % TURN) / (2.0 * WAVES.length);
        }
        wind = now[Climate.WIND] + now[Climate.GUST] * gust;
        blown += step * getPace();
    }

    /**
     * Returns the pace of the time of what the wind moves.
     *
     * @return The seconds in a second, {@code 1} without wind.
     */
    double getPace()
    {
        return 1.0 + BLOW * wind;
    }

    /**
     * Computes the light of a frame.
     */
    void sample()
    {
        final double flash = getFlash();
        light = 0;
        for (int i = 0; i < CHANNELS; i++)
        {
            final double channel;
            if (flash > 0.0)
            {
                channel = FLASH[i] * (FLASH_LOW + (1.0 - FLASH_LOW) * flash);
            }
            else
            {
                final double dark = now[Climate.DARK] * (1.0 - NIGHT_PART * cycle.getPresence(Hours.NIGHT));
                channel = shade(dark, BLACK_COVER[i])
                          * shade(now[Climate.FLAKES], PALE_COVER[i])
                          * shade(now[Climate.MIST], PALE_FOG[i])
                          * shade(now[Climate.GRIT], WARM_DUST[i]);
            }
            light = light << BITS | (int) Math.rint(channel * CHANNEL);
        }
        light |= Argb.OPAQUE;
    }

    /**
     * Returns what a weather leaves of a light.
     *
     * @param strength The strength of the weather.
     * @param left What it leaves at its full strength.
     * @return The factor.
     */
    private static double shade(double strength, double left)
    {
        return 1.0 - strength * (1.0 - left);
    }

    /**
     * Returns the light the weather lets through, on the colors of the hour.
     *
     * @return The color to multiply with, {@code 0xAARRGGBB}.
     */
    int getLight()
    {
        return light;
    }

    /**
     * Returns the light on a group: that of the hour under the weather, or that of a lightning, whatever the hour.
     *
     * @param group The group of the themes.
     * @return The color to multiply with, {@code 0xAARRGGBB}.
     */
    int getTint(String group)
    {
        return getFlash() > 0.0 ? light : Argb.multiply(cycle.getTintColor(group), light);
    }

    /**
     * Returns the light of a lightning, on the whole moor.
     *
     * @return The light, in {@code [0.25, 1]}, or {@code 0} without lightning.
     */
    double getFlash()
    {
        final double flash = lightning.getFlash();
        return flash < FLASH_MIN ? 0.0 : flash;
    }

    /**
     * Returns the lightnings.
     *
     * @return The lightnings.
     */
    Lightning getLightning()
    {
        return lightning;
    }

    /**
     * Tells how much of the sky is covered.
     *
     * @return The part, in {@code [0, 1]}.
     */
    double getCover()
    {
        return now[Climate.COVER];
    }

    /**
     * Tells how much the low clouds hide the sky: they are whole a little before the weather is.
     *
     * @return The part, in {@code [0, 1]}.
     */
    double getVeil()
    {
        return Math.min(1.0, now[Climate.COVER] * EARLY);
    }

    /**
     * Tells how hard it rains.
     *
     * @return The strength, in {@code [0, 1]}.
     */
    double getRain()
    {
        return now[Climate.WATER];
    }

    /**
     * Tells how hard it snows.
     *
     * @return The strength, in {@code [0, 1]}.
     */
    double getSnow()
    {
        return now[Climate.FLAKES];
    }

    /**
     * Tells how thick the fog is.
     *
     * @return The strength, in {@code [0, 1]}.
     */
    double getFog()
    {
        return now[Climate.MIST];
    }

    /**
     * Tells how much dust the wind carries.
     *
     * @return The strength, in {@code [0, 1]}.
     */
    double getDust()
    {
        return now[Climate.GRIT];
    }

    /**
     * Tells how hard the wind blows, always to the right.
     *
     * @return The strength, in {@code [0, 1]}.
     */
    double getWind()
    {
        return wind;
    }

    /**
     * Tells whether it is dark enough for the torches at any hour.
     *
     * @return {@code true} in a storm and in a fog.
     */
    boolean isDark()
    {
        return now[Climate.DARK] > SHELTER || now[Climate.MIST] > SHELTER;
    }

    /**
     * Tells whether the crows leave the moor.
     *
     * @return {@code true} in a storm and in a dust.
     */
    boolean isRough()
    {
        return now[Climate.DARK] > SHELTER || now[Climate.GRIT] > SHELTER;
    }

    /**
     * Returns the time of what the wind moves: it goes faster in a gale.
     *
     * @return The time, in seconds.
     */
    double getBlown()
    {
        return blown;
    }

    /**
     * Returns the weather that is there or comes, for the tests.
     *
     * @return The weather.
     */
    Climate getClimate()
    {
        return climate;
    }
}
