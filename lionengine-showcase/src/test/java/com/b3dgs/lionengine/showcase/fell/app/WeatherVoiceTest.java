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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Key;

/**
 * Tests of {@link WeatherVoice}: the strengths of the rain and of the wind given at each step, a clap once, and the
 * weather asked for at each step of the stage, in the menu as in a match, never during a pause.
 */
final class WeatherVoiceTest
{
    /** What was given to the sounds, in order. */
    private final List<String> given = new ArrayList<>();
    /** The strength of the clap to come. */
    private double clap;

    /**
     * Gives the clap to come and forgets it.
     *
     * @return Its strength.
     */
    private double poll()
    {
        final double strength = clap;
        clap = 0.0;
        return strength;
    }

    /**
     * The rain and the wind are given at each step, a clap once.
     */
    @Test
    void testUpdate()
    {
        final double[] weather = {0.5, 0.25};
        final WeatherVoice voice = new WeatherVoice(() -> weather[0],
                                                    () -> weather[1],
                                                    this::poll,
                                                    (rain, wind) -> given.add(rain + " " + wind),
                                                    strength -> given.add("clap " + strength));
        clap = 0.75;
        voice.update();
        weather[0] = 1.0;
        voice.update();

        assertEquals(List.of("0.5 0.25", "clap 0.75", "1.0 0.25"), given);
    }

    /**
     * Each step of the duel behind the menu, of the page that arms a soldier and of a match gives the weather; a pause
     * gives nothing.
     */
    @Test
    void testSteps()
    {
        try (FellRig rig = new FellRig())
        {
            final WeatherVoice voice = rig.getGame().getVoice();
            long count = voice.getCount();
            rig.frames(10);
            assertEquals(count + 10, voice.getCount());

            rig.openPage(Options.LEFT);
            count = voice.getCount();
            rig.frames(10);
            assertEquals(count + 10, voice.getCount());

            rig.play();
            count = voice.getCount();
            rig.frames(10);
            assertEquals(count + 10, voice.getCount());
            rig.tap(Key.P);
            count = voice.getCount();
            rig.frames(10);
            assertEquals(count, voice.getCount());
        }
    }
}
