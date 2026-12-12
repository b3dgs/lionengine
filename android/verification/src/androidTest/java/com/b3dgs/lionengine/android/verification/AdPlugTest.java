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
import java.util.Collections;
import java.util.Map;
import java.util.zip.CRC32;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.PcmSource;
import com.b3dgs.lionengine.audio.codec.adplug.AdPlugDecoder;
import com.b3dgs.lionengine.audio.codec.adplug.AdPlugEmulator;
import com.b3dgs.lionengine.audio.codec.adplug.AdPlugTestMusic;

/**
 * Runs the decoder of {@code audio-codec-adplug} on Android API 26 with the native library of the AAR {@code android}
 * of {@code com.b3dgs:adplug} (ADR-0368, REQ-AUDIO-002): the test music of {@code AdPlugTestMusic}, copied from the
 * test sources of the module, decodes to the samples of the desktop (their CRC-32 on Linux x64) on both emulators,
 * entirely and by streaming, for each subsong; a missing subsong is refused and a closed source is not read.
 */
@RunWith(AndroidJUnit4.class)
public final class AdPlugTest
{
    /** CRC-32 of the samples of the DRO tone on Nuked OPL3, decoded on Linux x64. */
    private static final long CRC_DRO_NUKED = 2_253_618_623L;
    /** CRC-32 of the samples of the DRO tone on Woody OPL, decoded on Linux x64. */
    private static final long CRC_DRO_WOODY = 3_209_130_993L;
    /** CRC-32 of the samples of subsong 1 of the D00 song on Nuked OPL3, decoded on Linux x64. */
    private static final long CRC_D00_FIRST_NUKED = 2_027_372_096L;
    /** CRC-32 of the samples of subsong 1 of the D00 song on Woody OPL, decoded on Linux x64. */
    private static final long CRC_D00_FIRST_WOODY = 3_782_489_750L;
    /** CRC-32 of the samples of subsong 2 of the D00 song on Nuked OPL3, decoded on Linux x64. */
    private static final long CRC_D00_SECOND_NUKED = 1_711_065_625L;
    /** CRC-32 of the samples of subsong 2 of the D00 song on Woody OPL, decoded on Linux x64. */
    private static final long CRC_D00_SECOND_WOODY = 308_534_412L;
    /** CRC-32 of the samples of the KSM song on Nuked OPL3, decoded on Linux x64. */
    private static final long CRC_KSM_NUKED = 2_359_736_803L;
    /** CRC-32 of the samples of the KSM song on Woody OPL, decoded on Linux x64. */
    private static final long CRC_KSM_WOODY = 3_279_962_182L;
    /** Frames of subsong 1 of the D00 song at 44,100 Hz. */
    private static final int D00_FIRST = 85_680;
    /** Frames of subsong 2 of the D00 song at 44,100 Hz. */
    private static final int D00_SECOND = 25_200;
    /** Frames of the KSM song at 44,100 Hz. */
    private static final int KSM_FRAMES = 37_485;
    /** Frames read at a time when streaming. */
    private static final int PIECE = 1_000;
    /** The format of the decoded music. */
    private static final PcmFormat FORMAT = new PcmFormat(AdPlugTestMusic.RATE, PcmFormat.STEREO);

    /**
     * Creates a decoder at the default rate and length.
     *
     * @param extension The extension.
     * @param companions The companion files.
     * @param emulator The emulator.
     * @return The decoder.
     */
    private static AdPlugDecoder decoder(String extension, Map<String, byte[]> companions, AdPlugEmulator emulator)
    {
        return new AdPlugDecoder(extension,
                                 companions,
                                 emulator,
                                 AdPlugDecoder.DEFAULT_SAMPLE_RATE,
                                 AdPlugDecoder.DEFAULT_MAX_FRAMES);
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
     * Decodes a subsong entirely, then by streaming, checks that both give the same samples, and returns their
     * CRC-32.
     *
     * @param decoder The decoder.
     * @param file The file.
     * @param subsong The subsong.
     * @param frames The expected frames.
     * @return The CRC-32 of the samples.
     * @throws IOException If reading fails.
     */
    private static long decode(AdPlugDecoder decoder, byte[] file, int subsong, int frames) throws IOException
    {
        final PcmBuffer buffer = decoder.decode(new ByteArrayInputStream(file), subsong);
        assertEquals(FORMAT, buffer.getFormat());
        assertEquals(frames, buffer.getFrames());
        final short[] decoded = new short[frames * PcmFormat.STEREO];
        buffer.readFrames(0, decoded, 0, frames);

        final short[] streamed = new short[decoded.length];
        int done = 0;
        try (PcmSource source = decoder.open(new ByteArrayInputStream(file), subsong))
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
    public AdPlugTest()
    {
        super();
    }

    /**
     * The DRO tone decodes to the samples of the desktop on both emulators.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testDro() throws IOException
    {
        final byte[] tone = AdPlugTestMusic.tone();
        final Map<String, byte[]> none = Collections.emptyMap();

        assertEquals(CRC_DRO_NUKED,
                     decode(decoder("dro", none, AdPlugEmulator.NUKED), tone, 1, AdPlugTestMusic.TONE_FRAMES));
        assertEquals(CRC_DRO_WOODY,
                     decode(decoder("dro", none, AdPlugEmulator.WOODY), tone, 1, AdPlugTestMusic.TONE_FRAMES));
    }

    /**
     * The two subsongs of the D00 song decode to the samples of the desktop on both emulators; a third subsong is
     * refused.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testD00() throws IOException
    {
        final byte[] song = AdPlugTestMusic.twoSubsongs();
        final Map<String, byte[]> none = Collections.emptyMap();
        final AdPlugDecoder nuked = decoder("d00", none, AdPlugEmulator.NUKED);
        final AdPlugDecoder woody = decoder("d00", none, AdPlugEmulator.WOODY);

        assertEquals(CRC_D00_FIRST_NUKED, decode(nuked, song, 1, D00_FIRST));
        assertEquals(CRC_D00_SECOND_NUKED, decode(nuked, song, 2, D00_SECOND));
        assertEquals(CRC_D00_FIRST_WOODY, decode(woody, song, 1, D00_FIRST));
        assertEquals(CRC_D00_SECOND_WOODY, decode(woody, song, 2, D00_SECOND));
        final ByteArrayInputStream third = new ByteArrayInputStream(song);
        assertThrows(AudioDecodingException.class, () -> nuked.decode(third, 3));
    }

    /**
     * The KSM song, with its instrument file given at the creation of the decoder, decodes to the samples of the
     * desktop on both emulators.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testKsm() throws IOException
    {
        final byte[] song = AdPlugTestMusic.ksm();
        final Map<String, byte[]> companions = AdPlugTestMusic.ksmCompanions();

        assertEquals(CRC_KSM_NUKED, decode(decoder("ksm", companions, AdPlugEmulator.NUKED), song, 1, KSM_FRAMES));
        assertEquals(CRC_KSM_WOODY, decode(decoder("ksm", companions, AdPlugEmulator.WOODY), song, 1, KSM_FRAMES));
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
        final AdPlugDecoder decoder = new AdPlugDecoder("dro");
        final byte[] tone = AdPlugTestMusic.tone();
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
