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
package com.b3dgs.lionengine.audio.codec.sc68;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.sc68.Sc68;

/**
 * The steps both decoders share: reading the file within its byte limit, checking the arguments, and decoding a track
 * entirely in blocks within the frame limit (ADR-0358).
 */
final class Sc68Decoding
{
    /** Size of the read buffer. */
    private static final int READ_BUFFER = 8192;

    /**
     * Checks the sample rate and frame limit of a decoder.
     *
     * @param sampleRate The output rate in Hz.
     * @param maxFrames The frame limit.
     * @throws IllegalArgumentException If the rate is outside the range of sc68, or the limit is not positive.
     */
    static void checkSettings(int sampleRate, int maxFrames)
    {
        if (sampleRate < Sc68.RATE_MIN || sampleRate > Sc68.RATE_MAX)
        {
            throw new IllegalArgumentException("Sample rate out of [" + Sc68.RATE_MIN + ", " + Sc68.RATE_MAX + "]: "
                                               + sampleRate);
        }
        if (maxFrames <= 0)
        {
            throw new IllegalArgumentException("Frame limit not positive: " + maxFrames);
        }
    }

    /**
     * Checks a track or subsong number.
     *
     * @param track The track, from 1.
     * @throws IllegalArgumentException If the track is below 1.
     */
    static void checkTrack(int track)
    {
        if (track < 1)
        {
            throw new IllegalArgumentException("Track below 1: " + track);
        }
    }

    /**
     * Reads a whole file, refusing it above a size.
     *
     * @param input The stream, read to its end and not closed.
     * @param maxBytes The largest accepted size, in bytes.
     * @param kind The kind of file, for the messages.
     * @return The bytes.
     * @throws IOException If reading fails.
     * @throws AudioDecodingException If the file is empty or larger than the limit.
     * @throws IllegalArgumentException If {@code input} is {@code null}.
     */
    static byte[] readAll(InputStream input, int maxBytes, String kind) throws IOException
    {
        if (input == null)
        {
            throw new IllegalArgumentException("Input must not be null");
        }
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        final byte[] buffer = new byte[READ_BUFFER];
        int read = input.read(buffer);
        while (read >= 0)
        {
            if (output.size() + read > maxBytes)
            {
                throw new AudioDecodingException(kind + " file of more than " + maxBytes + " bytes refused");
            }
            output.write(buffer, 0, read);
            read = input.read(buffer);
        }
        if (output.size() == 0)
        {
            throw new AudioDecodingException("Empty " + kind + " file");
        }
        return output.toByteArray();
    }

    /**
     * Decodes a track entirely, in blocks of at most {@link Sc68Decoder#BLOCK_FRAMES} frames each allocated only within
     * the frame limit, then copied into the buffer. The native decoder is released before returning.
     *
     * @param source The source of the track.
     * @param maxFrames The frame limit.
     * @return The samples of the track.
     * @throws AudioDecodingException If the track has more frames than the limit, or the emulation fails.
     */
    static PcmBuffer decode(Sc68Source source, int maxFrames)
    {
        try (source)
        {
            final PcmFormat format = source.getFormat();
            final int channels = format.channels();
            final List<short[]> blocks = new ArrayList<>();
            int frames = 0;
            boolean more = true;
            while (more)
            {
                final int wanted = Math.min(Sc68Decoder.BLOCK_FRAMES, maxFrames - frames);
                if (wanted == 0)
                {
                    checkEnded(source, channels, maxFrames);
                    more = false;
                }
                else
                {
                    final short[] block = new short[wanted * channels];
                    final int read = source.read(block, 0, wanted);
                    blocks.add(block);
                    frames += read;
                    more = read == wanted;
                }
            }
            final short[] samples = new short[frames * channels];
            int copied = 0;
            for (final short[] block : blocks)
            {
                final int length = Math.min(block.length, samples.length - copied);
                System.arraycopy(block, 0, samples, copied, length);
                copied += length;
            }
            return new PcmBuffer(format, samples);
        }
    }

    /**
     * Checks that a source has no frame left, once the frame limit is reached.
     *
     * @param source The source.
     * @param channels The channel count.
     * @param maxFrames The frame limit.
     * @throws AudioDecodingException If a frame more decodes.
     */
    private static void checkEnded(Sc68Source source, int channels, int maxFrames)
    {
        if (source.read(new short[channels], 0, 1) > 0)
        {
            throw new AudioDecodingException("Music of more than " + maxFrames + " frames refused, limit " + maxFrames);
        }
    }

    /**
     * Private constructor.
     */
    private Sc68Decoding()
    {
        throw new UnsupportedOperationException();
    }
}
