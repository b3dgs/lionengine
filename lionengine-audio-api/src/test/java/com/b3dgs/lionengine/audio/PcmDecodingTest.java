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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of {@link PcmDecoding}: a source decoded across blocks within its frame limit and always closed, a file read
 * within its byte limit, and the check of a track (ADR-0464).
 */
final class PcmDecodingTest
{
    /** Frames of a block of the implementation. */
    private static final int BLOCK = 16_384;
    /** Kind given to the messages. */
    private static final String KIND = "Test";

    /**
     * A source decodes to its samples whatever its length against the blocks, at its exact limit too, and is closed.
     *
     * @param frames The frames of the source.
     * @throws IOException If reading fails.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, 1, BLOCK - 1, BLOCK, BLOCK + 1, 2 * BLOCK, 40_000
    })
    void testReadAll(int frames) throws IOException
    {
        final CountingSource source = new CountingSource(frames);

        final PcmBuffer buffer = PcmDecoding.readAll(source, Math.max(1, frames), KIND);

        assertTrue(source.closed);
        assertEquals(frames, buffer.getFrames());
        final short[] samples = new short[frames * PcmFormat.STEREO];
        buffer.readFrames(0, samples, 0, frames);
        for (int i = 0; i < samples.length; i++)
        {
            assertEquals((short) i, samples[i]);
        }
    }

    /**
     * One frame above the limit is refused, the message starting with the kind, and the source is closed.
     */
    @Test
    void testReadAllLimit()
    {
        final CountingSource source = new CountingSource(BLOCK + 1);

        final AudioDecodingException exception = assertThrows(AudioDecodingException.class,
                                                              () -> PcmDecoding.readAll(source, BLOCK, KIND));

        assertTrue(exception.getMessage().startsWith(KIND), exception::getMessage);
        assertTrue(source.closed);
    }

    /**
     * A source that fails is closed and its failure raised.
     */
    @Test
    void testReadAllFailure()
    {
        final CountingSource source = new CountingSource(10);
        source.failing = true;

        assertThrows(IOException.class, () -> PcmDecoding.readAll(source, 100, KIND));

        assertTrue(source.closed);
    }

    /**
     * A file is read whole up to its limit, included, and not closed; an empty and a larger one are refused.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testReadFile() throws IOException
    {
        final byte[] bytes = new byte[20_000];
        bytes[19_999] = 7;
        final boolean[] closed = new boolean[1];
        final InputStream input = new ByteArrayInputStream(bytes)
        {
            @Override
            public void close()
            {
                closed[0] = true;
            }
        };

        assertArrayEquals(bytes, PcmDecoding.readFile(input, bytes.length, KIND));
        assertFalse(closed[0]);
        final InputStream larger = new ByteArrayInputStream(bytes);
        final AudioDecodingException tooLarge = assertThrows(AudioDecodingException.class,
                                                             () -> PcmDecoding.readFile(larger, 19_999, KIND));
        assertTrue(tooLarge.getMessage().startsWith(KIND), tooLarge::getMessage);
        final InputStream empty = InputStream.nullInputStream();
        assertThrows(AudioDecodingException.class, () -> PcmDecoding.readFile(empty, 10, KIND));
        assertThrows(IllegalArgumentException.class, () -> PcmDecoding.readFile(null, 10, KIND));
    }

    /**
     * Tracks are numbered from 1.
     */
    @Test
    void testCheckTrack()
    {
        assertDoesNotThrow(() -> PcmDecoding.checkTrack(1));
        assertThrows(IllegalArgumentException.class, () -> PcmDecoding.checkTrack(0));
    }

    /**
     * Stereo source of a number of frames whose samples count up.
     */
    private static final class CountingSource implements PcmSource
    {
        /** The frames. */
        private final int frames;
        /** The frames read. */
        private int read;
        /** {@code true} to fail at the read. */
        private boolean failing;
        /** {@code true} once closed. */
        private boolean closed;

        /**
         * Creates the source.
         *
         * @param frames The frames.
         */
        CountingSource(int frames)
        {
            this.frames = frames;
        }

        @Override
        public PcmFormat getFormat()
        {
            return new PcmFormat(8_000, PcmFormat.STEREO);
        }

        @Override
        public int read(short[] target, int offset, int count) throws IOException
        {
            if (failing)
            {
                throw new IOException("Injected");
            }
            final int copied = Math.min(count, frames - read);
            for (int i = 0; i < copied * PcmFormat.STEREO; i++)
            {
                target[offset + i] = (short) (read * PcmFormat.STEREO + i);
            }
            read += copied;
            return copied;
        }

        @Override
        public void close()
        {
            closed = true;
        }
    }
}
