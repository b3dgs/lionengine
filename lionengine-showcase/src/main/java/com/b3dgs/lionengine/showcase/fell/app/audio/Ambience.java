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
 * The two loops of the game, streamed from their files: the music and the wind over the moor (ADR-0504). Both are on
 * the group of the music, so that its volume and its filter act on both. A loop whose file is missing or broken stays
 * silent.
 */
final class Ambience
{
    /** Gain of the music, under the effects. */
    static final double MUSIC_GAIN = 0.55;
    /** Gain of the wind, under the music. */
    static final double WIND_GAIN = 0.5;

    /** Extension of the files. */
    private static final String EXTENSION = "ogg";
    /** The music. */
    private static final ResourceKey MUSIC = new ResourceKey("sounds/music.ogg");
    /** The wind. */
    private static final ResourceKey WIND = new ResourceKey("sounds/wind.ogg");

    /** The loops. */
    private final LongSound[] loops;
    /** {@code true} for a loop that can be played. */
    private final boolean[] able;
    /** {@code true} once the game asked for them. */
    private boolean wanted;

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
        loops = new LongSound[]
        {
            loader.stream(MUSIC), loader.stream(WIND)
        };
        able = new boolean[]
        {
            true, true
        };
        loops[0].setGain(MUSIC_GAIN);
        loops[1].setGain(WIND_GAIN);
        for (final LongSound loop : loops)
        {
            loop.setLooping(true);
        }
    }

    /**
     * Starts the loops that do not play.
     *
     * @param audio The audio system.
     */
    void start(Audio audio)
    {
        wanted = true;
        for (int i = 0; i < loops.length; i++)
        {
            if (able[i] && !loops[i].isPlaying())
            {
                able[i] = start(audio, loops[i]);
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
     * @return {@code false} if its file is missing or broken: it is not tried again, and the game goes on without it.
     */
    private static boolean start(Audio audio, LongSound loop)
    {
        boolean readable = true;
        try
        {
            audio.play(loop);
        }
        catch (final ResourceException | AudioDecodingException exception)
        {
            readable = false;
        }
        return readable;
    }

    /**
     * Stops and releases the loops.
     */
    void release()
    {
        for (int i = 0; i < loops.length; i++)
        {
            able[i] = false;
            loops[i].release();
        }
    }
}
