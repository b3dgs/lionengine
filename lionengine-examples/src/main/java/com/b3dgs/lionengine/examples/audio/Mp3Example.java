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
package com.b3dgs.lionengine.examples.audio;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioDecoders;
import com.b3dgs.lionengine.audio.LongSound;
import com.b3dgs.lionengine.audio.LongSoundLoader;
import com.b3dgs.lionengine.audio.codec.mp3.Mp3Decoder;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Plays an MP3 file: the music of a level, streamed and looped (REQ-AUDIO-002, REQ-AUDIO-011, ADR-0596).
 *
 * <p>
 * MP3 is decoded by {@link Mp3Decoder} of {@code audio-codec-mp3}, code of the engine without any library, the same on
 * the desktop, on Android, on iOS and in a web page. The game registers it once for the {@code mp3} extension in its
 * {@link AudioDecoders}; it serves the short sounds too, as the OGG Vorbis decoder of {@link OggVorbisExample} does. A
 * file whose encoder wrote its delay and its padding, as LAME and ffmpeg do, loops without gap: the silence the format
 * adds at both ends is removed.
 * </p>
 *
 * @since 11.0.0
 */
public final class Mp3Example
{
    /** Extension of the MP3 files. */
    public static final String MP3 = "mp3";
    /** Key of the music of the level, in the game data. */
    public static final ResourceKey MUSIC = new ResourceKey("music/level.mp3");

    /**
     * Private constructor.
     */
    private Mp3Example()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Registers the MP3 decoder, as the game does once at its start.
     *
     * @return The decoders, for both the short-sound cache and the long-sound loader of the game.
     */
    public static AudioDecoders createDecoders()
    {
        final AudioDecoders decoders = new AudioDecoders();
        decoders.set(MP3, new Mp3Decoder());
        return decoders;
    }

    /**
     * Enters the level: streams its music, looping, and plays it.
     *
     * @param loader The long-sound loader, with the decoders of {@link #createDecoders()}, over the game data holding
     *            {@link #MUSIC}.
     * @param audio The audio system.
     * @return The music, playing; the level releases it when it exits, which stops it.
     */
    public static LongSound enter(LongSoundLoader loader, Audio audio)
    {
        final LongSound music = loader.stream(MUSIC);
        music.setLooping(true);
        audio.play(music);
        return music;
    }
}
