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
package com.b3dgs.lionengine.showcase.fell.app;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;

import com.b3dgs.lionengine.showcase.fell.app.audio.Sounds;
import com.b3dgs.lionengine.showcase.fell.app.stage.Stage;

/**
 * Gives the sounds the weather of the stage, at each step of the stage: the strength of the rain and of the wind, and
 * the claps of the thunder. Behind the menu as in a match, the weather is heard. Allocates nothing.
 */
final class WeatherVoice
{
    /**
     * Creates the voice of the weather of a stage.
     *
     * @param stage The stage.
     * @param sounds The sounds.
     * @return The voice.
     */
    static WeatherVoice create(Stage stage, Sounds sounds)
    {
        return new WeatherVoice(stage::getRain,
                                stage::getWind,
                                stage::pollThunder,
                                sounds::setWeather,
                                sounds::playThunder);
    }

    /** Gives the strength of the rain. */
    private final DoubleSupplier rain;
    /** Gives the strength of the wind. */
    private final DoubleSupplier wind;
    /** Gives the clap to play, and forgets it. */
    private final DoubleSupplier thunder;
    /** Takes the strength of the rain and of the wind. */
    private final Loops loops;
    /** Takes a clap. */
    private final DoubleConsumer claps;
    /** Steps given. */
    private long count;

    /**
     * Creates the voice of a weather.
     *
     * @param rain Gives the strength of the rain, in {@code [0, 1]}.
     * @param wind Gives the strength of the wind, in {@code [0, 1]}.
     * @param thunder Gives the strength of the clap to play and forgets it, {@code 0} for none.
     * @param loops Takes the strength of the rain and of the wind.
     * @param claps Takes the strength of a clap.
     */
    WeatherVoice(DoubleSupplier rain, DoubleSupplier wind, DoubleSupplier thunder, Loops loops, DoubleConsumer claps)
    {
        super();

        this.rain = rain;
        this.wind = wind;
        this.thunder = thunder;
        this.loops = loops;
        this.claps = claps;
    }

    /**
     * Gives the weather to the sounds, after a step of the stage.
     */
    void update()
    {
        count++;
        loops.set(rain.getAsDouble(), wind.getAsDouble());
        final double strength = thunder.getAsDouble();
        if (strength > 0.0)
        {
            claps.accept(strength);
        }
    }

    /**
     * Returns the number of steps given, for the tests.
     *
     * @return The number of updates.
     */
    long getCount()
    {
        return count;
    }

    /**
     * The loops of the weather.
     */
    @FunctionalInterface
    interface Loops
    {
        /**
         * Sets their strengths.
         *
         * @param rain The strength of the rain, in {@code [0, 1]}.
         * @param wind The strength of the wind, in {@code [0, 1]}.
         */
        void set(double rain, double wind);
    }
}
