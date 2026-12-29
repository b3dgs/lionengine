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
package com.b3dgs.lionengine.showcase.ridge.app.audio;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioDecoders;
import com.b3dgs.lionengine.audio.LongSound;
import com.b3dgs.lionengine.audio.LongSoundLoader;
import com.b3dgs.lionengine.audio.codec.ogg.OggVorbisDecoder;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The music: one tune, played in a loop from its file from the start of the game to its end.
 */
final class Music
{
    /** Gain of the tune, under the effects. */
    static final double GAIN = 0.6;

    /** The file. */
    private static final ResourceKey FILE = new ResourceKey("sounds/music.ogg");
    /** Extension of the file. */
    private static final String OGG = "ogg";

    /** The tune. */
    private final LongSound tune;

    /**
     * Opens the tune.
     *
     * @param resources The resources of the game.
     */
    Music(Resources resources)
    {
        super();

        final AudioDecoders decoders = new AudioDecoders();
        decoders.set(OGG, new OggVorbisDecoder());
        tune = new LongSoundLoader(resources, decoders).stream(FILE);
        tune.setLooping(true);
        tune.setGain(GAIN);
    }

    /**
     * Starts the tune.
     *
     * @param audio The audio system.
     */
    void start(Audio audio)
    {
        audio.play(tune);
    }

    /**
     * Releases the tune.
     */
    void release()
    {
        tune.release();
    }
}
