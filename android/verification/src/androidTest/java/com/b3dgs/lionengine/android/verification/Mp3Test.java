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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.InputStream;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.PcmSource;
import com.b3dgs.lionengine.audio.WavDecoder;
import com.b3dgs.lionengine.audio.codec.mp3.Mp3Decoder;

/**
 * Runs the {@code Mp3Decoder} of {@code audio-codec-mp3} on Android API 26 (ADR-0596, REQ-AUDIO-002): files of its JVM
 * tests, assets of the test application, decode entirely and by streaming to their decodings by ffmpeg within one
 * 16-bit step, as on the JVM ({@code Mp3DecoderTest}).
 */
@RunWith(AndroidJUnit4.class)
public final class Mp3Test
{
    /** Folder of the test files in the assets. */
    private static final String FOLDER = "com/b3dgs/lionengine/audio/codec/mp3/";
    /** Largest difference with the reference decoding, in 16-bit steps, as on the JVM. */
    private static final int TOLERANCE = 1;
    /** Frames read at a time when streaming: not a multiple of a frame. */
    private static final int PIECE = 1_000;

    /**
     * Opens a test file of the assets.
     *
     * @param name The file name.
     * @return The stream, owned by the caller.
     * @throws IOException If the asset cannot be opened.
     */
    private static InputStream open(String name) throws IOException
    {
        return InstrumentationRegistry.getInstrumentation().getContext().getAssets().open(FOLDER + name);
    }

    /**
     * Returns the samples of a buffer.
     *
     * @param buffer The buffer.
     * @return The interleaved samples.
     */
    private static short[] samples(PcmBuffer buffer)
    {
        final short[] samples = new short[buffer.getFrames() * buffer.getFormat().channels()];
        buffer.readFrames(0, samples, 0, buffer.getFrames());
        return samples;
    }

    /**
     * Returns the largest difference between two sample arrays of the same length.
     *
     * @param expected The expected samples.
     * @param actual The actual samples.
     * @return The largest difference.
     */
    private static int maxDifference(short[] expected, short[] actual)
    {
        assertEquals(expected.length, actual.length);
        int max = 0;
        for (int i = 0; i < expected.length; i++)
        {
            max = Math.max(max, Math.abs(expected[i] - actual[i]));
        }
        return max;
    }

    /**
     * Checks a file against its reference, decoded entirely and by streaming.
     *
     * @param name The file name, without extension.
     * @param format The expected format.
     * @throws IOException If reading fails.
     */
    private static void check(String name, PcmFormat format) throws IOException
    {
        final Mp3Decoder decoder = new Mp3Decoder();
        final short[] expected;
        try (InputStream input = open(name + ".reference.wav"))
        {
            expected = samples(new WavDecoder().decode(input));
        }
        final PcmBuffer decoded;
        try (InputStream input = open(name + ".mp3"))
        {
            decoded = decoder.decode(input);
        }
        assertEquals(format, decoded.getFormat());
        final int difference = maxDifference(expected, samples(decoded));
        assertTrue(name + ": " + difference, difference <= TOLERANCE);

        final short[] streamed = new short[expected.length];
        try (InputStream input = open(name + ".mp3"))
        {
            final PcmSource source = decoder.open(input);
            assertEquals(format, source.getFormat());
            final int channels = format.channels();
            int frames = 0;
            int read = source.read(streamed, 0, Math.min(PIECE, streamed.length / channels));
            while (read > 0)
            {
                frames += read;
                read = source.read(streamed, frames * channels, Math.min(PIECE, streamed.length / channels - frames));
            }
            assertEquals(decoded.getFrames(), frames);
        }
        assertEquals(0, maxDifference(samples(decoded), streamed));
    }

    /**
     * Creates the test.
     */
    public Mp3Test()
    {
        super();
    }

    /**
     * MPEG-1, MPEG-2 and MPEG-2.5, mono, stereo and intensity stereo decode as on the JVM, entirely and by streaming.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testDecodeAsFfmpeg() throws IOException
    {
        check("mono-22050", new PcmFormat(22_050, PcmFormat.MONO));
        check("mono-11025", new PcmFormat(11_025, PcmFormat.MONO));
        check("intensity-48000", new PcmFormat(48_000, PcmFormat.STEREO));
        check("stereo-44100", new PcmFormat(44_100, PcmFormat.STEREO));
    }
}
