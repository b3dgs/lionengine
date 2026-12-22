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
package com.b3dgs.lionengine.audio.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;

/**
 * Tests of the pan, the pitch and the low-pass filter of the voices of the {@link SoftwareMixer}, headless, the test
 * mixing the buffers (ADR-0213, REQ-AUDIO-014, REQ-AUDIO-016): the balance of each channel, the playback rate given at
 * the play and changed later, the response of the filter, its bypass and its state kept across a change, and no
 * allocation while mixing with them.
 */
final class SoftwareMixerEffectsTest
{
    /** Output rate. */
    private static final int RATE = 44_100;
    /** Frames of a buffer of the tests. */
    private static final int FRAMES = 64;
    /** Output stereo format. */
    private static final PcmFormat STEREO = new PcmFormat(RATE, PcmFormat.STEREO);
    /** Output-rate mono format. */
    private static final PcmFormat MONO = new PcmFormat(RATE, PcmFormat.MONO);
    /** Value of the constant sounds. */
    private static final int VALUE = 1_000;
    /** Cutoff of the filter tests, in Hz. */
    private static final double CUTOFF = 1_000.0;
    /** Mixes of the allocation test. */
    private static final int ITERATIONS = 2_000;
    /** Bytes tolerated by the allocation test. */
    private static final long ALLOCATION_TOLERANCE = 1_024L;

    /**
     * Creates a sound of a constant value.
     *
     * @param format The format.
     * @param frames The frames.
     * @param value The value of every sample.
     * @return The sound.
     */
    private static PcmBuffer constant(PcmFormat format, int frames, int value)
    {
        final short[] samples = new short[frames * format.channels()];
        Arrays.fill(samples, (short) value);
        return new PcmBuffer(format, samples);
    }

    /**
     * Creates a mono ramp: frame {@code i} has the value {@code i}.
     *
     * @param frames The frames.
     * @return The sound.
     */
    private static PcmBuffer ramp(int frames)
    {
        final short[] samples = new short[frames];
        for (int i = 0; i < frames; i++)
        {
            samples[i] = (short) i;
        }
        return new PcmBuffer(MONO, samples);
    }

    /**
     * Reads a sample of a mixed buffer.
     *
     * @param bytes The buffer.
     * @param frame The frame.
     * @param channel The channel, {@code 0} left, {@code 1} right.
     * @return The sample.
     */
    private static int sample(byte[] bytes, int frame, int channel)
    {
        final int index = (frame * 2 + channel) * 2;
        return (short) (bytes[index] & 0xFF | bytes[index + 1] << 8);
    }

    /** The inbox. */
    private final InboxSpy inbox = new InboxSpy();
    /** The mixer. */
    private final SoftwareMixer mixer = new SoftwareMixer(inbox, 4, RATE, FRAMES);
    /** The bytes of a buffer. */
    private final byte[] bytes = new byte[mixer.getBufferBytes()];

    /**
     * Mixes one buffer.
     */
    private void mix()
    {
        assertTrue(mixer.mix(bytes));
    }

    /**
     * Asserts every frame of the buffer has a value on each channel.
     *
     * @param left The value of the left channel.
     * @param right The value of the right channel.
     */
    private void assertAll(int left, int right)
    {
        for (int i = 0; i < FRAMES; i++)
        {
            assertEquals(left, sample(bytes, i, 0), "Left of frame " + i);
            assertEquals(right, sample(bytes, i, 1), "Right of frame " + i);
        }
    }

    /**
     * The pan is a balance: centered, both channels at the gain; toward a side, the other channel is scaled by
     * {@code 1 - |pan|}, from the first buffer when given at the play, from the next one when changed; a stereo sound
     * keeps its channels.
     */
    @Test
    void testPan()
    {
        final PcmBuffer mono = constant(MONO, 8 * FRAMES, VALUE);
        final int voice = mixer.play(mono, 1.0, Audio.MIN_PAN, Audio.NORMAL_PITCH, Audio.NO_LOW_PASS, false);

        mix();
        assertAll(VALUE, 0);
        mixer.setPan(voice, 0.5);
        assertEquals(0.5, mixer.find(voice).getPan());
        mix();
        assertAll(VALUE / 2, VALUE);
        mixer.setPan(voice, Audio.CENTER_PAN);
        mix();
        assertAll(VALUE, VALUE);
        mixer.setPan(voice, Audio.MAX_PAN);
        mix();
        assertAll(0, VALUE);
        mixer.stop(voice);

        final short[] samples = new short[2 * FRAMES * PcmFormat.STEREO];
        for (int i = 0; i < samples.length; i += 2)
        {
            samples[i] = (short) VALUE;
            samples[i + 1] = (short) (2 * VALUE);
        }
        mixer.play(new PcmBuffer(STEREO, samples), 0.5, -0.25, Audio.NORMAL_PITCH, Audio.NO_LOW_PASS, false);
        mix();
        assertAll(VALUE / 2, 3 * VALUE / 4);
    }

    /**
     * The pitch multiplies the playback rate, from the first buffer when given at the play, from where the voice is
     * when changed; a voice of pitch {@code 2} ends in half the buffers, one of pitch {@code 0.5} in twice as many.
     */
    @Test
    void testPitch()
    {
        final int voice = mixer.play(ramp(8 * FRAMES), 1.0, Audio.CENTER_PAN, Audio.MAX_PITCH, Audio.NO_LOW_PASS, false);

        mix();
        assertEquals(2.0, mixer.find(voice).getPitch());
        for (int i = 0; i < FRAMES; i++)
        {
            assertEquals(2 * i, sample(bytes, i, 0), "Frame " + i);
        }
        mixer.setPitch(voice, Audio.MIN_PITCH);
        mix();
        for (int i = 0; i < FRAMES; i += 2)
        {
            assertEquals(2 * FRAMES + i / 2, sample(bytes, i, 1), "Frame " + i);
        }
        mixer.setPitch(voice, Audio.NORMAL_PITCH);
        mix();
        for (int i = 0; i < FRAMES; i++)
        {
            assertEquals(2 * FRAMES + FRAMES / 2 + i, sample(bytes, i, 0), "Frame " + i);
        }
        mixer.stop(voice);

        final int fast = mixer.play(ramp(4 * FRAMES), 1.0, Audio.CENTER_PAN, Audio.MAX_PITCH, Audio.NO_LOW_PASS, false);
        final int slow = mixer.play(ramp(FRAMES), 1.0, Audio.CENTER_PAN, Audio.MIN_PITCH, Audio.NO_LOW_PASS, false);
        mix();
        mix();
        assertTrue(mixer.isPlaying(fast));
        assertTrue(mixer.isPlaying(slow));
        mix();
        assertFalse(mixer.isPlaying(fast));
        assertFalse(mixer.isPlaying(slow));
    }

    /**
     * The one-pole filter follows {@code y += a × (x - y)} with {@code a = 1 - exp(-2 pi × cutoff / rate)} from rest;
     * at or above half the output rate, or without cutoff, the sound passes unchanged.
     */
    @Test
    void testLowPass()
    {
        final PcmBuffer sound = constant(MONO, 4 * FRAMES, VALUE);
        mixer.play(sound, 1.0, Audio.CENTER_PAN, Audio.NORMAL_PITCH, CUTOFF, false);

        mix();

        final double coefficient = 1.0 - Math.exp(-2.0 * Math.PI * CUTOFF / RATE);
        double expected = 0.0;
        for (int i = 0; i < FRAMES; i++)
        {
            expected += (VALUE - expected) * coefficient;
            final int truncated = (int) expected;
            assertEquals(truncated, sample(bytes, i, 0), 1.0, "Left of frame " + i);
            assertEquals(truncated, sample(bytes, i, 1), 1.0, "Right of frame " + i);
        }
        assertTrue(sample(bytes, 0, 0) < VALUE / 4);
        mixer.close();

        final SoftwareMixer open = new SoftwareMixer(inbox, 2, RATE, FRAMES);
        open.play(sound, 1.0, Audio.CENTER_PAN, Audio.NORMAL_PITCH, RATE / 2.0, false);
        open.play(sound, 1.0, Audio.CENTER_PAN, Audio.NORMAL_PITCH, Audio.NO_LOW_PASS, false);
        assertTrue(open.mix(bytes));
        assertAll(2 * VALUE, 2 * VALUE);
        open.close();
    }

    /**
     * A change of the cutoff keeps the state of the filter: removing the filter of a settled voice and setting it again
     * makes no jump; a high frequency is attenuated.
     */
    @Test
    void testLowPassState()
    {
        final int voice = mixer.play(constant(MONO, 64 * FRAMES, VALUE), 1.0, false);
        mix();
        assertAll(VALUE, VALUE);
        mixer.setLowPass(voice, CUTOFF);
        mix();
        assertAll(VALUE, VALUE);
        mixer.setLowPass(voice, Audio.NO_LOW_PASS);
        mix();
        assertAll(VALUE, VALUE);
        mixer.stop(voice);

        final short[] samples = new short[4 * FRAMES];
        for (int i = 0; i < samples.length; i++)
        {
            samples[i] = (short) ((i & 1) == 0 ? VALUE : -VALUE);
        }
        mixer.play(new PcmBuffer(MONO, samples), 1.0, Audio.CENTER_PAN, Audio.NORMAL_PITCH, CUTOFF, false);
        mix();
        mix();
        for (int i = 0; i < FRAMES; i++)
        {
            assertTrue(Math.abs(sample(bytes, i, 0)) < VALUE / 4, "Frame " + i);
        }
    }

    /**
     * Invalid pans, pitches and cutoffs are refused at the play and later, whatever the voice; valid ones on an
     * unknown voice change nothing.
     */
    @Test
    void testRefused()
    {
        final PcmBuffer sound = constant(MONO, FRAMES, VALUE);
        final RampStream stream = new RampStream(MONO, FRAMES);
        assertThrows(IllegalArgumentException.class,
                     () -> mixer.play(sound, 1.0, 1.5, Audio.NORMAL_PITCH, Audio.NO_LOW_PASS, false));
        assertThrows(IllegalArgumentException.class,
                     () -> mixer.play(sound, 1.0, Audio.CENTER_PAN, Double.NaN, Audio.NO_LOW_PASS, false));
        assertThrows(IllegalArgumentException.class,
                     () -> mixer.play(stream, 1.0, Audio.CENTER_PAN, Audio.NORMAL_PITCH, 0.0));
        assertThrows(IllegalArgumentException.class, () -> mixer.setPan(1, -2.0));
        assertThrows(IllegalArgumentException.class, () -> mixer.setPitch(1, 3.0));
        assertThrows(IllegalArgumentException.class, () -> mixer.setLowPass(1, -CUTOFF));
        mixer.setPan(1, Audio.MAX_PAN);
        mixer.setPitch(1, Audio.MAX_PITCH);
        mixer.setLowPass(1, CUTOFF);

        assertEquals(0, stream.getCalls());
        assertNull(mixer.find(1));
        final int voice = mixer.play(sound, 1.0, false);
        assertEquals(1, voice);
        assertEquals(Audio.CENTER_PAN, mixer.find(voice).getPan());
        assertEquals(Audio.NORMAL_PITCH, mixer.find(voice).getPitch());
    }

    /**
     * Mixing voices panned, pitched and filtered, a buffer and a stream, allocates nothing.
     */
    @Test
    void testNoAllocation()
    {
        final SoftwareMixer busy = new SoftwareMixer(new InboxSpy(), 4, RATE, FRAMES);
        final byte[] buffer = new byte[busy.getBufferBytes()];
        final short[] samples = new short[FRAMES * PcmFormat.STEREO];
        busy.play(new PcmBuffer(STEREO, samples), 0.5, -0.5, 1.5, CUTOFF, true);
        busy.play(new RampStream(new PcmFormat(32_000, PcmFormat.MONO), -1L), 0.5, 0.25, Audio.MIN_PITCH, CUTOFF);
        busy.play(constant(MONO, FRAMES, VALUE), 0.5, Audio.MAX_PAN, Audio.MAX_PITCH, Audio.NO_LOW_PASS, true);
        for (int i = 0; i < ITERATIONS; i++)
        {
            busy.mix(buffer);
        }

        final long allocated = AllocationMeasure.steadyState(() -> mixAll(busy, buffer), ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, "Allocated " + allocated + " bytes");
        assertTrue(busy.isPlaying(1));
        assertTrue(busy.isPlaying(2));
        assertTrue(busy.isPlaying(3));
    }

    /**
     * Mixes the measured buffers.
     *
     * @param target The mixer.
     * @param buffer The output buffer.
     */
    private static void mixAll(SoftwareMixer target, byte[] buffer)
    {
        for (int i = 0; i < ITERATIONS; i++)
        {
            target.mix(buffer);
        }
    }
}
