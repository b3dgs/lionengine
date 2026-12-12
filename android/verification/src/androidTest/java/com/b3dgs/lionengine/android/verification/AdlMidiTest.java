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
import static org.junit.Assert.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.zip.CRC32;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.PcmSource;
import com.b3dgs.lionengine.audio.codec.adlmidi.AdlMidiDecoder;
import com.b3dgs.lionengine.audio.codec.adlmidi.AdlMidiEmulator;
import com.b3dgs.lionengine.audio.codec.adlmidi.AdlMidiTestMusic;

/**
 * Runs the decoder of {@code audio-codec-adlmidi} on Android API 26 with the native library of the AAR {@code android}
 * of {@code com.b3dgs:adlmidi} (ADR-0369, REQ-AUDIO-002): the test music of {@code AdlMidiTestMusic}, copied from the
 * test sources of the module, decodes to the samples of the desktop (their CRC-32 on Linux x64) on the three
 * emulators, with an embedded bank and with the bank file, entirely and by streaming, for each song; a missing song
 * and a truncated file are refused and a closed source is not read.
 */
@RunWith(AndroidJUnit4.class)
public final class AdlMidiTest
{
    /** CRC-32 of the samples of the MIDI tone on Nuked OPL3 with bank 0, decoded on Linux x64. */
    private static final long CRC_MID_NUKED = 695_859_450L;
    /** CRC-32 of the samples of the MIDI tone on DOSBox with bank 0, decoded on Linux x64. */
    private static final long CRC_MID_DOSBOX = 2_885_345_286L;
    /** CRC-32 of the samples of the MIDI tone on Opal with bank 0, decoded on Linux x64. */
    private static final long CRC_MID_OPAL = 1_469_012_825L;
    /** CRC-32 of the samples of the MIDI tone on Nuked OPL3 with bank 2, decoded on Linux x64. */
    private static final long CRC_MID_BANK = 277_969_732L;
    /** CRC-32 of the samples of the MIDI tone on Nuked OPL3 with the bank file, decoded on Linux x64. */
    private static final long CRC_MID_FILE = 2_378_699_275L;
    /** CRC-32 of the samples of song 1 of the XMIDI file on DOSBox with the bank file, decoded on Linux x64. */
    private static final long CRC_XMI_FIRST = 327_877_104L;
    /** CRC-32 of the samples of song 2 of the XMIDI file on DOSBox with the bank file, decoded on Linux x64. */
    private static final long CRC_XMI_SECOND = 3_544_469_998L;
    /** CRC-32 of the samples of the MUS tone on Nuked OPL3 with bank 0, decoded on Linux x64. */
    private static final long CRC_MUS = 2_479_818_584L;
    /** The embedded banks of libADLMIDI, the grey zone left out (ADR-0369). */
    private static final int BANKS = 79;
    /** An embedded bank other than the default one. */
    private static final int OTHER_BANK = 2;
    /** Frames read at a time when streaming. */
    private static final int PIECE = 1_000;
    /** The format of the decoded music. */
    private static final PcmFormat FORMAT = new PcmFormat(AdlMidiTestMusic.RATE, PcmFormat.STEREO);

    /**
     * Creates a decoder with an embedded bank at the default rate and length.
     *
     * @param extension The extension.
     * @param bank The embedded bank.
     * @param emulator The emulator.
     * @return The decoder.
     */
    private static AdlMidiDecoder decoder(String extension, int bank, AdlMidiEmulator emulator)
    {
        return new AdlMidiDecoder(extension,
                                  bank,
                                  emulator,
                                  AdlMidiDecoder.DEFAULT_SAMPLE_RATE,
                                  AdlMidiDecoder.DEFAULT_MAX_FRAMES);
    }

    /**
     * Creates a decoder with the bank file at the default rate and length.
     *
     * @param extension The extension.
     * @param emulator The emulator.
     * @return The decoder.
     */
    private static AdlMidiDecoder decoder(String extension, AdlMidiEmulator emulator)
    {
        return new AdlMidiDecoder(extension,
                                  AdlMidiTestMusic.bank(),
                                  emulator,
                                  AdlMidiDecoder.DEFAULT_SAMPLE_RATE,
                                  AdlMidiDecoder.DEFAULT_MAX_FRAMES);
    }

    /**
     * Returns the CRC-32 of samples, each as two bytes, low byte first.
     *
     * @param samples The samples.
     * @return The CRC-32.
     */
    private static long crc(short[] samples)
    {
        final CRC32 crc = new CRC32();
        for (final short sample : samples)
        {
            crc.update(sample & 0xFF);
            crc.update(sample >> 8 & 0xFF);
        }
        return crc.getValue();
    }

    /**
     * Decodes a song entirely, then by streaming, checks that both give the same samples, and returns their CRC-32.
     *
     * @param decoder The decoder.
     * @param file The file.
     * @param song The song.
     * @param frames The expected frames.
     * @return The CRC-32 of the samples.
     * @throws IOException If reading fails.
     */
    private static long decode(AdlMidiDecoder decoder, byte[] file, int song, int frames) throws IOException
    {
        final PcmBuffer buffer = decoder.decode(new ByteArrayInputStream(file), song);
        assertEquals(FORMAT, buffer.getFormat());
        assertEquals(frames, buffer.getFrames());
        final short[] decoded = new short[frames * PcmFormat.STEREO];
        buffer.readFrames(0, decoded, 0, frames);

        final short[] streamed = new short[decoded.length];
        int done = 0;
        try (PcmSource source = decoder.open(new ByteArrayInputStream(file), song))
        {
            assertEquals(FORMAT, source.getFormat());
            int read = source.read(streamed, 0, Math.min(PIECE, frames));
            while (read > 0)
            {
                done += read;
                read = source.read(streamed, done * PcmFormat.STEREO, Math.min(PIECE, frames - done));
            }
        }
        assertEquals(frames, done);
        final long crc = crc(decoded);
        assertEquals(crc, crc(streamed));
        return crc;
    }

    /**
     * Creates the test.
     */
    public AdlMidiTest()
    {
        super();
    }

    /**
     * The MIDI tone decodes to the samples of the desktop on the three emulators.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testEmulators() throws IOException
    {
        final byte[] tone = AdlMidiTestMusic.tone();
        final int frames = AdlMidiTestMusic.TONE_FRAMES;
        final int bank = AdlMidiDecoder.DEFAULT_BANK;

        assertEquals(CRC_MID_NUKED, decode(decoder("mid", bank, AdlMidiEmulator.NUKED), tone, 1, frames));
        assertEquals(CRC_MID_DOSBOX, decode(decoder("mid", bank, AdlMidiEmulator.DOSBOX), tone, 1, frames));
        assertEquals(CRC_MID_OPAL, decode(decoder("mid", bank, AdlMidiEmulator.OPAL), tone, 1, frames));
    }

    /**
     * The MIDI tone decodes to the samples of the desktop with another embedded bank and with the bank file; the
     * embedded banks are those of the desktop.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testBanks() throws IOException
    {
        final byte[] tone = AdlMidiTestMusic.tone();
        final int frames = AdlMidiTestMusic.TONE_FRAMES;

        assertEquals(BANKS, AdlMidiDecoder.getBanks());
        assertEquals(CRC_MID_BANK, decode(decoder("mid", OTHER_BANK, AdlMidiEmulator.NUKED), tone, 1, frames));
        assertEquals(CRC_MID_FILE, decode(decoder("mid", AdlMidiEmulator.NUKED), tone, 1, frames));
    }

    /**
     * The two songs of the XMIDI file decode to the samples of the desktop; a third song is refused.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testSongs() throws IOException
    {
        final byte[] songs = AdlMidiTestMusic.songs();
        final AdlMidiDecoder decoder = decoder("xmi", AdlMidiEmulator.DOSBOX);

        assertEquals(CRC_XMI_FIRST, decode(decoder, songs, 1, AdlMidiTestMusic.TONE_FRAMES));
        assertEquals(CRC_XMI_SECOND, decode(decoder, songs, 2, AdlMidiTestMusic.HALF_FRAMES));
        final ByteArrayInputStream third = new ByteArrayInputStream(songs);
        assertThrows(AudioDecodingException.class, () -> decoder.decode(third, 3));
    }

    /**
     * The MUS tone decodes to the samples of the desktop; the MIDI file cut inside its last track is refused.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testFormats() throws IOException
    {
        final AdlMidiDecoder mus = decoder("mus", AdlMidiDecoder.DEFAULT_BANK, AdlMidiEmulator.NUKED);
        assertEquals(CRC_MUS, decode(mus, AdlMidiTestMusic.mus(), 1, AdlMidiTestMusic.MUS_FRAMES));

        final byte[] tone = AdlMidiTestMusic.tone();
        final byte[] cut = new byte[tone.length - 1];
        System.arraycopy(tone, 0, cut, 0, cut.length);
        final AdlMidiDecoder mid = new AdlMidiDecoder("mid");
        final ByteArrayInputStream input = new ByteArrayInputStream(cut);
        assertThrows(AudioDecodingException.class, () -> mid.decode(input));
    }

    /**
     * A source closed before the end of its song frees its native decoder: reading it is refused, closing it again
     * does nothing, and many sources opened and closed in turn keep decoding the same first frames.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testClose() throws IOException
    {
        final AdlMidiDecoder decoder = new AdlMidiDecoder("mid");
        final byte[] tone = AdlMidiTestMusic.tone();
        final short[] first = new short[PIECE * PcmFormat.STEREO];
        final short[] again = new short[first.length];
        final PcmSource reference = decoder.open(new ByteArrayInputStream(tone));
        assertEquals(PIECE, reference.read(first, 0, PIECE));
        reference.close();
        reference.close();
        assertThrows(IllegalStateException.class, () -> reference.read(again, 0, PIECE));

        for (int i = 0; i < 100; i++)
        {
            try (PcmSource source = decoder.open(new ByteArrayInputStream(tone)))
            {
                assertEquals(PIECE, source.read(again, 0, PIECE));
            }
            assertEquals(crc(first), crc(again));
        }
    }
}
