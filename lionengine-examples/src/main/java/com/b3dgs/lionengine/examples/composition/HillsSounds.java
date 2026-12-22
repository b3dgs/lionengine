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
package com.b3dgs.lionengine.examples.composition;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.AudioDecoders;
import com.b3dgs.lionengine.audio.LongSound;
import com.b3dgs.lionengine.audio.LongSoundLoader;
import com.b3dgs.lionengine.audio.ShortSound;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.audio.codec.ogg.OggVorbisDecoder;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The sounds of {@link PlatformGameExample}: the jump, the music and the audio system that plays them, on a {@link
 * SilentAudioBackend} until the backend of the platform is attached.
 */
final class HillsSounds
{
    /** Extension of the music. */
    private static final String OGG = "ogg";

    /** The jump sound. */
    private final ShortSound jump;
    /** The music, streamed. */
    private final LongSound music;
    /** The audio system, silent until attached. */
    private Audio audio = new Audio(new SilentAudioBackend());

    /**
     * Loads the sounds.
     *
     * @param resources The resources of the example.
     */
    HillsSounds(Resources resources)
    {
        super();

        final AudioDecoders decoders = new AudioDecoders();
        decoders.set(OGG, new OggVorbisDecoder());
        jump = new ShortSoundCache(resources, decoders).load(HillsFiles.JUMP);
        music = new LongSoundLoader(resources, decoders).stream(HillsFiles.MUSIC);
        music.setLooping(true);
    }

    /**
     * Creates the audio system on the backend of the platform.
     *
     * @param backend The audio backend.
     * @return The audio system.
     */
    Audio attach(AudioBackend backend)
    {
        audio = new Audio(backend);
        return audio;
    }

    /**
     * Returns the audio system.
     *
     * @return The audio system, never {@code null}.
     */
    Audio getAudio()
    {
        return audio;
    }

    /**
     * Returns the music.
     *
     * @return The music, looping.
     */
    LongSound getMusic()
    {
        return music;
    }

    /**
     * Plays the jump.
     */
    void playJump()
    {
        audio.play(jump);
    }

    /**
     * Releases the sounds.
     */
    void release()
    {
        music.release();
        jump.release();
    }
}
