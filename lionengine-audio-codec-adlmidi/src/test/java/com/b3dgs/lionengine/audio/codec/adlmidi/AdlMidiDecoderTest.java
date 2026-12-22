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
package com.b3dgs.lionengine.audio.codec.adlmidi;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.PcmSource;

/**
 * Tests of {@link AdlMidiDecoder} and of its sources (ADR-0369): formats by extension, emulators, rates, songs, banks
 * and bank files, refused files and arguments, the longest play, reading in pieces, the end of a song and the release
 * of the native decoders.
 */
final class AdlMidiDecoderTest
{
    /** Frames read at a time. */
    private static final int PIECE = 16_384;
    /** A peak the tune passes: the instruments sound. */
    private static final int AUDIBLE = 500;
    /** The extension of the tune. */
    private static final String MID = "mid";
    /** The extension of the XMIDI file. */
    private static final String XMI = "xmi";
    /** The extension of the DMX MUS file. */
    private static final String MUS = "mus";
    /** Frames of the tune at 22,050 Hz: the timing of libADLMIDI rounds one frame less than half a second. */
    private static final int HALF_RATE_FRAMES = 22_049;
    /** Rate of the longest play test. */
    private static final int LOW_RATE = 8_000;
    /** Longest play of a song: 10 minutes, in seconds. */
    private static final int LONGEST = 600;

    /**
     * Creates a decoder of the tune on an embedded bank.
     *
     * @param bank The bank.
     * @param emulator The emulator.
     * @param rate The sample rate.
     * @return The decoder.
     */
    private static AdlMidiDecoder mid(int bank, AdlMidiEmulator emulator, int rate)
    {
        return new AdlMidiDecoder(MID, bank, emulator, rate, AdlMidiDecoder.DEFAULT_MAX_FRAMES);
    }

    /**
     * Creates a decoder of the tune on a bank file.
     *
     * @param bankFile The bank file.
     * @return The decoder.
     */
    private static AdlMidiDecoder mid(byte[] bankFile)
    {
        return new AdlMidiDecoder(MID,
                                  bankFile,
                                  AdlMidiEmulator.NUKED,
                                  AdlMidiDecoder.DEFAULT_SAMPLE_RATE,
                                  AdlMidiDecoder.DEFAULT_MAX_FRAMES);
    }

    /**
     * Decodes the tune.
     *
     * @param decoder The decoder.
     * @return The samples.
     * @throws IOException If reading fails.
     */
    private static short[] tone(AdlMidiDecoder decoder) throws IOException
    {
        return AdlMidiTestMusic.samples(decoder.decode(AdlMidiTestMusic.input(AdlMidiTestMusic.tone())));
    }

    /**
     * The default decoder plays the tune once on Nuked OPL3 and the default bank at 44,100 Hz, stereo, the same samples
     * each time; its loop markers are ignored.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testTone() throws IOException
    {
        final AdlMidiDecoder decoder = new AdlMidiDecoder("MID");
        assertEquals(MID, decoder.getExtension());
        assertEquals(AdlMidiEmulator.NUKED, decoder.getEmulator());
        assertEquals(AdlMidiDecoder.DEFAULT_BANK, decoder.getBank());
        assertEquals(AdlMidiDecoder.DEFAULT_SAMPLE_RATE, decoder.getSampleRate());
        assertEquals(AdlMidiDecoder.DEFAULT_MAX_FRAMES, decoder.getMaxFrames());

        final PcmBuffer buffer = decoder.decode(AdlMidiTestMusic.input(AdlMidiTestMusic.tone()));
        final short[] again = tone(decoder);

        assertEquals(new PcmFormat(AdlMidiTestMusic.RATE, PcmFormat.STEREO), buffer.getFormat());
        assertEquals(AdlMidiTestMusic.TONE_FRAMES, buffer.getFrames());
        assertTrue(AdlMidiTestMusic.peak(again) > AUDIBLE);
        assertArrayEquals(AdlMidiTestMusic.samples(buffer), again);
    }

    /**
     * The three emulators play the tune for the same length with other samples; other rates change the frames.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testEmulatorsAndRates() throws IOException
    {
        final int rate = AdlMidiTestMusic.RATE;
        final short[] nuked = tone(mid(AdlMidiDecoder.DEFAULT_BANK, AdlMidiEmulator.NUKED, rate));
        final AdlMidiDecoder dosbox = mid(AdlMidiDecoder.DEFAULT_BANK, AdlMidiEmulator.DOSBOX, rate);
        final short[] light = tone(dosbox);
        final short[] opal = tone(mid(AdlMidiDecoder.DEFAULT_BANK, AdlMidiEmulator.OPAL, rate));
        final PcmBuffer half = mid(AdlMidiDecoder.DEFAULT_BANK, AdlMidiEmulator.NUKED, rate / 2)
                                                                                  .decode(AdlMidiTestMusic.input(AdlMidiTestMusic.tone()));
        final PcmBuffer low = mid(AdlMidiDecoder.DEFAULT_BANK, AdlMidiEmulator.DOSBOX, LOW_RATE)
                                                                                  .decode(AdlMidiTestMusic.input(AdlMidiTestMusic.tone()));
        final PcmBuffer high = mid(AdlMidiDecoder.DEFAULT_BANK, AdlMidiEmulator.OPAL, 96_000)
                                                                                .decode(AdlMidiTestMusic.input(AdlMidiTestMusic.tone()));

        assertEquals(AdlMidiEmulator.DOSBOX, dosbox.getEmulator());
        assertEquals(nuked.length, light.length);
        assertEquals(nuked.length, opal.length);
        assertTrue(AdlMidiTestMusic.peak(light) > AUDIBLE);
        assertTrue(AdlMidiTestMusic.peak(opal) > AUDIBLE);
        assertFalse(Arrays.equals(nuked, light));
        assertFalse(Arrays.equals(nuked, opal));
        assertFalse(Arrays.equals(light, opal));
        assertEquals(rate / 2, half.getFormat().sampleRate());
        assertEquals(HALF_RATE_FRAMES, half.getFrames());
        assertEquals(LOW_RATE, low.getFrames());
        assertEquals(96_000, high.getFrames());
    }

    /**
     * A song is given to the decoder per sound (ADR-0359); the XMIDI file has two of different lengths, the MIDI file
     * one.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testSongs() throws IOException
    {
        final AdlMidiDecoder decoder = new AdlMidiDecoder(XMI);
        final byte[] songs = AdlMidiTestMusic.songs();
        final PcmBuffer first = decoder.decode(AdlMidiTestMusic.input(songs));
        final PcmBuffer second = decoder.decode(AdlMidiTestMusic.input(songs), 2);
        final PcmBuffer streamed = AdlMidiTestMusic.stream(decoder.open(AdlMidiTestMusic.input(songs), 2));
        final ByteArrayInputStream third = AdlMidiTestMusic.input(songs);
        final AdlMidiDecoder mid = new AdlMidiDecoder(MID);
        final ByteArrayInputStream tone = AdlMidiTestMusic.input(AdlMidiTestMusic.tone());

        assertEquals(AdlMidiTestMusic.TONE_FRAMES, first.getFrames());
        assertEquals(AdlMidiTestMusic.HALF_FRAMES, second.getFrames());
        assertArrayEquals(AdlMidiTestMusic.samples(second), AdlMidiTestMusic.samples(streamed));
        assertTrue(AdlMidiTestMusic.peak(AdlMidiTestMusic.samples(second)) > AUDIBLE);
        assertThrows(AudioDecodingException.class, () -> decoder.open(third, 3));
        assertThrows(AudioDecodingException.class, () -> mid.open(tone, 2));
    }

    /**
     * The embedded banks have a name; another bank plays other samples for the same length; a bank out of range is
     * refused.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testBanks() throws IOException
    {
        final int banks = AdlMidiDecoder.getBanks();
        final int rate = AdlMidiTestMusic.RATE;
        final AdlMidiDecoder other = mid(2, AdlMidiEmulator.NUKED, rate);
        final short[] samples = tone(other);
        final short[] first = tone(mid(AdlMidiDecoder.DEFAULT_BANK, AdlMidiEmulator.NUKED, rate));

        assertTrue(banks > 2);
        assertTrue(AdlMidiDecoder.getBankName(AdlMidiDecoder.DEFAULT_BANK).contains("Fat Man"));
        assertFalse(AdlMidiDecoder.getBankName(banks - 1).isEmpty());
        assertEquals(2, other.getBank());
        assertEquals(first.length, samples.length);
        assertFalse(Arrays.equals(first, samples));
        assertEquals(banks - 1, mid(banks - 1, AdlMidiEmulator.NUKED, rate).getBank());
        assertThrows(IllegalArgumentException.class, () -> AdlMidiDecoder.getBankName(-1));
        assertThrows(IllegalArgumentException.class, () -> AdlMidiDecoder.getBankName(banks));
        assertThrows(IllegalArgumentException.class, () -> mid(-1, AdlMidiEmulator.NUKED, rate));
        assertThrows(IllegalArgumentException.class, () -> mid(banks, AdlMidiEmulator.NUKED, rate));
    }

    /**
     * A bank file plays its own instruments, copied at the creation of the decoder; a bank file libADLMIDI cannot read
     * refuses the music; a bank file {@code null}, empty or too large is refused at creation.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testBankFile() throws IOException
    {
        final byte[] bank = AdlMidiTestMusic.bank();
        final AdlMidiDecoder decoder = mid(bank);
        Arrays.fill(bank, (byte) 0);
        final short[] samples = tone(decoder);
        final short[] fresh = tone(mid(AdlMidiTestMusic.bank()));
        final short[] embedded = tone(new AdlMidiDecoder(MID));
        final AdlMidiDecoder notBank = mid(AdlMidiTestMusic.tone());
        final AdlMidiDecoder cut = mid(Arrays.copyOf(AdlMidiTestMusic.bank(), 100));
        final ByteArrayInputStream tone = AdlMidiTestMusic.input(AdlMidiTestMusic.tone());
        final ByteArrayInputStream again = AdlMidiTestMusic.input(AdlMidiTestMusic.tone());
        final byte[] big = new byte[AdlMidiDecoder.MAX_FILE_BYTES + 1];

        assertEquals(AdlMidiDecoder.BANK_FILE, decoder.getBank());
        assertEquals(AdlMidiTestMusic.TONE_FRAMES * 2, samples.length);
        assertTrue(AdlMidiTestMusic.peak(samples) > AUDIBLE);
        assertArrayEquals(fresh, samples);
        assertFalse(Arrays.equals(embedded, samples));
        assertThrows(AudioDecodingException.class, () -> notBank.open(tone));
        assertThrows(AudioDecodingException.class, () -> cut.open(again));
        assertThrows(IllegalArgumentException.class, () -> mid((byte[]) null));
        assertThrows(IllegalArgumentException.class, () -> mid(new byte[0]));
        assertThrows(IllegalArgumentException.class, () -> mid(big));
    }

    /**
     * An extension plays the formats of its own: the SMF extensions play the MIDI file, {@code mus} the DMX MUS file;
     * a file of a format of another extension is refused.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testFormats() throws IOException
    {
        final AdlMidiDecoder mus = new AdlMidiDecoder(MUS);
        final PcmBuffer doom = mus.decode(AdlMidiTestMusic.input(AdlMidiTestMusic.mus()));
        final short[] tone = tone(new AdlMidiDecoder(MID));
        for (final String extension : Arrays.asList("midi", "kar", "smf", "rmi"))
        {
            assertArrayEquals(tone, tone(new AdlMidiDecoder(extension)), extension);
        }
        final AdlMidiDecoder mid = new AdlMidiDecoder(MID);
        final AdlMidiDecoder xmi = new AdlMidiDecoder(XMI);
        final ByteArrayInputStream musFile = AdlMidiTestMusic.input(AdlMidiTestMusic.mus());
        final ByteArrayInputStream midFile = AdlMidiTestMusic.input(AdlMidiTestMusic.tone());
        final ByteArrayInputStream midAgain = AdlMidiTestMusic.input(AdlMidiTestMusic.tone());

        assertEquals(AdlMidiTestMusic.MUS_FRAMES, doom.getFrames());
        assertTrue(AdlMidiTestMusic.peak(AdlMidiTestMusic.samples(doom)) > AUDIBLE);
        assertThrows(AudioDecodingException.class, () -> mid.open(musFile));
        assertThrows(AudioDecodingException.class, () -> mus.open(midFile));
        assertThrows(AudioDecodingException.class, () -> xmi.open(midAgain));
    }

    /**
     * Every file cut before its end is refused: the native decoder checks the structure of each format.
     */
    @Test
    void testTruncated()
    {
        assertCutsRefused(new AdlMidiDecoder(MID), AdlMidiTestMusic.tone());
        assertCutsRefused(new AdlMidiDecoder(XMI), AdlMidiTestMusic.songs());
        assertCutsRefused(new AdlMidiDecoder(MUS), AdlMidiTestMusic.mus());
    }

    /**
     * Checks that every cut of a file is refused.
     *
     * @param decoder The decoder.
     * @param file The file.
     */
    private static void assertCutsRefused(AdlMidiDecoder decoder, byte[] file)
    {
        for (int length = 1; length < file.length; length++)
        {
            final ByteArrayInputStream cut = AdlMidiTestMusic.input(Arrays.copyOf(file, length));
            assertThrows(AudioDecodingException.class, () -> decoder.open(cut), decoder.getExtension() + ' ' + length);
        }
    }

    /**
     * A song that has not ended after 10 minutes ends there: a note held 11 minutes streams 10 minutes of frames.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testLongestPlay() throws IOException
    {
        final AdlMidiDecoder decoder = new AdlMidiDecoder(MID,
                                                          AdlMidiDecoder.DEFAULT_BANK,
                                                          AdlMidiEmulator.DOSBOX,
                                                          LOW_RATE,
                                                          AdlMidiDecoder.DEFAULT_MAX_FRAMES);
        final short[] target = new short[PIECE * 2];
        long frames = 0;
        try (PcmSource source = decoder.open(AdlMidiTestMusic.input(AdlMidiTestMusic.held(LONGEST + 60))))
        {
            int read;
            do
            {
                read = source.read(target, 0, PIECE);
                frames += read;
            }
            while (read > 0);
        }

        assertEquals((long) LONGEST * LOW_RATE, frames);
    }

    /**
     * The extensions are those of libADLMIDI, lowercase without dot.
     */
    @Test
    void testExtensions()
    {
        final List<String> extensions = AdlMidiDecoder.getExtensions();

        for (final String extension : Arrays.asList("cmf",
                                                    "gmf",
                                                    "hmi",
                                                    "hmp",
                                                    "imf",
                                                    "kar",
                                                    "klm",
                                                    MID,
                                                    "midi",
                                                    MUS,
                                                    "rmi",
                                                    "smf",
                                                    "wlf",
                                                    XMI))
        {
            assertTrue(extensions.contains(extension), extension);
            assertEquals(extension, new AdlMidiDecoder(extension).getExtension());
        }
        assertEquals(14, extensions.size());
        assertFalse(extensions.contains(".mid"));
        assertThrows(UnsupportedOperationException.class, () -> extensions.add("abc"));
    }

    /**
     * A song below 1, data that is not a music, an empty file and a file above the size limit are refused.
     */
    @Test
    void testRefusedFiles()
    {
        final AdlMidiDecoder decoder = new AdlMidiDecoder(MID);
        final ByteArrayInputStream tone = AdlMidiTestMusic.input(AdlMidiTestMusic.tone());
        final ByteArrayInputStream garbage = AdlMidiTestMusic.input(new byte[100]);
        final ByteArrayInputStream text = AdlMidiTestMusic.input("Not a music, only text.".getBytes(StandardCharsets.US_ASCII));
        final ByteArrayInputStream empty = AdlMidiTestMusic.input(new byte[0]);
        final ByteArrayInputStream big = AdlMidiTestMusic.input(new byte[AdlMidiDecoder.MAX_FILE_BYTES + 1]);

        assertThrows(IllegalArgumentException.class, () -> decoder.open(tone, 0));
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(tone, 0));
        assertThrows(AudioDecodingException.class, () -> decoder.open(garbage));
        assertThrows(AudioDecodingException.class, () -> decoder.open(text));
        assertThrows(AudioDecodingException.class, () -> decoder.open(empty));
        assertThrows(AudioDecodingException.class, () -> decoder.open(big));
        assertThrows(IllegalArgumentException.class, () -> decoder.open(null));
    }

    /**
     * An extension libADLMIDI does not play, a rate outside 8,000 to 96,000 Hz, a frame limit that is not positive and
     * a {@code null} emulator are refused.
     */
    @Test
    void testRefusedSettings()
    {
        final int rate = AdlMidiTestMusic.RATE;
        final int limit = AdlMidiDecoder.DEFAULT_MAX_FRAMES;
        final int bank = AdlMidiDecoder.DEFAULT_BANK;
        final AdlMidiEmulator nuked = AdlMidiEmulator.NUKED;
        final byte[] file = AdlMidiTestMusic.bank();

        assertThrows(IllegalArgumentException.class, () -> new AdlMidiDecoder("ogg"));
        assertThrows(IllegalArgumentException.class, () -> new AdlMidiDecoder(".mid"));
        assertThrows(IllegalArgumentException.class, () -> new AdlMidiDecoder(null));
        assertThrows(IllegalArgumentException.class, () -> new AdlMidiDecoder(MID, bank, nuked, 7_999, limit));
        assertThrows(IllegalArgumentException.class, () -> new AdlMidiDecoder(MID, bank, nuked, 96_001, limit));
        assertThrows(IllegalArgumentException.class, () -> new AdlMidiDecoder(MID, bank, nuked, rate, 0));
        assertThrows(IllegalArgumentException.class, () -> new AdlMidiDecoder(MID, bank, null, rate, limit));
        assertThrows(IllegalArgumentException.class, () -> new AdlMidiDecoder(MID, file, null, rate, limit));
        assertThrows(IllegalArgumentException.class, () -> new AdlMidiDecoder("ogg", file, nuked, rate, limit));
        assertEquals(LOW_RATE, new AdlMidiDecoder(MID, bank, nuked, LOW_RATE, 1).getSampleRate());
        assertEquals(96_000, new AdlMidiDecoder(MID, file, nuked, 96_000, 1).getSampleRate());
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
        final short[] expected = tone(new AdlMidiDecoder(MID));
        final PcmSource source = new AdlMidiDecoder(MID).open(AdlMidiTestMusic.input(AdlMidiTestMusic.tone()));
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

        assertEquals(AdlMidiTestMusic.TONE_FRAMES, frames);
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
        final AdlMidiSource source = (AdlMidiSource) new AdlMidiDecoder(MID).open(AdlMidiTestMusic.input(AdlMidiTestMusic.tone()));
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
     * A source closed before the end of its song releases its native decoder at once: many sources opened and closed
     * one after the other play from their first frame, and a closed source refuses to be read (ADR-0359).
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testClosedBeforeEnd() throws IOException
    {
        final AdlMidiDecoder decoder = new AdlMidiDecoder(MID);
        final byte[] tone = AdlMidiTestMusic.tone();
        final short[] first = new short[2_000];
        final short[] target = new short[2_000];
        try (PcmSource source = decoder.open(AdlMidiTestMusic.input(tone)))
        {
            assertEquals(1_000, source.read(first, 0, 1_000));
        }
        for (int i = 0; i < 100; i++)
        {
            final PcmSource source = decoder.open(AdlMidiTestMusic.input(tone));
            assertEquals(1_000, source.read(target, 0, 1_000));
            assertArrayEquals(first, target);
            source.close();
            assertThrows(IllegalStateException.class, () -> source.read(target, 0, 10));
        }
    }
}
