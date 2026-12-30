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
package com.b3dgs.lionengine.showcase;

import com.b3dgs.lionengine.audio.AudioDecoders;
import com.b3dgs.lionengine.audio.codec.mp3.Mp3Decoder;
import com.b3dgs.lionengine.audio.codec.ogg.OggVorbisDecoder;

/**
 * The decoders of the music files of the games: OGG Vorbis and MP3, chosen by the extension of the file (ADR-0621).
 */
final class MusicDecoders
{
    /** Extension of an OGG Vorbis music. */
    private static final String OGG = "ogg";
    /** Extension of an MP3 music. */
    private static final String MP3 = "mp3";

    /**
     * Creates the decoders, WAV included.
     *
     * @return The decoders.
     */
    static AudioDecoders create()
    {
        final AudioDecoders decoders = new AudioDecoders();
        decoders.set(OGG, new OggVorbisDecoder());
        decoders.set(MP3, new Mp3Decoder());
        return decoders;
    }

    /**
     * Private constructor.
     */
    private MusicDecoders()
    {
        throw new UnsupportedOperationException();
    }
}
