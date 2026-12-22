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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.PcmSource;

/**
 * Tests of {@link SonicArrangerDecoder} (ADR-0358): modules with and without their player, the player given alone or
 * taken from a module file, subsongs, tempo, the loop going on in the emulation (ADR-0453), and refused files and
 * arguments.
 */
final class SonicArrangerDecoderTest
{
    /** The stand-in player. */
    private static final byte[] PLAYER = Sc68TestMusic.player();
    /** The module of two subsongs, alone. */
    private static final byte[] MODULE = Sc68TestMusic.twoSubsongs();
    /** The module with its player. */
    private static final byte[] WITH_PLAYER = Sc68TestMusic.withPlayer(PLAYER, MODULE);

    /**
     * Decodes a file.
     *
     * @param decoder The decoder.
     * @param file The file.
     * @return The samples.
     * @throws IOException If reading fails.
     */
    private static PcmBuffer decode(SonicArrangerDecoder decoder, byte[] file) throws IOException
    {
        return decoder.decode(Sc68TestMusic.input(file));
    }

    /**
     * A module alone plays with the player given to the decoder, alone or taken from a module file, as the module with
     * its player does.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testModuleAlone() throws IOException
    {
        final short[] expected = Sc68TestMusic.samples(decode(new SonicArrangerDecoder(), WITH_PLAYER));
        final SonicArrangerDecoder player = new SonicArrangerDecoder(PLAYER);
        final SonicArrangerDecoder taken = new SonicArrangerDecoder(WITH_PLAYER);

        assertTrue(player.hasPlayer());
        assertTrue(taken.hasPlayer());
        assertFalse(new SonicArrangerDecoder().hasPlayer());
        assertEquals(Sc68TestMusic.TONE_FRAMES, expected.length / 2);
        assertArrayEquals(expected, Sc68TestMusic.samples(decode(player, MODULE)));
        assertArrayEquals(expected, Sc68TestMusic.samples(decode(taken, MODULE)));
        assertArrayEquals(expected, Sc68TestMusic.samples(decode(player, WITH_PLAYER)));
    }

    /**
     * Subsong 2, given per sound (ADR-0359), starts the player with {@code d0} = 1: the stand-in player plays an octave
     * lower, for its 50 ticks; streamed, it gives the same frames.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testSubsong() throws IOException
    {
        final SonicArrangerDecoder decoder = new SonicArrangerDecoder(PLAYER, Sc68TestMusic.RATE, Integer.MAX_VALUE);
        assertEquals(Sc68TestMusic.RATE, decoder.getSampleRate());
        assertEquals(Integer.MAX_VALUE, decoder.getMaxFrames());

        final PcmBuffer subsong2 = decoder.decode(Sc68TestMusic.input(MODULE), 2);
        final PcmBuffer subsong1 = decode(new SonicArrangerDecoder(PLAYER), MODULE);
        final short[] streamed = new short[Sc68TestMusic.TONE_FRAMES * PcmFormat.STEREO];
        final int frames;
        try (PcmSource source = decoder.open(Sc68TestMusic.input(MODULE), 2))
        {
            frames = source.read(streamed, 0, Sc68TestMusic.TONE_FRAMES);
        }

        assertEquals(Sc68TestMusic.TONE_FRAMES / 2, subsong2.getFrames());
        assertEquals(subsong2.getFrames(), frames);
        assertArrayEquals(Sc68TestMusic.samples(subsong2), Arrays.copyOf(streamed, frames * PcmFormat.STEREO));
        final double ratio = (double) Sc68TestMusic.signChanges(Sc68TestMusic.samples(subsong1))
                             / Sc68TestMusic.signChanges(Sc68TestMusic.samples(subsong2));
        assertEquals(4.0, ratio, 0.1);
    }

    /**
     * A source ends after the first play of its subsong, keeps its emulation and goes on with it at the loop
     * (ADR-0453): the player loops the song by itself, at its restart position, so the frames after the end of 3 ticks
     * are those of the ticks after it, at the tempo and at a fractional replay rate; the blinking player, silent at the
     * even ticks, would start silent again after an opening. The source goes on only once ended, once, and not after
     * its close.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testLoopGoesOn() throws IOException
    {
        final byte[] blinking = Sc68TestMusic.blinkingPlayer();
        final SonicArrangerDecoder[] decoders =
        {
            new SonicArrangerDecoder(blinking),
            new SonicArrangerDecoder(blinking, Sc68TestMusic.RATE, Integer.MAX_VALUE, 709_379.0 / 14_321.0)
        };
        final byte[] shortModule = Sc68TestMusic.module(3, 50);
        final byte[] longModule = Sc68TestMusic.module(9, 50);
        for (final SonicArrangerDecoder decoder : decoders)
        {
            final short[] expected = Sc68TestMusic.samples(decoder.decode(Sc68TestMusic.input(longModule)));
            final int first = decoder.decode(Sc68TestMusic.input(shortModule)).getFrames();
            final int total = expected.length / PcmFormat.STEREO;
            final short[] looped = new short[expected.length];
            final PcmSource source = decoder.open(Sc68TestMusic.input(shortModule));

            assertFalse(source.continueLoop());
            assertEquals(first, source.read(looped, 0, total));
            assertEquals(0, source.read(looped, 0, 1));
            assertTrue(source.continueLoop());
            assertFalse(source.continueLoop());
            assertEquals(total - first, source.read(looped, first * PcmFormat.STEREO, total - first));
            assertArrayEquals(expected, looped);

            source.close();
            assertThrows(IllegalStateException.class, source::continueLoop);
        }
        assertEquals(3 * 882, decoders[0].decode(Sc68TestMusic.input(shortModule)).getFrames());
    }

    /**
     * The tempo of a subsong is its replay rate: 40 ticks at 25 Hz last 1.6 s.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testTempo() throws IOException
    {
        assertEquals(Sc68TestMusic.RATE * 8 / 5, decode(new SonicArrangerDecoder(PLAYER), Sc68TestMusic.module(40, 25)).getFrames());
    }

    /**
     * A module alone without a player, data that is not a module or a module not at the start, a subsong the module
     * does not have, a subsong without length, an empty file and a file above the size limit are refused.
     */
    @Test
    void testRefusedFiles()
    {
        final SonicArrangerDecoder none = new SonicArrangerDecoder();
        final SonicArrangerDecoder player = new SonicArrangerDecoder(PLAYER);
        final byte[] shifted = new byte[MODULE.length + 2];
        System.arraycopy(MODULE, 0, shifted, 2, MODULE.length);
        final byte[] empty = Sc68TestMusic.module(new int[][]
        {
            {
                0, 4, 0, 0, 0, 50
            }
        }, new int[][]
        {
            {
                0, 0, 0, 0
            }
        }, new int[4][2]);
        final ByteArrayInputStream alone = Sc68TestMusic.input(MODULE);
        final ByteArrayInputStream playerOnly = Sc68TestMusic.input(PLAYER);
        final ByteArrayInputStream shiftedInput = Sc68TestMusic.input(shifted);
        final ByteArrayInputStream third = Sc68TestMusic.input(MODULE);
        final ByteArrayInputStream emptyInput = Sc68TestMusic.input(empty);
        final ByteArrayInputStream nothing = Sc68TestMusic.input(new byte[0]);
        final ByteArrayInputStream big = Sc68TestMusic.input(new byte[Sc68Decoder.MAX_FILE_BYTES + 1]);

        assertThrows(AudioDecodingException.class, () -> none.open(alone));
        assertThrows(AudioDecodingException.class, () -> player.open(playerOnly));
        assertThrows(AudioDecodingException.class, () -> player.open(shiftedInput));
        assertThrows(AudioDecodingException.class, () -> player.open(third, 3));
        assertThrows(IllegalArgumentException.class, () -> player.open(third, 0));
        assertThrows(AudioDecodingException.class, () -> player.open(emptyInput));
        assertThrows(AudioDecodingException.class, () -> player.open(nothing));
        assertThrows(AudioDecodingException.class, () -> player.open(big));
        assertThrows(IllegalArgumentException.class, () -> player.open(null));
    }

    /**
     * Crafted modules are refused at once: a subsong without speed whose positions of 60,000 rows would never reach a
     * limit of ticks, and one whose tempo puts that limit far beyond an hour of music (ADR-0464).
     */
    @Test
    void testCraftedModulesRefusedAtOnce()
    {
        final int[][] positions = new int[60_000][4];
        final int[][] notes = new int[60_000][2];
        final SonicArrangerDecoder decoder = new SonicArrangerDecoder(PLAYER);
        final int[][] crafted =
        {
            {
                0, 60_000, 0, 59_999, 0, 50
            },
            {
                1, 60_000, 0, 59_999, 0, 65_535
            }
        };
        for (final int[] subsong : crafted)
        {
            final ByteArrayInputStream input = Sc68TestMusic.input(Sc68TestMusic.module(new int[][]
            {
                subsong
            }, positions, notes));

            assertTimeoutPreemptively(Duration.ofSeconds(5L),
                                      () -> assertThrows(AudioDecodingException.class, () -> decoder.open(input)));
        }
    }

    /**
     * A broken subsong, outside its positions, refuses itself only: the other ones of the module play (ADR-0464).
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testBrokenSubsongAside() throws IOException
    {
        final byte[] module = Sc68TestMusic.module(new int[][]
        {
            {
                1, 50, 0, 0, 0, 50
            },
            {
                1, 50, 7, 9, 7, 50
            }
        }, new int[1][4], new int[50][2]);
        final SonicArrangerDecoder decoder = new SonicArrangerDecoder(PLAYER);

        assertEquals(Sc68TestMusic.RATE, decode(decoder, module).getFrames());
        final ByteArrayInputStream second = Sc68TestMusic.input(module);
        assertThrows(AudioDecodingException.class, () -> decoder.open(second, 2));
    }

    /**
     * Bytes without the jump table of a player, a player above the size limit, a {@code null} player, a subsong below
     * 1, a rate out of range and a frame limit that is not positive are refused.
     */
    @Test
    void testRefusedSettings()
    {
        final byte[] notPlayer = Arrays.copyOf(PLAYER, PLAYER.length);
        notPlayer[0x18] = 0;
        final byte[] bigPlayer = Arrays.copyOf(PLAYER, SonicArrangerDecoder.MAX_PLAYER_BYTES + 2);
        final int rate = Sc68TestMusic.RATE;

        assertThrows(IllegalArgumentException.class, () -> new SonicArrangerDecoder(notPlayer));
        assertThrows(IllegalArgumentException.class, () -> new SonicArrangerDecoder(new byte[4]));
        assertThrows(IllegalArgumentException.class, () -> new SonicArrangerDecoder(MODULE));
        assertThrows(IllegalArgumentException.class, () -> new SonicArrangerDecoder(bigPlayer));
        assertThrows(IllegalArgumentException.class, () -> new SonicArrangerDecoder(null));
        assertThrows(IllegalArgumentException.class, () -> new SonicArrangerDecoder(PLAYER, 100, 1));
        assertThrows(IllegalArgumentException.class, () -> new SonicArrangerDecoder(PLAYER, rate, 0));
    }

    /**
     * The entry code is 104 bytes: three branches, then the calls of the player placed right after it.
     */
    @Test
    void testEntry()
    {
        final byte[] code = SonicArrangerEntry.code(SonicArrangerEntry.THRESHOLD);

        assertEquals(SonicArrangerEntry.SIZE, code.length);
        assertArrayEquals(new byte[]
        {
            0x60, 0x00, 0x00, 0x0A, 0x60, 0x00, 0x00, 0x28, 0x60, 0x00, 0x00, 0x32
        }, Arrays.copyOf(code, 12));
        // jsr to the init entry of the player (offset 104) from offset 28.
        assertArrayEquals(new byte[]
        {
            0x4E, (byte) 0xBA, 0x00, 0x4A
        }, Arrays.copyOfRange(code, 28, 32));
    }
}
