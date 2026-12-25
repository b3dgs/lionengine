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
package com.b3dgs.lionengine.showcase.fell.app.audio;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioDecoders;
import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.LongSound;
import com.b3dgs.lionengine.audio.LongSoundLoader;
import com.b3dgs.lionengine.audio.codec.ogg.OggVorbisDecoder;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The loops of the game, streamed from their files: the music, the wind over the moor, always on, the rain and the
 * gale, which follow the weather, and the battle that two armies fight far behind the duel (ADR-0504). All are on the
 * group of the music, so that its volume and its filter act on them. A loop whose file is missing or broken stays
 * silent.
 *
 * <p>
 * The loops are opened together, on the thread that attaches the output: no file is opened while the game runs. Those
 * of the weather and of the battle are paused while they are not heard, and go on from there. The rain is kept low: its
 * noise covers the same pitches as the steps and the blades in the air, which are still heard through a storm. The
 * battle is a murmur under the music, which a storm covers in part.
 * </p>
 */
final class Ambience
{
    /** Gain of the music, under the effects. */
    static final double MUSIC_GAIN = 0.55;
    /** Gain of the wind, under the music. */
    static final double WIND_GAIN = 0.5;
    /** Gain of the heaviest rain. */
    static final double RAIN_GAIN = 0.22;
    /** Gain of the strongest gale. */
    static final double GALE_GAIN = 0.6;
    /** Gain of the battle at its height, on a calm day. */
    static final double BATTLE_GAIN = 0.2;
    /** Part of the battle that the strongest rain or gale covers. */
    static final double COVER = 0.4;
    /** Strength of the wind under which there is no gale: the wind that is always on is enough. */
    static final double CALM = 0.1;
    /** Change of the strength of the weather in a step at most: a storm rises from silence in one second. */
    static final double CHANGE = 1.0 / 60.0;

    /** Change of the strength of the battle in a step at most: it rises from silence in two seconds. */
    static final double BATTLE_CHANGE = 1.0 / 120.0;

    /** Extension of the files. */
    private static final String EXTENSION = "ogg";
    /** Rank of the loop of the rain. */
    private static final int RAIN = 2;
    /** Rank of the loop of the gale. */
    private static final int GALE = 3;
    /** Rank of the loop of the battle. */
    private static final int BATTLE = 4;
    /** How much sooner a light rain is heard than its strength tells. */
    private static final double DRIZZLE = 0.6;
    /** Files of the loops: the music, the wind, the rain, the gale, the battle. */
    private static final ResourceKey[] FILES =
    {
        new ResourceKey("sounds/music.ogg"), new ResourceKey("sounds/wind.ogg"), new ResourceKey("sounds/rain.ogg"),
        new ResourceKey("sounds/gale.ogg"), new ResourceKey("sounds/battle.ogg")
    };

    /** The loops. */
    private final LongSound[] loops = new LongSound[FILES.length];
    /** Cause of a loop whose file is missing or broken, {@code null} for the others. */
    private final RuntimeException[] failures = new RuntimeException[FILES.length];
    /** {@code true} for a loop that is not heard now. */
    private final boolean[] silent = new boolean[FILES.length];
    /** Strength of the rain heard. */
    private double rainHeard;
    /** Strength of the gale heard. */
    private double galeHeard;
    /** Strength of the battle heard. */
    private double battleHeard;
    /** {@code true} once the game asked for the loops. */
    private boolean wanted;
    /** {@code true} once the loops are released: they are not started again. */
    private boolean released;

    /**
     * Creates the loops; their files are opened when they start.
     *
     * @param resources The resources of the game.
     */
    Ambience(Resources resources)
    {
        final AudioDecoders decoders = new AudioDecoders();
        decoders.set(EXTENSION, new OggVorbisDecoder());
        final LongSoundLoader loader = new LongSoundLoader(resources, decoders);
        for (int i = 0; i < loops.length; i++)
        {
            loops[i] = loader.stream(FILES[i]);
            loops[i].setLooping(true);
        }
        loops[0].setGain(MUSIC_GAIN);
        loops[1].setGain(WIND_GAIN);
        hear(RAIN, 0.0);
        hear(GALE, 0.0);
        hear(BATTLE, 0.0);
    }

    /**
     * Starts the loops that do not play; those of the weather and of the battle wait, paused, until they are heard.
     *
     * @param audio The audio system.
     */
    void start(Audio audio)
    {
        wanted = true;
        for (int i = 0; i < loops.length; i++)
        {
            if (!released && failures[i] == null && !loops[i].isPlaying())
            {
                failures[i] = start(audio, loops[i]);
                if (silent[i])
                {
                    loops[i].pause();
                }
            }
        }
    }

    /**
     * Follows the weather for one step: the strengths heard go toward those given, never at once.
     *
     * @param rainStrength The strength of the rain, brought into {@code [0, 1]}.
     * @param windStrength The strength of the wind, brought into {@code [0, 1]}.
     */
    void setWeather(double rainStrength, double windStrength)
    {
        final double nextRain = approach(rainHeard, Math.clamp(rainStrength, 0.0, 1.0), CHANGE);
        if (Double.compare(nextRain, rainHeard) != 0)
        {
            rainHeard = nextRain;
            hear(RAIN, RAIN_GAIN * rainHeard * (1.0 + DRIZZLE - DRIZZLE * rainHeard));
        }
        final double wind = Math.clamp((windStrength - CALM) / (1.0 - CALM), 0.0, 1.0);
        final double nextGale = approach(galeHeard, wind, CHANGE);
        if (Double.compare(nextGale, galeHeard) != 0)
        {
            galeHeard = nextGale;
            hear(GALE, GALE_GAIN * galeHeard);
        }
        hearBattle();
    }

    /**
     * Follows the battle for one step: the strength heard goes toward the one given, never at once.
     *
     * @param strength The strength of the battle, brought into {@code [0, 1]}.
     */
    void setBattle(double strength)
    {
        battleHeard = approach(battleHeard, Math.clamp(strength, 0.0, 1.0), BATTLE_CHANGE);
        hearBattle();
    }

    /**
     * Gives the battle its gain, less under the rain and the wind heard now.
     */
    private void hearBattle()
    {
        final double gain = BATTLE_GAIN * battleHeard * (1.0 - COVER * Math.max(rainHeard, galeHeard));
        if (Double.compare(gain, loops[BATTLE].getGain()) != 0)
        {
            hear(BATTLE, gain);
        }
    }

    /**
     * Brings a strength nearer to another one by a step.
     *
     * @param from The strength heard.
     * @param to The strength to hear.
     * @param change The largest change of a step.
     * @return The strength of this step.
     */
    private static double approach(double from, double to, double change)
    {
        return from + Math.clamp(to - from, -change, change);
    }

    /**
     * Sets the gain of a loop of the weather or of the battle, paused at {@code 0}.
     *
     * @param loop The rank of the loop.
     * @param gain The gain.
     */
    private void hear(int loop, double gain)
    {
        loops[loop].setGain(gain);
        final boolean mute = gain <= 0.0;
        if (mute != silent[loop])
        {
            silent[loop] = mute;
            if (mute)
            {
                loops[loop].pause();
            }
            else
            {
                loops[loop].resume();
            }
        }
    }

    /**
     * Goes on with another audio system, the loops started again there if the game asked for them.
     *
     * @param audio The audio system.
     */
    void move(Audio audio)
    {
        for (final LongSound loop : loops)
        {
            loop.stop();
        }
        if (wanted)
        {
            start(audio);
        }
    }

    /**
     * Starts a loop.
     *
     * @param audio The audio system.
     * @param loop The loop.
     * @return {@code null}, or the cause if its file is missing or broken: it is not tried again, and the game goes on
     *         without it.
     */
    private static RuntimeException start(Audio audio, LongSound loop)
    {
        RuntimeException failure = null;
        try
        {
            audio.play(loop);
        }
        catch (final ResourceException | AudioDecodingException exception)
        {
            failure = exception;
        }
        return failure;
    }

    /**
     * Stops and releases the loops.
     */
    void release()
    {
        released = true;
        for (final LongSound loop : loops)
        {
            loop.release();
        }
    }
}
