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
package com.b3dgs.lionengine.audio;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Checks;

/**
 * Steps shared by the decoders of the codec modules, for the authors of an {@link AudioStreamDecoder}: the checks of a
 * track and of the settings, the reading of a whole file within a byte limit, and the decoding of a {@link PcmSource}
 * entirely within a frame limit (ADR-0066, ADR-0073, ADR-0358, ADR-0359, ADR-0464).
 *
 * <p>
 * With them, a decoder that streams decodes entirely in one line:
 * </p>
 *
 * <pre>
 * return PcmDecoding.readAll(open(input, track), maxFrames, "Music"); </pre>
 *
 * <p>
 * Threads: stateless and thread-safe, as the decoders (ADR-0019).
 * </p>
 *
 * @since 11.0.0
 */
public final class PcmDecoding
{
    /**
     * Default frame limit of the decoders: 1,920,000 frames, 10 s at 192 kHz, 43.5 s at 44.1 kHz: the longest short
     * sound (ADR-0033) at the highest common rate, so 7.68 MB of samples at most in stereo.
     */
    public static final int DEFAULT_MAX_FRAMES = 1_920_000;

    /** Frames of a block: 64 KB of stereo samples. */
    private static final int BLOCK_FRAMES = 16_384;
    /** Size of the read buffer, in bytes. */
    private static final int READ_BUFFER = 8_192;

    /**
     * Checks that a track is a track number.
     *
     * @param track The track.
     * @throws IllegalArgumentException If the track is below 1.
     */
    public static void checkTrack(int track)
    {
        AudioChecks.checkTrack(track);
    }

    /**
     * Checks that a decoder is given settings.
     *
     * @param settings The settings.
     * @return The settings.
     * @throws IllegalArgumentException If the settings are {@code null}.
     */
    public static DecoderSettings checkSettings(DecoderSettings settings)
    {
        Checks.notNull(settings, "Settings");
        return settings;
    }

    /**
     * Reads a whole file, refusing it above a size before holding more.
     *
     * @param input The stream, read to its end and not closed (never {@code null}).
     * @param maxBytes The largest accepted size, in bytes (positive).
     * @param kind The kind of file, starting the messages, for example {@code "SC68"} (never {@code null}).
     * @return The bytes, owned by the caller.
     * @throws IOException If reading fails.
     * @throws AudioDecodingException If the file is empty or larger than the limit.
     * @throws IllegalArgumentException If {@code input} is {@code null}.
     */
    public static byte[] readFile(InputStream input, int maxBytes, String kind) throws IOException
    {
        Checks.notNull(input, "Input");
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        final byte[] buffer = new byte[READ_BUFFER];
        int read = input.read(buffer);
        while (read >= 0)
        {
            if (read > maxBytes - output.size())
            {
                throw new AudioDecodingException(kind + " file of more than " + maxBytes + " bytes refused");
            }
            output.write(buffer, 0, read);
            read = input.read(buffer);
        }
        if (output.size() == 0)
        {
            throw new AudioDecodingException(kind + " file empty");
        }
        return output.toByteArray();
    }

    /**
     * Decodes a source entirely and closes it, whatever happens. It decodes into blocks, each allocated only within the
     * frame limit, then copies them: a source whose length is not known never makes it allocate samples past the limit,
     * and at most twice the samples of the sound are held at once.
     *
     * @param source The source, at the frame to start from; closed before returning (never {@code null}).
     * @param maxFrames The frame limit (positive).
     * @param kind The kind of sound, starting the message of a refusal, for example {@code "Music"} (never {@code
     *            null}).
     * @return The frames of the source, in a new buffer owned by the caller.
     * @throws IOException If reading the stream of the source fails.
     * @throws AudioDecodingException If the data is truncated or corrupted, or the source has more frames than the
     *             limit.
     */
    public static PcmBuffer readAll(PcmSource source, int maxFrames, String kind) throws IOException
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
                final int wanted = Math.min(BLOCK_FRAMES, maxFrames - frames);
                if (wanted == 0)
                {
                    checkEnded(source, maxFrames, kind);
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
            return new PcmBuffer(format, join(blocks, frames * channels));
        }
    }

    /**
     * Checks that a source has no frame left, once the frame limit is reached.
     *
     * @param source The source.
     * @param maxFrames The frame limit.
     * @param kind The kind of sound.
     * @throws IOException If reading fails.
     * @throws AudioDecodingException If a frame more decodes.
     */
    private static void checkEnded(PcmSource source, int maxFrames, String kind) throws IOException
    {
        if (source.read(new short[source.getFormat().channels()], 0, 1) > 0)
        {
            throw new AudioDecodingException(kind + " of more than " + maxFrames + " frames refused, limit "
                                             + maxFrames);
        }
    }

    /**
     * Joins the blocks decoded, each full but the last one.
     *
     * @param blocks The blocks.
     * @param length The samples decoded.
     * @return The samples.
     */
    private static short[] join(List<short[]> blocks, int length)
    {
        final short[] samples = new short[length];
        int copied = 0;
        for (final short[] block : blocks)
        {
            final int count = Math.min(block.length, length - copied);
            System.arraycopy(block, 0, samples, copied, count);
            copied += count;
        }
        return samples;
    }

    /**
     * Private constructor.
     */
    private PcmDecoding()
    {
        throw new UnsupportedOperationException();
    }
}
