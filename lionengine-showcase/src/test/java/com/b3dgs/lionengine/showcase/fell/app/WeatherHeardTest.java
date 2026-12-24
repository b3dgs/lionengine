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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.fell.app.save.Mode;
import com.b3dgs.lionengine.showcase.fell.app.save.Weather;

/**
 * Tests of the weather from the stage to the audio output, behind the menu as in a match: the loops of the rain and of
 * the gale, and one thunder for each lightning; nothing under a clear sky nor in a fog, and the gale alone in a dust.
 */
final class WeatherHeardTest
{
    /** Rank of the loop of the rain, after the music and the wind. */
    private static final int RAIN = 2;
    /** Rank of the loop of the gale. */
    private static final int GALE = 3;
    /** Frames in which a storm comes, then throws two lightnings and lets their thunder come. */
    private static final int STORM = 60 * 24;
    /** Frames without a light from which a flash is another lightning: more than the pause between its two flashes. */
    private static final int APART = 60;
    /** Bytes of the header of a sound file. */
    private static final int HEADER = 44;
    /** Bytes of a frame of a sound, one channel of 16 bits. */
    private static final int FRAME = 2;

    /** The numbers of frames of the thunders, which no other sound of the game has. */
    private final Set<Integer> thunders = new HashSet<>();
    /** The game. */
    private FellRig rig;

    /**
     * Creates the game, the menu shown.
     */
    @BeforeEach
    void create()
    {
        rig = new FellRig();
        for (int i = 1; i <= 3; i++)
        {
            try (InputStream input = Assets.createResources().open(new ResourceKey("sounds/thunder-" + i + ".wav")))
            {
                thunders.add(Integer.valueOf((input.readAllBytes().length - HEADER) / FRAME));
            }
            catch (final IOException exception)
            {
                throw new UncheckedIOException(exception);
            }
        }
    }

    /**
     * Releases the game.
     */
    @AfterEach
    void close()
    {
        rig.close();
    }

    /**
     * Chooses a weather and shows the duel behind the menu, or starts a match of the computer against itself in it.
     *
     * @param weather The weather.
     * @param match {@code true} for a match.
     */
    private void show(Weather weather, boolean match)
    {
        rig.getGame().getSettings().cycleWeather(weather.ordinal());
        rig.getGame().getAttract().applyWeather();
        if (match)
        {
            rig.getGame().getSettings().cycleMode(Mode.CPU_VS_CPU.ordinal());
            rig.play();
        }
    }

    /**
     * Returns the voice of a loop.
     *
     * @param rank The rank of the loop.
     * @return The voice.
     */
    private int getVoice(int rank)
    {
        return rig.getAudio().getStreamVoices().get(rank).intValue();
    }

    /**
     * Returns the gain a loop is heard with.
     *
     * @param rank The rank of the loop.
     * @return The gain, {@code 0} while it is paused.
     */
    private double getGain(int rank)
    {
        return rig.getAudio().isPaused(getVoice(rank)) ? 0.0 : rig.getAudio().getGain(getVoice(rank));
    }

    /**
     * Counts the thunders played.
     *
     * @return The number of thunders since the game started.
     */
    private int countThunders()
    {
        int count = 0;
        for (final PcmBuffer buffer : rig.getAudio().getPlayed())
        {
            count += thunders.contains(Integer.valueOf(buffer.getFrames())) ? 1 : 0;
        }
        return count;
    }

    /**
     * Tells whether a lightning lights the soldiers: its light has its own color, whatever the hour.
     *
     * @return {@code true} during a flash.
     */
    private boolean isLit()
    {
        final int tint = rig.getGame().getStage().getFigureTint();
        final double blue = tint & 0xFF;
        final double red = (tint >> 16 & 0xFF) / blue;
        final double green = (tint >> 8 & 0xFF) / blue;
        return Math.abs(red - 0.74) < 0.012 && Math.abs(green - 0.87) < 0.012;
    }

    /**
     * In a storm the rain and the gale rise, and each lightning has its thunder, once, after it.
     *
     * @param match {@code true} for a match, {@code false} for the duel behind the menu.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        false, true
    })
    void testStorm(boolean match)
    {
        show(Weather.STORM, match);
        int lightnings = 0;
        int dark = APART;
        for (int i = 0; i < STORM || dark < 2 * APART + 10; i++)
        {
            rig.frames(1);
            if (isLit())
            {
                lightnings += dark >= APART ? 1 : 0;
                dark = 0;
            }
            dark++;
            assertTrue(countThunders() <= lightnings, "A thunder without its lightning");
        }

        assertTrue(lightnings > 0);
        assertEquals(lightnings, countThunders());
        assertTrue(getGain(RAIN) > 0.0);
        assertTrue(getGain(GALE) > 0.0);
    }

    /**
     * Under a clear sky and in a fog neither loop is heard and no thunder comes.
     *
     * @param weather The weather.
     * @param match {@code true} for a match, {@code false} for the duel behind the menu.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "CLEAR, false", "CLEAR, true", "FOG, false", "FOG, true"
    })
    void testQuiet(Weather weather, boolean match)
    {
        show(weather, match);
        for (int i = 0; i < STORM; i += APART)
        {
            rig.frames(APART);
            assertEquals(0.0, getGain(RAIN));
            assertEquals(0.0, getGain(GALE));
        }

        assertEquals(0, countThunders());
    }

    /**
     * In a dust the gale rises alone, without rain nor thunder.
     *
     * @param match {@code true} for a match, {@code false} for the duel behind the menu.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        false, true
    })
    void testDust(boolean match)
    {
        show(Weather.DUST, match);
        rig.frames(APART * 6);
        for (int i = 0; i < STORM; i += APART)
        {
            rig.frames(APART);
            assertTrue(getGain(GALE) > 0.0);
            assertEquals(0.0, getGain(RAIN));
        }

        assertEquals(0, countThunders());
    }

    /**
     * A pause muffles the rain and holds the storm: no thunder comes until it ends. Left for a clear menu, the rain
     * fades away.
     */
    @Test
    void testPause()
    {
        show(Weather.STORM, true);
        rig.frames(APART * 6);
        final double clear = rig.getAudio().getLowPass(getVoice(RAIN));
        final double gain = getGain(RAIN);
        assertTrue(gain > 0.0);

        rig.tap(Key.P);
        final int count = countThunders();
        rig.frames(STORM);
        assertNotEquals(clear, rig.getAudio().getLowPass(getVoice(RAIN)));
        assertEquals(gain, getGain(RAIN), 0.05);
        assertEquals(count, countThunders());
        rig.tap(Key.P);
        assertEquals(clear, rig.getAudio().getLowPass(getVoice(RAIN)));

        rig.getGame().getSettings().cycleWeather(Weather.CLEAR.ordinal() - Weather.STORM.ordinal());
        rig.tap(Key.ESCAPE);
        rig.tap(Key.ESCAPE);
        rig.frames(APART * 2);
        assertFalse(rig.getGame().getScenes().getActive() instanceof PlayScene);
        assertEquals(0.0, getGain(RAIN));
        assertEquals(0.0, getGain(GALE));
    }
}
