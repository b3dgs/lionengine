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
import com.b3dgs.lionengine.audio.AudioStreamDecoder;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.PcmSource;
import com.b3dgs.lionengine.audio.codec.sc68.Sc68Decoder;
import com.b3dgs.lionengine.audio.codec.sc68.Sc68TestMusic;
import com.b3dgs.lionengine.audio.codec.sc68.SonicArrangerDecoder;

/**
 * Runs the decoders of {@code audio-codec-sc68} on Android API 26 with the native library of the AAR {@code android}
 * of {@code com.b3dgs:sc68} (ADR-0358, ADR-0359, REQ-AUDIO-002): the test music of {@code Sc68TestMusic}, copied from
 * the test sources of the module, decodes to the samples of the desktop (their CRC-32 on Linux x64), entirely and by
 * streaming, for each track and subsong; a missing track is refused and a closed source is not read.
 */
@RunWith(AndroidJUnit4.class)
public final class Sc68Test
{
    /** CRC-32 of the samples of track 1 of the tone and of subsong 1 of the module, decoded on Linux x64. */
    private static final long CRC_FIRST = 2_935_633_851L;
    /** CRC-32 of the samples of track 2 of the tone, decoded on Linux x64. */
    private static final long CRC_TONE_SECOND = 2_754_549_872L;
    /** CRC-32 of the samples of subsong 2 of the module, decoded on Linux x64. */
    private static final long CRC_MODULE_SECOND = 3_612_130_650L;
    /** Frames read at a time when streaming. */
    private static final int PIECE = 1_000;
    /** The format of the decoded music. */
    private static final PcmFormat FORMAT = new PcmFormat(Sc68TestMusic.RATE, PcmFormat.STEREO);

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
     * Decodes a track entirely, then by streaming, checks that both give the same samples, and returns them.
     *
     * @param decoder The decoder.
     * @param file The file.
     * @param track The track.
     * @param frames The expected frames.
     * @return The samples.
     * @throws IOException If reading fails.
     */
    private static short[] decode(AudioStreamDecoder decoder, byte[] file, int track, int frames) throws IOException
    {
        final PcmBuffer buffer = decoder.decode(new ByteArrayInputStream(file), track);
        assertEquals(FORMAT, buffer.getFormat());
        assertEquals(frames, buffer.getFrames());
        final short[] decoded = new short[frames * PcmFormat.STEREO];
        buffer.readFrames(0, decoded, 0, frames);

        final short[] streamed = new short[decoded.length];
        int done = 0;
        try (PcmSource source = decoder.open(new ByteArrayInputStream(file), track))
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
        assertEquals(crc(decoded), crc(streamed));
        return decoded;
    }

    /**
     * Creates the test.
     */
    public Sc68Test()
    {
        super();
    }

    /**
     * The two tracks of the SC68 tone decode to the samples of the desktop; a third track is refused.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testSc68() throws IOException
    {
        final Sc68Decoder decoder = new Sc68Decoder();
        final byte[] tone = Sc68TestMusic.tone();

        assertEquals(CRC_FIRST, crc(decode(decoder, tone, 1, Sc68TestMusic.TONE_FRAMES)));
        assertEquals(CRC_TONE_SECOND, crc(decode(decoder, tone, 2, Sc68TestMusic.TONE_FRAMES / 2)));
        final ByteArrayInputStream third = new ByteArrayInputStream(tone);
        assertThrows(AudioDecodingException.class, () -> decoder.decode(third, 3));
    }

    /**
     * The two subsongs of the Sonic Arranger module, played with the stand-in player given apart, decode to the
     * samples of the desktop: subsong 1 as track 1 of the tone.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testSonicArranger() throws IOException
    {
        final SonicArrangerDecoder decoder = new SonicArrangerDecoder(Sc68TestMusic.player());
        final byte[] module = Sc68TestMusic.twoSubsongs();

        assertEquals(CRC_FIRST, crc(decode(decoder, module, 1, Sc68TestMusic.TONE_FRAMES)));
        assertEquals(CRC_MODULE_SECOND, crc(decode(decoder, module, 2, Sc68TestMusic.TONE_FRAMES / 2)));
    }

    /**
     * A source closed before the end of its track frees its native decoder: reading it is refused, closing it again
     * does nothing, and many sources opened and closed in turn keep decoding the same first frames.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testClose() throws IOException
    {
        final Sc68Decoder decoder = new Sc68Decoder();
        final byte[] tone = Sc68TestMusic.tone();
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
