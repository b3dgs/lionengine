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
package com.b3dgs.lionengine.audio.codec.mp3;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmDecoding;
import com.b3dgs.lionengine.audio.PcmFormat;

/**
 * Tests of {@link Mp3Decoder}: each version of the format against ffmpeg, the silence of the encoder, the tags, and what
 * is refused (ADR-0596, REQ-AUDIO-002, REQ-AUDIO-003).
 */
final class Mp3DecoderTest
{
    /** Frames of a frame of MPEG-1. */
    private static final int SAMPLES = 1_152;
    /** Damaged files decoded. */
    private static final int DAMAGED = 400;
    /** Index of the byte of the bitrate and of the sample rate in a frame. */
    private static final int RATES = 2;

    /**
     * Decodes a sound.
     *
     * @param sound The bytes of the file.
     * @return The samples.
     * @throws IOException If reading fails.
     */
    private static PcmBuffer decode(byte[] sound) throws IOException
    {
        return new Mp3Decoder().decode(new ByteArrayInputStream(sound));
    }

    /**
     * Checks that a sound is refused.
     *
     * @param sound The bytes of the file.
     * @param message The start of the message expected.
     */
    private static void assertRefused(byte[] sound, String message)
    {
        final AudioDecodingException exception = assertThrows(AudioDecodingException.class, () -> decode(sound));
        assertTrue(exception.getMessage().startsWith(message), exception::getMessage);
    }

    /**
     * Returns the bytes of a text, followed by zeros.
     *
     * @param text The text.
     * @param length The number of bytes.
     * @return The bytes.
     */
    private static byte[] padded(String text, int length)
    {
        return Arrays.copyOf(text.getBytes(StandardCharsets.US_ASCII), length);
    }

    /**
     * Each file decodes to the samples of ffmpeg within one step, with its exact length: the length given to the
     * encoder, or whole frames without the header of the encoder.
     *
     * @param name The file.
     * @param rate The sample rate, in Hz.
     * @param channels The channel count.
     * @param frames The number of frames.
     * @throws IOException If reading fails.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "mono-22050, 22050, 1, 11025", "mono-11025, 11025, 1, 5513", "mono-8000, 8000, 1, 4000",
        "stereo-44100, 44100, 2, 11025", "no-header-32000, 32000, 2, 9216", "intensity-48000, 48000, 2, 12000",
        "mixed-44100, 44100, 1, 22050"
    })
    void testReference(String name, int rate, int channels, int frames) throws IOException
    {
        final PcmBuffer sound = decode(Mp3Files.mp3(name));

        assertEquals(new PcmFormat(rate, channels), sound.getFormat());
        assertEquals(frames, sound.getFrames());
        final int difference = Mp3Files.maxDifference(Mp3Files.samples(Mp3Files.reference(name)),
                                                      Mp3Files.samples(sound));
        assertTrue(difference <= Mp3Files.TOLERANCE, () -> "Difference: " + difference);
    }

    /**
     * The tags before and after the sound, data without meaning before the first frame, and a padding of zeros change
     * nothing.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testTags() throws IOException
    {
        final byte[] sound = Mp3Files.mp3(Mp3Files.STEREO_44100);
        final short[] expected = Mp3Files.samples(decode(sound));
        // An ID3 tag of 20,000 bytes besides its head (156 * 128 + 32), then one of 5 bytes repeating its head.
        final byte[] large = padded("ID3\4\0\0\0\1\34\40", 20_010);
        final byte[] footer = padded("ID3\4\0\20\0\0\0\5", 25);
        final int[] trailers =
        {
            128, 200, 64, 32
        };
        final String[] names =
        {
            "TAG", "APETAGEX", "LYRICSBEGIN", ""
        };

        assertArrayEquals(expected, Mp3Files.samples(decode(Mp3Files.join(List.of(large, footer, sound)))));
        assertArrayEquals(expected, Mp3Files.samples(decode(Mp3Files.join(List.of(new byte[300], sound)))));
        for (int i = 0; i < names.length; i++)
        {
            final byte[] tagged = Mp3Files.join(List.of(sound, padded(names[i], trailers[i])));
            assertArrayEquals(expected, Mp3Files.samples(decode(tagged)), names[i]);
        }
    }

    /**
     * Without the header of the encoder, the same frames keep the silence the encoder added, and a file cut from a
     * longer one starts with silence in place of the frames whose data is not there.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testWithoutHeader() throws IOException
    {
        final byte[] sound = Mp3Files.mp3(Mp3Files.STEREO_44100);
        final List<byte[]> frames = Mp3Files.frames(sound);
        final short[] expected = Mp3Files.samples(decode(sound));
        final short[] whole = Mp3Files.samples(decode(Mp3Files.join(frames.subList(1, frames.size()))));
        final int silence = 1_105 * PcmFormat.STEREO;

        assertEquals((frames.size() - 1) * SAMPLES * PcmFormat.STEREO, whole.length);
        assertArrayEquals(expected, Arrays.copyOfRange(whole, silence, silence + expected.length));

        final List<byte[]> cut = Mp3Files.frames(Mp3Files.mp3(Mp3Files.MIXED_44100));
        final short[] end = Mp3Files.samples(decode(Mp3Files.join(cut.subList(5, cut.size()))));
        assertEquals((cut.size() - 5) * SAMPLES, end.length);
        assertArrayEquals(new short[SAMPLES], Arrays.copyOf(end, SAMPLES));
    }

    /**
     * What is not an MP3 sound the decoder plays is refused with its reason.
     */
    @Test
    void testRefused()
    {
        final byte[] sound = Mp3Files.mp3(Mp3Files.STEREO_44100);
        final List<byte[]> frames = Mp3Files.frames(sound);
        final byte[] mono = Mp3Files.frames(Mp3Files.mp3(Mp3Files.MIXED_44100)).get(1);
        final byte[] free = frames.get(1).clone();
        free[RATES] &= 0x0F;
        final List<byte[]> missing = new ArrayList<>(frames);
        missing.remove(4);
        final byte[] start = Mp3Files.join(frames.subList(1, 4));
        final byte[] cut = Arrays.copyOf(start, start.length - 1);

        assertRefused(Mp3Files.bytes("layer-2.mp2"), "Not an MP3 stream");
        assertRefused(new byte[100_000], "Not an MP3 stream");
        assertRefused(free, "Unsupported MP3 stream: free bitrate");
        assertRefused(Mp3Files.join(List.of(frames.get(1), mono)), "Unsupported MP3 stream: frame of 44100 Hz and 1");
        assertRefused(Mp3Files.join(List.of(frames.get(1), frames.get(2), padded("junk", 40))), "Corrupted MP3 data: no frame");
        assertRefused(Mp3Files.join(frames.subList(0, frames.size() - 1)), "Truncated MP3 data: 10 frames of 11");
        assertRefused(Mp3Files.join(missing), "Corrupted MP3 data: ");
        assertRefused(cut, "Truncated MP3 data: last frame");
    }

    /**
     * A damaged file is decoded or refused, never anything else, and never past the length its frames tell.
     */
    @Test
    void testDamaged()
    {
        final SplittableRandom random = new SplittableRandom(596L);
        final List<byte[]> sounds = List.of(Mp3Files.mp3(Mp3Files.STEREO_44100),
                                            Mp3Files.mp3(Mp3Files.INTENSITY_48000),
                                            Mp3Files.mp3(Mp3Files.MONO_8000),
                                            Mp3Files.mp3(Mp3Files.NO_HEADER_32000));
        int refused = 0;
        for (int i = 0; i < DAMAGED; i++)
        {
            final byte[] sound = sounds.get(i % sounds.size()).clone();
            for (int change = 0; change <= i % 10; change++)
            {
                sound[random.nextInt(sound.length)] = (byte) random.nextInt();
            }
            try
            {
                assertTrue(decode(sound).getFrames() < 100_000);
            }
            catch (final AudioDecodingException exception)
            {
                refused++;
            }
            catch (final IOException exception)
            {
                throw new AssertionError(exception);
            }
        }
        assertTrue(refused > 0 && refused < DAMAGED);
    }

    /**
     * The frame limit is the one given, positive.
     */
    @Test
    void testLimit()
    {
        assertEquals(PcmDecoding.DEFAULT_MAX_FRAMES, new Mp3Decoder().getMaxFrames());
        assertEquals(12, new Mp3Decoder(12).getMaxFrames());
        assertThrows(IllegalArgumentException.class, () -> new Mp3Decoder(0));
    }
}
