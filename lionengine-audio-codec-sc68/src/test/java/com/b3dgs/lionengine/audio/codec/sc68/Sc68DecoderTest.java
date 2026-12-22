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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.DecoderSettings;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmDecoding;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.PcmSource;
import com.b3dgs.sc68.Sc68;

/**
 * Tests of {@link Sc68Decoder} and of its sources (ADR-0358): tracks, rates, refused files and arguments, reading in
 * pieces, the end of a track and the release of the native decoders.
 */
final class Sc68DecoderTest
{
    /** Half the frames of the tone at 44,100 Hz: track 2, or track 1 at 22,050 Hz. */
    private static final int HALF = Sc68TestMusic.TONE_FRAMES / 2;

    /**
     * The default decoder plays track 1 once at 44,100 Hz, stereo; track 1 is a tone of about 259 Hz on the left.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testTrack1() throws IOException
    {
        final Sc68Decoder decoder = new Sc68Decoder();
        assertEquals(DecoderSettings.DEFAULT_SAMPLE_RATE, decoder.getSampleRate());
        assertEquals(PcmDecoding.DEFAULT_MAX_FRAMES, decoder.getMaxFrames());

        final PcmBuffer buffer = decoder.decode(Sc68TestMusic.input(Sc68TestMusic.tone()));

        assertEquals(new PcmFormat(Sc68TestMusic.RATE, PcmFormat.STEREO), buffer.getFormat());
        assertEquals(Sc68TestMusic.TONE_FRAMES, buffer.getFrames());
        final int changes = Sc68TestMusic.signChanges(Sc68TestMusic.samples(buffer));
        assertTrue(changes > 2 * 2 * 250 && changes < 2 * 2 * 270, String.valueOf(changes));
    }

    /**
     * Another track, given to the decoder per sound (ADR-0359), and another rate change the frames.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testTrackAndRate() throws IOException
    {
        final Sc68Decoder decoder = new Sc68Decoder();
        final PcmBuffer track2 = decoder.decode(Sc68TestMusic.input(Sc68TestMusic.tone()), 2);
        final DecoderSettings half = new DecoderSettings(Sc68TestMusic.RATE / 2, PcmDecoding.DEFAULT_MAX_FRAMES);
        final PcmBuffer slow = new Sc68Decoder(half).decode(Sc68TestMusic.input(Sc68TestMusic.tone()));
        int frames = 0;
        try (PcmSource source = decoder.open(Sc68TestMusic.input(Sc68TestMusic.tone()), 2))
        {
            final short[] target = new short[Sc68TestMusic.TONE_FRAMES * PcmFormat.STEREO];
            frames = source.read(target, 0, Sc68TestMusic.TONE_FRAMES);
        }

        assertEquals(HALF, track2.getFrames());
        assertEquals(HALF, frames);
        assertEquals(Sc68TestMusic.RATE / 2, slow.getFormat().sampleRate());
        assertEquals(HALF, slow.getFrames());
    }

    /**
     * A track the file does not have or below 1, a truncated SC68 file, data sc68 does not load, an empty file and a
     * file above the size limit are refused.
     */
    @Test
    void testRefusedFiles()
    {
        final byte[] tone = Sc68TestMusic.tone();
        final Sc68Decoder decoder = new Sc68Decoder();
        final ByteArrayInputStream toneInput = Sc68TestMusic.input(tone);
        final ByteArrayInputStream header = Sc68TestMusic.input(Arrays.copyOf(tone, 60));
        final ByteArrayInputStream truncated = Sc68TestMusic.input(Arrays.copyOf(tone, tone.length - 10));
        final ByteArrayInputStream garbage = Sc68TestMusic.input(new byte[100]);
        final ByteArrayInputStream empty = Sc68TestMusic.input(new byte[0]);
        final ByteArrayInputStream big = Sc68TestMusic.input(new byte[Sc68Decoder.MAX_FILE_BYTES + 1]);

        assertThrows(AudioDecodingException.class, () -> decoder.open(toneInput, 3));
        final ByteArrayInputStream toneAgain = Sc68TestMusic.input(tone);
        assertThrows(AudioDecodingException.class, () -> decoder.decode(toneAgain, 3));
        assertThrows(IllegalArgumentException.class, () -> decoder.open(toneInput, 0));
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(toneInput, 0));
        assertThrows(AudioDecodingException.class, () -> decoder.open(header));
        assertThrows(AudioDecodingException.class, () -> decoder.open(truncated));
        assertThrows(AudioDecodingException.class, () -> decoder.open(garbage));
        assertThrows(AudioDecodingException.class, () -> decoder.open(empty));
        assertThrows(AudioDecodingException.class, () -> decoder.open(big));
        assertThrows(IllegalArgumentException.class, () -> decoder.open(null));
    }

    /**
     * {@code null} settings are refused; the rates of the settings are those sc68 plays.
     */
    @Test
    void testRefusedSettings()
    {
        final DecoderSettings lowest = new DecoderSettings(8_000, 1);
        final DecoderSettings highest = new DecoderSettings(96_000, 1);

        assertThrows(IllegalArgumentException.class, () -> new Sc68Decoder(null));
        assertEquals(Sc68.RATE_MIN, DecoderSettings.MIN_SAMPLE_RATE);
        assertEquals(Sc68.RATE_MAX, DecoderSettings.MAX_SAMPLE_RATE);
        assertEquals(8_000, new Sc68Decoder(lowest).getSampleRate());
        assertEquals(96_000, new Sc68Decoder(highest).getSampleRate());
    }

    /**
     * A source read in pieces gives the samples of the whole decoding, then 0 frames once ended; reading 0 frames
     * reads nothing.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testPieces() throws IOException
    {
        final short[] expected = Sc68TestMusic.samples(new Sc68Decoder().decode(Sc68TestMusic.input(Sc68TestMusic.tone())));
        final PcmSource source = new Sc68Decoder().open(Sc68TestMusic.input(Sc68TestMusic.tone()));
        final short[] samples = new short[expected.length + 2 * 777];

        assertEquals(0, source.read(samples, 0, 0));
        int frames = 0;
        int read;
        do
        {
            read = source.read(samples, frames * 2, 777);
            frames += read;
        }
        while (read == 777);

        assertEquals(Sc68TestMusic.TONE_FRAMES, frames);
        assertArrayEquals(expected, Arrays.copyOf(samples, expected.length));
        assertEquals(0, source.read(samples, 0, 100));
    }

    /**
     * A source refuses a {@code null} target, negative values and a range past its target; closing twice does
     * nothing, and a closed source refuses to be read.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testReadArguments() throws IOException
    {
        final Sc68Source source = (Sc68Source) new Sc68Decoder().open(Sc68TestMusic.input(Sc68TestMusic.tone()));
        final short[] target = new short[20];

        assertThrows(IllegalArgumentException.class, () -> source.read(null, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> source.read(target, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> source.read(target, 0, -1));
        assertThrows(IllegalArgumentException.class, () -> source.read(target, 2, 10));
        assertEquals(10, source.read(target, 0, 10));
        source.close();
        source.close();
        assertThrows(IllegalStateException.class, () -> source.read(target, 0, 10));
    }

    /**
     * A source closed before the end of its track releases its native decoder at once: many sources opened and closed
     * one after the other play from their first frame, and a closed source refuses to be read (ADR-0359).
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testClosedBeforeEnd() throws IOException
    {
        final Sc68Decoder decoder = new Sc68Decoder();
        final byte[] tone = Sc68TestMusic.tone();
        final short[] first = new short[20];
        final short[] target = new short[20];
        try (PcmSource source = decoder.open(Sc68TestMusic.input(tone)))
        {
            assertEquals(10, source.read(first, 0, 10));
        }
        for (int i = 0; i < 100; i++)
        {
            final PcmSource source = decoder.open(Sc68TestMusic.input(tone));
            assertEquals(10, source.read(target, 0, 10));
            assertArrayEquals(first, target);
            source.close();
            assertThrows(IllegalStateException.class, () -> source.read(target, 0, 10));
        }
    }
}
