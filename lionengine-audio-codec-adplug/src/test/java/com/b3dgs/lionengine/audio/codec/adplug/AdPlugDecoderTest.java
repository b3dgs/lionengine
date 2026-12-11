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
package com.b3dgs.lionengine.audio.codec.adplug;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.PcmSource;

/**
 * Tests of {@link AdPlugDecoder} and of its sources (ADR-0360): formats by extension, emulators, subsongs, companion
 * files, rates, refused files and arguments, reading in pieces, the end of a subsong and the release of the native
 * decoders.
 */
final class AdPlugDecoderTest
{
    /** Frames of subsong 1 of the D00 song at 44,100 Hz. */
    private static final int D00_FIRST = 85_680;
    /** Frames of subsong 2 of the D00 song at 44,100 Hz. */
    private static final int D00_SECOND = 25_200;
    /** Frames of the KSM song at 44,100 Hz. */
    private static final int KSM_FRAMES = 37_485;
    /** A peak the tone passes: the instrument sounds. */
    private static final int AUDIBLE = 1_000;
    /** The extension of the tone. */
    private static final String DRO = "dro";

    /**
     * Creates a decoder of the KSM song.
     *
     * @param companions The companion files.
     * @return The decoder.
     */
    private static AdPlugDecoder ksm(Map<String, byte[]> companions)
    {
        return new AdPlugDecoder("ksm",
                                 companions,
                                 AdPlugEmulator.NUKED,
                                 AdPlugDecoder.DEFAULT_SAMPLE_RATE,
                                 AdPlugDecoder.DEFAULT_MAX_FRAMES);
    }

    /**
     * Creates a decoder of the tone.
     *
     * @param emulator The emulator.
     * @param rate The sample rate.
     * @return The decoder.
     */
    private static AdPlugDecoder dro(AdPlugEmulator emulator, int rate)
    {
        return new AdPlugDecoder(DRO, Collections.emptyMap(), emulator, rate, AdPlugDecoder.DEFAULT_MAX_FRAMES);
    }

    /**
     * The default decoder plays the DRO tone once on Nuked OPL3 at 44,100 Hz, stereo, the same samples each time.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testTone() throws IOException
    {
        final AdPlugDecoder decoder = new AdPlugDecoder("DRO");
        assertEquals(DRO, decoder.getExtension());
        assertEquals(AdPlugEmulator.NUKED, decoder.getEmulator());
        assertEquals(AdPlugDecoder.DEFAULT_SAMPLE_RATE, decoder.getSampleRate());
        assertEquals(AdPlugDecoder.DEFAULT_MAX_FRAMES, decoder.getMaxFrames());

        final PcmBuffer buffer = decoder.decode(AdPlugTestMusic.input(AdPlugTestMusic.tone()));
        final short[] again = AdPlugTestMusic.samples(decoder.decode(AdPlugTestMusic.input(AdPlugTestMusic.tone())));

        assertEquals(new PcmFormat(AdPlugTestMusic.RATE, PcmFormat.STEREO), buffer.getFormat());
        assertEquals(AdPlugTestMusic.TONE_FRAMES, buffer.getFrames());
        assertTrue(AdPlugTestMusic.peak(AdPlugTestMusic.samples(buffer)) > AUDIBLE);
        assertArrayEquals(AdPlugTestMusic.samples(buffer), again);
    }

    /**
     * Woody OPL plays the tone for the same length, with other samples; other rates change the frames.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testEmulatorsAndRates() throws IOException
    {
        final short[] nuked = AdPlugTestMusic.samples(dro(AdPlugEmulator.NUKED, AdPlugTestMusic.RATE)
                                                                     .decode(AdPlugTestMusic.input(AdPlugTestMusic.tone())));
        final AdPlugDecoder woody = dro(AdPlugEmulator.WOODY, AdPlugTestMusic.RATE);
        final short[] samples = AdPlugTestMusic.samples(woody.decode(AdPlugTestMusic.input(AdPlugTestMusic.tone())));
        final PcmBuffer slow = dro(AdPlugEmulator.NUKED, AdPlugTestMusic.RATE / 2)
                                                                      .decode(AdPlugTestMusic.input(AdPlugTestMusic.tone()));
        final PcmBuffer low = dro(AdPlugEmulator.WOODY, 8_000).decode(AdPlugTestMusic.input(AdPlugTestMusic.tone()));

        assertEquals(AdPlugEmulator.WOODY, woody.getEmulator());
        assertEquals(nuked.length, samples.length);
        assertTrue(AdPlugTestMusic.peak(samples) > AUDIBLE);
        assertFalse(Arrays.equals(nuked, samples));
        assertEquals(AdPlugTestMusic.RATE / 2, slow.getFormat().sampleRate());
        assertEquals(AdPlugTestMusic.TONE_FRAMES / 2, slow.getFrames());
        assertEquals(8_160, low.getFrames());
    }

    /**
     * A subsong is given to the decoder per sound (ADR-0359); the D00 song has two of different lengths.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testSubsongs() throws IOException
    {
        final AdPlugDecoder decoder = new AdPlugDecoder("d00");
        final byte[] song = AdPlugTestMusic.twoSubsongs();
        final PcmBuffer first = decoder.decode(AdPlugTestMusic.input(song));
        final PcmBuffer second = decoder.decode(AdPlugTestMusic.input(song), 2);
        final PcmBuffer streamed = AdPlugTestMusic.stream(decoder.open(AdPlugTestMusic.input(song), 2));
        final ByteArrayInputStream third = AdPlugTestMusic.input(song);

        assertEquals(D00_FIRST, first.getFrames());
        assertEquals(D00_SECOND, second.getFrames());
        assertArrayEquals(AdPlugTestMusic.samples(second), AdPlugTestMusic.samples(streamed));
        assertTrue(AdPlugTestMusic.peak(AdPlugTestMusic.samples(second)) > AUDIBLE);
        assertThrows(AudioDecodingException.class, () -> decoder.open(third, 3));
    }

    /**
     * The KSM song plays with its instrument file, copied at the creation of the decoder; without it, it is refused.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testCompanions() throws IOException
    {
        final byte[] instruments = AdPlugTestMusic.instruments();
        final Map<String, byte[]> companions = new HashMap<>();
        companions.put("INSTS.DAT", instruments);
        final AdPlugDecoder decoder = ksm(companions);
        final short[] expected = AdPlugTestMusic.samples(ksm(AdPlugTestMusic.ksmCompanions())
                                                                                    .decode(AdPlugTestMusic.input(AdPlugTestMusic.ksm())));
        Arrays.fill(instruments, (byte) 0);
        companions.clear();

        final PcmBuffer buffer = decoder.decode(AdPlugTestMusic.input(AdPlugTestMusic.ksm()));
        final AdPlugDecoder alone = new AdPlugDecoder("ksm");
        final ByteArrayInputStream input = AdPlugTestMusic.input(AdPlugTestMusic.ksm());

        assertEquals(KSM_FRAMES, buffer.getFrames());
        assertArrayEquals(expected, AdPlugTestMusic.samples(buffer));
        assertTrue(AdPlugTestMusic.peak(expected) > AUDIBLE);
        assertThrows(AudioDecodingException.class, () -> alone.decode(input));
    }

    /**
     * The extensions are those of AdPlug, lowercase without dot.
     */
    @Test
    void testExtensions()
    {
        final List<String> extensions = AdPlugDecoder.getExtensions();

        for (final String extension : Arrays.asList(DRO, "d00", "ksm", "lds", "rad", "imf", "cmf"))
        {
            assertTrue(extensions.contains(extension), extension);
            assertEquals(extension, new AdPlugDecoder(extension).getExtension());
        }
        assertFalse(extensions.contains(".dro"));
        assertThrows(UnsupportedOperationException.class, () -> extensions.add("abc"));
    }

    /**
     * A subsong below 1, data AdPlug does not play, an empty file and a file above the size limit are refused.
     */
    @Test
    void testRefusedFiles()
    {
        final AdPlugDecoder decoder = new AdPlugDecoder(DRO);
        final ByteArrayInputStream tone = AdPlugTestMusic.input(AdPlugTestMusic.tone());
        final ByteArrayInputStream garbage = AdPlugTestMusic.input(new byte[100]);
        final ByteArrayInputStream header = AdPlugTestMusic.input(Arrays.copyOf(AdPlugTestMusic.tone(), 20));
        final ByteArrayInputStream empty = AdPlugTestMusic.input(new byte[0]);
        final ByteArrayInputStream big = AdPlugTestMusic.input(new byte[AdPlugDecoder.MAX_FILE_BYTES + 1]);

        assertThrows(AudioDecodingException.class, () -> decoder.open(tone, 2));
        assertThrows(IllegalArgumentException.class, () -> decoder.open(tone, 0));
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(tone, 0));
        assertThrows(AudioDecodingException.class, () -> decoder.open(garbage));
        assertThrows(AudioDecodingException.class, () -> decoder.open(header));
        assertThrows(AudioDecodingException.class, () -> decoder.open(empty));
        assertThrows(AudioDecodingException.class, () -> decoder.open(big));
        assertThrows(IllegalArgumentException.class, () -> decoder.open(null));
    }

    /**
     * An extension AdPlug does not play, a rate outside 8,000 to 96,000 Hz, a frame limit that is not positive and a
     * {@code null} emulator are refused.
     */
    @Test
    void testRefusedSettings()
    {
        final int rate = AdPlugTestMusic.RATE;
        final int limit = AdPlugDecoder.DEFAULT_MAX_FRAMES;
        final Map<String, byte[]> none = Collections.emptyMap();
        final AdPlugEmulator nuked = AdPlugEmulator.NUKED;

        assertThrows(IllegalArgumentException.class, () -> new AdPlugDecoder("ogg"));
        assertThrows(IllegalArgumentException.class, () -> new AdPlugDecoder(".dro"));
        assertThrows(IllegalArgumentException.class, () -> new AdPlugDecoder(null));
        assertThrows(IllegalArgumentException.class, () -> new AdPlugDecoder(DRO, none, nuked, 7_999, limit));
        assertThrows(IllegalArgumentException.class, () -> new AdPlugDecoder(DRO, none, nuked, 96_001, limit));
        assertThrows(IllegalArgumentException.class, () -> new AdPlugDecoder(DRO, none, nuked, rate, 0));
        assertThrows(IllegalArgumentException.class, () -> new AdPlugDecoder(DRO, none, null, rate, limit));
        assertEquals(8_000, new AdPlugDecoder(DRO, none, nuked, 8_000, 1).getSampleRate());
        assertEquals(96_000, new AdPlugDecoder(DRO, none, nuked, 96_000, 1).getSampleRate());
    }

    /**
     * Companion files: a {@code null} map, name or file, more than 15 files, an empty name, a name above 255 characters
     * or with a folder, an empty file and a file above the size limit are refused.
     */
    @Test
    void testRefusedCompanions()
    {
        final byte[] data =
        {
            1
        };
        final Map<String, byte[]> many = new HashMap<>();
        for (int i = 0; i <= AdPlugDecoder.MAX_COMPANIONS; i++)
        {
            many.put("file" + i, data);
        }
        final Map<String, byte[]> nullName = new HashMap<>();
        nullName.put(null, data);
        final String longName = "a".repeat(AdPlugDecoder.MAX_NAME + 1);
        final Map<String, byte[]> nullData = new HashMap<>();
        nullData.put("insts.dat", null);
        final byte[] big = new byte[AdPlugDecoder.MAX_FILE_BYTES + 1];

        assertRefused(null);
        assertRefused(many);
        assertRefused(nullName);
        assertRefused(nullData);
        assertRefused(Collections.singletonMap("", data));
        assertRefused(Collections.singletonMap(longName, data));
        assertRefused(Collections.singletonMap("folder/insts.dat", data));
        assertRefused(Collections.singletonMap("folder\\insts.dat", data));
        assertRefused(Collections.singletonMap("insts.dat", new byte[0]));
        assertRefused(Collections.singletonMap("insts.dat", big));
        many.remove("file0");
        assertEquals("ksm", ksm(many).getExtension());
        assertEquals("ksm", ksm(Collections.singletonMap("a".repeat(AdPlugDecoder.MAX_NAME), data)).getExtension());
    }

    /**
     * Checks that companion files are refused.
     *
     * @param companions The companion files.
     */
    private static void assertRefused(Map<String, byte[]> companions)
    {
        assertThrows(IllegalArgumentException.class, () -> ksm(companions));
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
        final short[] expected = AdPlugTestMusic.samples(new AdPlugDecoder(DRO).decode(AdPlugTestMusic.input(AdPlugTestMusic.tone())));
        final PcmSource source = new AdPlugDecoder(DRO).open(AdPlugTestMusic.input(AdPlugTestMusic.tone()));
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

        assertEquals(AdPlugTestMusic.TONE_FRAMES, frames);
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
        final AdPlugSource source = (AdPlugSource) new AdPlugDecoder(DRO).open(AdPlugTestMusic.input(AdPlugTestMusic.tone()));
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
     * A source closed before the end of its subsong releases its native decoder at once: many sources opened and
     * closed one after the other play from their first frame, and a closed source refuses to be read (ADR-0359).
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testClosedBeforeEnd() throws IOException
    {
        final AdPlugDecoder decoder = new AdPlugDecoder(DRO);
        final byte[] tone = AdPlugTestMusic.tone();
        final short[] first = new short[2_000];
        final short[] target = new short[2_000];
        try (PcmSource source = decoder.open(AdPlugTestMusic.input(tone)))
        {
            assertEquals(1_000, source.read(first, 0, 1_000));
        }
        for (int i = 0; i < 100; i++)
        {
            final PcmSource source = decoder.open(AdPlugTestMusic.input(tone));
            assertEquals(1_000, source.read(target, 0, 1_000));
            assertArrayEquals(first, target);
            source.close();
            assertThrows(IllegalStateException.class, () -> source.read(target, 0, 10));
        }
    }
}
