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

/**
 * Reads the stream of a long sound as a backend whose decoding is never late (ADR-0045, ADR-0473).
 *
 * <p>
 * The stream of a {@link LongSound} is decoded by the decoder thread of its loader and gives silence when it is read
 * faster. A test has no clock to slow its reads down, so the pump decodes what is missing on the calling thread before
 * and after each read: the frames read are those of the sound, and what is ahead is the same, whatever the decoder
 * thread did meanwhile. Used by {@link
 * FakeAudioBackend}; published in the {@code audio-api} test JAR for the tests that read a stream themselves.
 * </p>
 *
 * @since 11.0.0
 */
public final class StreamPump
{
    /**
     * Reads the next frames of a stream, without the silence of a late decoding.
     *
     * @param stream The stream.
     * @param target The array receiving the interleaved samples.
     * @param offset The index in {@code target} of the first sample written.
     * @param frames The number of frames wanted (not negative).
     * @return The number of frames written: {@code frames} until the end of the sound, fewer at its end, then
     *         {@code 0}.
     */
    public static int read(PcmStream stream, short[] target, int offset, int frames)
    {
        final int read;
        if (stream instanceof final StreamBuffer buffer)
        {
            read = readDecoded(buffer, target, offset, frames);
        }
        else
        {
            read = stream.read(target, offset, frames);
        }
        return read;
    }

    /**
     * Reads the next frames of a buffer, never more at once than it holds.
     *
     * @param buffer The buffer.
     * @param target The array receiving the interleaved samples.
     * @param offset The index in {@code target} of the first sample written.
     * @param frames The number of frames wanted.
     * @return The number of frames written.
     */
    private static int readDecoded(StreamBuffer buffer, short[] target, int offset, int frames)
    {
        final int channels = buffer.getFormat().channels();
        int done = 0;
        boolean ended = false;
        while (done < frames && !ended)
        {
            buffer.fill();
            final int asked = Math.clamp(buffer.getBufferedFrames(), 1, frames - done);
            final int count = buffer.read(target, offset + done * channels, asked);
            done += count;
            ended = count < asked;
            // The decoder thread then has nothing left to do: what is decoded and opened ahead does not depend on it.
            buffer.fill();
        }
        return done;
    }

    /**
     * Private constructor.
     */
    private StreamPump()
    {
        throw new UnsupportedOperationException();
    }
}
