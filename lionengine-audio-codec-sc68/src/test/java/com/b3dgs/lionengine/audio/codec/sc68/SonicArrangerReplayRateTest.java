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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.DecoderSettings;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmDecoding;
import com.b3dgs.lionengine.audio.PcmSource;

/**
 * Tests of the replay rate of {@link SonicArrangerDecoder} (issue 1401): the ticks of the blinking stand-in player are
 * found on the decoded frames, where the play entry switches the volume of its tone.
 */
final class SonicArrangerReplayRateTest
{
    /** Settings without frame limit. */
    private static final DecoderSettings UNLIMITED = new DecoderSettings(Sc68TestMusic.RATE, Integer.MAX_VALUE);
    /** The rate of the CIA timer of Lionheart: 709,379 / 14,321 Hz. */
    private static final double CIA_RATE = 709_379.0 / 14_321.0;
    /** The ticks of the module of the tests. */
    private static final int TICKS = 64;
    /** The blinking stand-in player. */
    private static final byte[] PLAYER = Sc68TestMusic.blinkingPlayer();
    /** The module of {@link #TICKS} ticks at 50 Hz. */
    private static final byte[] MODULE = Sc68TestMusic.module(TICKS, 50);
    /** The amplitude above which a frame is heard. */
    private static final int HEARD = 1_000;
    /** The silent frames before a frame heard that start a tick. */
    private static final int SILENCE = 64;

    /**
     * Returns the first frame of each heard part following a silence: the start of the odd ticks.
     *
     * @param buffer The frames.
     * @return The frame indices.
     */
    private static int[] edges(PcmBuffer buffer)
    {
        final short[] samples = Sc68TestMusic.samples(buffer);
        final int[] edges = new int[TICKS];
        int count = 0;
        int silent = SILENCE;
        for (int frame = 0; frame < buffer.getFrames(); frame++)
        {
            if (Math.abs(samples[frame * 2]) > HEARD)
            {
                if (silent >= SILENCE)
                {
                    edges[count] = frame;
                    count++;
                }
                silent = 0;
            }
            else
            {
                silent++;
            }
        }
        return Arrays.copyOf(edges, count);
    }

    /**
     * Decodes the module.
     *
     * @param decoder The decoder.
     * @return The frames.
     * @throws IOException If reading fails.
     */
    private static PcmBuffer decode(SonicArrangerDecoder decoder) throws IOException
    {
        return decoder.decode(Sc68TestMusic.input(MODULE));
    }

    /**
     * Without a replay rate, the ticks follow the tempo, a tick at each pass of 882 frames at 50 Hz, as before the
     * replay rate.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testTempo() throws IOException
    {
        final SonicArrangerDecoder decoder = new SonicArrangerDecoder(PLAYER, UNLIMITED);
        final PcmBuffer buffer = decode(decoder);
        final int[] edges = edges(buffer);

        assertEquals(0.0, decoder.getReplayRate());
        assertEquals(TICKS * 882, buffer.getFrames());
        assertEquals(TICKS / 2, edges.length);
        for (int i = 0; i < edges.length; i++)
        {
            assertEquals((float) ((2 * i + 1) * 882), (float) edges[i], 1.0F);
        }
    }

    /**
     * A fractional replay rate spaces the ticks by 1 / rate on average, each one late by less than a pass, at every
     * sample rate; the subsong lasts its ticks divided by the rate.
     *
     * @param sampleRate The sample rate in Hz.
     * @throws IOException If reading fails.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        8_000, 22_050, 44_100, 48_000, 96_000
    })
    void testFractional(int sampleRate) throws IOException
    {
        final DecoderSettings settings = new DecoderSettings(sampleRate, Integer.MAX_VALUE);
        final SonicArrangerDecoder decoder = new SonicArrangerDecoder(PLAYER, CIA_RATE, settings);
        final PcmBuffer buffer = decode(decoder);
        final int[] edges = edges(buffer);
        final int pass = SonicArrangerPace.passFrames(SonicArrangerPace.PASS_RATE, sampleRate);
        final double tick = sampleRate / CIA_RATE;

        assertEquals(CIA_RATE, decoder.getReplayRate());
        assertEquals(TICKS * tick, buffer.getFrames(), pass);
        assertEquals(TICKS / 2, edges.length);
        for (int i = 0; i < edges.length; i++)
        {
            final double due = (2 * i + 1) * tick;
            assertTrue(edges[i] >= due - 1 && edges[i] < due + pass + 1, i + ": " + edges[i] + " for " + due);
        }
        final double period = (edges[edges.length - 1] - edges[0]) / (double) (TICKS - 2);
        assertEquals(tick, period, (pass + 2.0) / (TICKS - 2));
    }

    /**
     * An integer replay rate plays a tick at each pass of the emulation at that rate, whatever the tempo: 25 Hz for a
     * module of tempo 50 doubles its length, streamed as decoded.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testInteger() throws IOException
    {
        final SonicArrangerDecoder decoder = new SonicArrangerDecoder(PLAYER, 25.0, UNLIMITED);
        final PcmBuffer buffer = decode(decoder);
        final int[] edges = edges(buffer);
        final PcmBuffer streamed;
        try (PcmSource source = decoder.open(Sc68TestMusic.input(MODULE)))
        {
            streamed = Sc68TestMusic.stream(source);
        }

        assertEquals(TICKS * 1_764, buffer.getFrames());
        for (int i = 0; i < edges.length; i++)
        {
            assertEquals((float) ((2 * i + 1) * 1_764), (float) edges[i], 1.0F);
        }
        assertArrayEquals(Sc68TestMusic.samples(buffer), Sc68TestMusic.samples(streamed));
    }

    /**
     * A replay rate out of range or not a number, and a subsong longer than an hour at the replay rate, are refused.
     */
    @Test
    void testRefused()
    {
        final double low = Math.nextDown(SonicArrangerDecoder.MIN_REPLAY_RATE);
        final double high = Math.nextUp(SonicArrangerDecoder.MAX_REPLAY_RATE);
        final int[][] notes = new int[64][2];
        final byte[] long1 = Sc68TestMusic.module(new int[][]
        {
            {
                255, 64, 0, 0, 0, 50
            }
        }, new int[][]
        {
            {
                0, 0, 0, 0
            }
        }, notes);
        final SonicArrangerDecoder slow = new SonicArrangerDecoder(PLAYER,
                                                                   SonicArrangerDecoder.MIN_REPLAY_RATE,
                                                                   UNLIMITED);
        final ByteArrayInputStream input = Sc68TestMusic.input(long1);

        assertThrows(IllegalArgumentException.class, () -> new SonicArrangerDecoder(PLAYER, low, UNLIMITED));
        assertThrows(IllegalArgumentException.class, () -> new SonicArrangerDecoder(PLAYER, low));
        assertThrows(IllegalArgumentException.class, () -> new SonicArrangerDecoder(PLAYER, high, UNLIMITED));
        assertThrows(IllegalArgumentException.class, () -> new SonicArrangerDecoder(PLAYER, Double.NaN, UNLIMITED));
        assertThrows(AudioDecodingException.class, () -> slow.open(input));
    }

    /**
     * The player and the rate alone give the sample rate and the frame limit of the other decoders (ADR-0464).
     */
    @Test
    void testDefaults()
    {
        final SonicArrangerDecoder decoder = new SonicArrangerDecoder(PLAYER, CIA_RATE);

        assertTrue(decoder.hasPlayer());
        assertEquals(CIA_RATE, decoder.getReplayRate());
        assertEquals(DecoderSettings.DEFAULT_SAMPLE_RATE, decoder.getSampleRate());
        assertEquals(PcmDecoding.DEFAULT_MAX_FRAMES, decoder.getMaxFrames());
    }
}
