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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.Reverb;

/**
 * Tests of the reverberation of the {@link SoftwareMixer}, headless, the test mixing the buffers (ADR-0597,
 * REQ-AUDIO-018): the sounds that send nothing unchanged, the echoes after the end of a sound, their decay, their
 * loudness, their damping, their two channels, the pause, a change of place, the silence after them, and no allocation.
 */
final class SoftwareMixerReverbTest
{
    /** Output rate. */
    private static final int RATE = 44_100;
    /** Frames of a buffer. */
    private static final int FRAMES = 441;
    /** Buffers of a second. */
    private static final int SECOND = RATE / FRAMES;
    /** Format of the sounds. */
    private static final PcmFormat MONO = new PcmFormat(RATE, PcmFormat.MONO);
    /** Largest sample of the noise. */
    private static final int LOUD = 8_000;
    /** Seed of the noise. */
    private static final long SEED = 42L;
    /** Mixes of the allocation test. */
    private static final int ITERATIONS = 200;
    /** Bytes tolerated by the allocation test. */
    private static final long ALLOCATION_TOLERANCE = 1_024L;
    /** A place without damping, whose echoes last a second. */
    private static final Reverb PLAIN = new Reverb(1.0, Audio.NO_LOW_PASS);

    /**
     * Creates a noise.
     *
     * @param frames The frames.
     * @return The sound.
     */
    private static PcmBuffer noise(int frames)
    {
        final SplittableRandom random = new SplittableRandom(SEED);
        final short[] samples = new short[frames];
        for (int i = 0; i < frames; i++)
        {
            samples[i] = (short) (random.nextInt(2 * LOUD) - LOUD);
        }
        return new PcmBuffer(MONO, samples);
    }

    /**
     * Plays a sound in the center, sent to the reverberation.
     *
     * @param target The mixer.
     * @param sound The sound.
     * @param gain The gain.
     * @param send The send.
     * @param looping {@code true} to loop.
     * @return The voice.
     */
    private static int play(SoftwareMixer target, PcmBuffer sound, double gain, double send, boolean looping)
    {
        return target.play(sound, gain, Audio.CENTER_PAN, Audio.NORMAL_PITCH, Audio.NO_LOW_PASS, send, looping);
    }

    /** The mixer. */
    private final SoftwareMixer mixer = new SoftwareMixer(new InboxSpy(), 4, RATE, FRAMES);
    /** The bytes of a buffer. */
    private final byte[] bytes = new byte[mixer.getBufferBytes()];

    /**
     * Mixes buffers and measures a channel.
     *
     * @param buffers The buffers.
     * @param channel The channel, {@code 0} left, {@code 1} right.
     * @return The root mean square of the samples.
     */
    private double measure(int buffers, int channel)
    {
        double energy = 0.0;
        for (int i = 0; i < buffers; i++)
        {
            assertTrue(mixer.mix(bytes));
            for (int frame = 0; frame < FRAMES; frame++)
            {
                final double sample = sample(frame, channel);
                energy += sample * sample;
            }
        }
        return Math.sqrt(energy / (buffers * FRAMES));
    }

    /**
     * Reads a sample of the last buffer.
     *
     * @param frame The frame.
     * @param channel The channel.
     * @return The sample.
     */
    private int sample(int frame, int channel)
    {
        final int index = (frame * 2 + channel) * 2;
        return (short) (bytes[index] & 0xFF | bytes[index + 1] << 8);
    }

    /**
     * Without a send, a sound is mixed as without reverberation and leaves silence behind it.
     */
    @Test
    void testDry()
    {
        final PcmBuffer sound = noise(FRAMES);
        mixer.setReverb(Reverb.CAVE);
        mixer.play(sound, 1.0, false);
        measure(1, 0);
        final short[] samples = new short[FRAMES];
        sound.readFrames(0, samples, 0, FRAMES);
        for (int i = 0; i < FRAMES; i++)
        {
            assertEquals(samples[i], sample(i, 0));
        }
        assertEquals(0.0, measure(SECOND, 0));
    }

    /**
     * The sound itself is not changed by its send: the first echo comes after it, on both channels, which differ, and
     * goes on once its voice ended or was stopped.
     */
    @Test
    void testEchoes()
    {
        final PcmBuffer sound = noise(FRAMES);
        final int voice = play(mixer, sound, 1.0, 1.0, false);
        measure(1, 0);
        final short[] samples = new short[FRAMES];
        sound.readFrames(0, samples, 0, FRAMES);
        for (int i = 0; i < FRAMES; i++)
        {
            assertEquals(samples[i], sample(i, 0));
            assertEquals(samples[i], sample(i, 1));
        }
        mixer.stop(voice);
        measure(4, 0);
        int different = 0;
        int left = 0;
        int right = 0;
        for (int i = 0; i < FRAMES; i++)
        {
            left = Math.max(left, Math.abs(sample(i, 0)));
            right = Math.max(right, Math.abs(sample(i, 1)));
            different = Math.max(different, Math.abs(sample(i, 0) - sample(i, 1)));
        }
        assertTrue(left > LOUD / 100, "Left " + left);
        assertTrue(right > LOUD / 100, "Right " + right);
        assertTrue(different > LOUD / 100, "Difference " + different);
    }

    /**
     * The echoes fall by 60 decibels over the decay: by 30 over half of it, whatever the place.
     *
     * @param decay The decay, in seconds.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.6, 1.0, 3.0
    })
    void testDecay(double decay)
    {
        mixer.setReverb(new Reverb(decay, Audio.NO_LOW_PASS));
        play(mixer, noise(RATE), 1.0, 1.0, false);
        measure(SECOND, 0);
        measure(10, 0);
        final double early = measure(10, 0);
        measure((int) (SECOND * decay / 2.0) - 10, 0);
        final double late = measure(10, 0);

        assertEquals(-30.0, 20.0 * Math.log10(late / early), 3.0);
    }

    /**
     * The echoes of a sustained sound sent entirely are about as loud as itself, whatever the place, and follow its
     * send and its gain.
     *
     * @param decay The decay, in seconds.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.2, 1.0, 5.0
    })
    void testLoudness(double decay)
    {
        mixer.setReverb(new Reverb(decay, Audio.NO_LOW_PASS));
        final int voice = play(mixer, noise(10 * RATE), 1.0, 1.0, true);
        measure((int) (decay * SECOND), 0);
        final double dry = LOUD / Math.sqrt(3.0);
        // The sound and its echoes do not follow each other: their powers add.
        assertEquals(dry * Math.sqrt(2.0), measure(4 * SECOND, 0), dry * 0.15);
        assertEquals(dry * Math.sqrt(2.0), measure(4 * SECOND, 1), dry * 0.15);

        mixer.setReverbSend(voice, 0.5);
        measure((int) (decay * SECOND), 0);
        assertEquals(dry * Math.sqrt(1.25), measure(4 * SECOND, 0), dry * 0.1);
    }

    /**
     * A lower damping gives duller echoes: the high frequencies die first.
     */
    @Test
    void testDamping()
    {
        mixer.setReverb(PLAIN);
        play(mixer, noise(FRAMES), 1.0, 1.0, false);
        measure(SECOND / 5, 0);
        final double clear = brightness();
        measure(3 * SECOND, 0);

        mixer.setReverb(new Reverb(PLAIN.decay(), 1_500.0));
        play(mixer, noise(FRAMES), 1.0, 1.0, false);
        measure(SECOND / 5, 0);
        final double dull = brightness();

        assertTrue(dull < clear / 3.0, dull + " against " + clear);
    }

    /**
     * Measures the part of the high frequencies in the last buffer.
     *
     * @return The mean difference between two samples in a row, over the mean sample.
     */
    private double brightness()
    {
        double steps = 0.0;
        double level = 0.0;
        for (int i = 1; i < FRAMES; i++)
        {
            steps += Math.abs(sample(i, 0) - sample(i - 1, 0));
            level += Math.abs(sample(i, 0));
        }
        return steps / level;
    }

    /**
     * The pause of the output holds the echoes, which go on after it; then they end: nothing is left, and the next
     * sound without send leaves silence.
     */
    @Test
    void testPauseThenSilence()
    {
        mixer.setReverb(PLAIN);
        play(mixer, noise(FRAMES), 1.0, 1.0, false);
        measure(20, 0);
        final double before = measure(5, 0);
        mixer.pauseOutput();
        assertEquals(0.0, measure(10 * SECOND, 0));
        mixer.resumeOutput();
        final double after = measure(5, 0);
        assertTrue(after > before / 3.0, after + " after " + before);

        measure(3 * SECOND, 0);
        assertEquals(0.0, measure(SECOND, 0));
        assertEquals(0.0, measure(SECOND, 1));
    }

    /**
     * Two mixers give the same echoes; a change of place keeps the echoes heard, which then last as long as in
     * the new one.
     */
    @Test
    void testChange()
    {
        final SoftwareMixer other = new SoftwareMixer(new InboxSpy(), 4, RATE, FRAMES);
        final byte[] expected = new byte[other.getBufferBytes()];
        play(mixer, noise(RATE), 0.5, 1.0, false);
        play(other, noise(RATE), 0.5, 1.0, false);
        for (int i = 0; i < SECOND + 10; i++)
        {
            measure(1, 0);
            other.mix(expected);
            assertArrayEquals(expected, bytes);
        }

        mixer.setReverb(new Reverb(Reverb.CAVE.decay(), Audio.NO_LOW_PASS));
        final double kept = measure(5, 0);
        assertTrue(kept > 0.0);
        measure(SECOND, 0);
        final double later = measure(5, 0);
        assertTrue(later > kept / 30.0, later + " after " + kept);
        other.close();
        mixer.close();
        assertFalse(mixer.mix(bytes));
    }

    /**
     * Mixing the echoes allocates nothing.
     */
    @Test
    void testNoAllocation()
    {
        mixer.setReverb(Reverb.HALL);
        play(mixer, noise(RATE), 0.5, 0.5, true);
        mixAll();

        final long allocated = AllocationMeasure.steadyState(this::mixAll, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, "Allocated " + allocated + " bytes");
    }

    /**
     * Mixes the measured buffers, the place changed at each of them.
     */
    private void mixAll()
    {
        for (int i = 0; i < ITERATIONS; i++)
        {
            mixer.setReverb((i & 1) == 0 ? Reverb.HALL : Reverb.ROOM);
            mixer.mix(bytes);
        }
    }
}
