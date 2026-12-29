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

import java.util.Arrays;

import com.b3dgs.lionengine.audio.Reverb;

/**
 * The reverberation of the {@link SoftwareMixer}: turns what the voices send, one channel, into the stereo echoes of a
 * {@link Reverb} (ADR-0597, REQ-AUDIO-018).
 *
 * <p>
 * A feedback delay network. The input goes through {@link #DIFFUSERS} all-pass filters in series, which spread each
 * sample over time without changing its loudness, then into {@link #LINES} delay lines of different lengths. The output
 * of each line is scaled so that it falls by 60 decibels over the decay, goes through a one-pole low-pass filter for
 * the damping, and the lines are mixed together by a Hadamard matrix, which keeps their energy, before they enter the
 * lines again. The even lines are heard on the left, the odd ones on the right, so that the two channels differ and the
 * echoes surround the listener. The input is scaled with the decay: a sustained sound gives echoes about as loud as
 * itself, whatever the place.
 * </p>
 *
 * <p>
 * Cost: nothing while no voice sends anything and the echoes are over, twice the decay after the last sound, 120
 * decibels below it; the lines are then emptied. The lines are allocated at the creation, mixing allocates nothing.
 * Mixing thread only.
 * </p>
 */
final class Reverberator
{
    /** Delay lines, a power of two. */
    private static final int LINES = 8;
    /** All-pass filters of the input. */
    private static final int DIFFUSERS = 4;
    /** Sample rate for which the lengths below are given, in Hz. */
    private static final double LENGTHS_RATE = 44_100.0;
    /** Lengths of the lines, prime numbers of frames from 23 to 63 ms. */
    private static final int[] LINE_LENGTHS =
    {
        1_031, 1_097, 1_327, 1_523, 1_801, 2_053, 2_311, 2_797
    };
    /** Lengths of the all-pass filters, prime numbers of frames from 3 to 13 ms. */
    private static final int[] DIFFUSER_LENGTHS =
    {
        149, 211, 401, 557
    };
    /** Signs of the input of each line: no row of the matrix, which would send the first echoes into one line. */
    private static final int[] INPUT_SIGNS =
    {
        1, 1, 1, -1, 1, 1, 1, -1
    };
    /** Signs of the output of each line on its channel, chosen for the least likeness of the two channels. */
    private static final int[] OUTPUT_SIGNS =
    {
        1, 1, 1, 1, 1, -1, -1, 1
    };
    /** Gain of the all-pass filters. */
    private static final double DIFFUSION = 0.6;
    /** Scale of the Hadamard matrix of {@link #LINES} rows, which keeps the energy. */
    private static final double MATRIX_SCALE = Math.sqrt(1.0 / LINES);
    /** Scale of the four lines heard on a channel. */
    private static final double OUTPUT_SCALE = 0.5;
    /** Natural logarithm of the fall of 60 decibels. */
    private static final double DECAY_LOG = Math.log(1_000.0);
    /** Decays after which the echoes are not heard any more. */
    private static final double TAIL_DECAYS = 2.0;

    /**
     * Creates lines of given lengths.
     *
     * @param lengths The lengths, in frames at {@link #LENGTHS_RATE}.
     * @param rate The output rate, in Hz.
     * @return The lines, silent.
     */
    private static double[][] createLines(int[] lengths, int rate)
    {
        final double[][] delays = new double[lengths.length][];
        for (int i = 0; i < delays.length; i++)
        {
            delays[i] = new double[Math.max(1, (int) Math.round(lengths[i] * rate / LENGTHS_RATE))];
        }
        return delays;
    }

    /** The output rate, in Hz. */
    private final int rate;
    /** What the voices send, one sample for each frame of a buffer. */
    private final double[] input;
    /** The delay lines. */
    private final double[][] delays;
    /** The position in each delay line. */
    private final int[] positions = new int[LINES];
    /** The gain of each delay line. */
    private final double[] gains = new double[LINES];
    /** The output of each line, filtered: the state of the damping filters. */
    private final double[] damped = new double[LINES];
    /** The outputs of the lines being mixed together. */
    private final double[] mixed = new double[LINES];
    /** The all-pass filters. */
    private final double[][] allPasses;
    /** The position in each all-pass filter. */
    private final int[] diffuserPositions = new int[DIFFUSERS];
    /** The reverberation set, {@code null} before the first one. */
    private Reverb reverb;
    /** The coefficient of the damping filters, {@code 1} for none. */
    private double damping;
    /** The scale of the input. */
    private double inputScale;
    /** The frames for which the echoes last after the last sound. */
    private long tail;
    /** The frames left before the end of the echoes, {@code 0} when silent. */
    private long left;

    /**
     * Creates the reverberation, silent.
     *
     * @param rate The output rate, in Hz.
     * @param frames The frames of a buffer.
     */
    Reverberator(int rate, int frames)
    {
        super();

        this.rate = rate;
        input = new double[frames];
        delays = createLines(LINE_LENGTHS, rate);
        allPasses = createLines(DIFFUSER_LENGTHS, rate);
    }

    /**
     * Returns the samples that the voices add their sends to, before each mix.
     *
     * @return The input, one sample for each frame of a buffer.
     */
    double[] getInput()
    {
        return input;
    }

    /**
     * Silences the input, before the voices send the next buffer.
     */
    void clearInput()
    {
        Arrays.fill(input, 0.0);
    }

    /**
     * Sets the reverberation of the next buffers; the echoes that sound go on in it. Does nothing if it is the one set.
     *
     * @param place The reverberation.
     */
    void set(Reverb place)
    {
        if (!place.equals(reverb))
        {
            reverb = place;
            final double fall = -DECAY_LOG / (place.decay() * rate);
            double energy = 0.0;
            for (int i = 0; i < LINES; i++)
            {
                gains[i] = Math.exp(fall * delays[i].length);
                energy += gains[i] * gains[i];
            }
            inputScale = Math.sqrt(1.0 - energy / LINES);
            damping = LowPassFilter.coefficient(place.damping(), rate);
            tail = (long) Math.ceil(TAIL_DECAYS * place.decay() * rate) + delays[LINES - 1].length;
            if (left > 0L)
            {
                left = tail;
            }
        }
    }

    /**
     * Adds the echoes of the next buffer to a mix.
     *
     * @param mix The mix, interleaved stereo, of the frames of the input.
     */
    void mix(double[] mix)
    {
        if (isHeard())
        {
            left = tail;
        }
        if (left > 0L)
        {
            for (int i = 0; i < input.length; i++)
            {
                mixFrame(diffuse(input[i]) * inputScale, mix, i * 2);
            }
            left -= input.length;
            if (left <= 0L)
            {
                clear();
            }
        }
    }

    /**
     * Tells whether the voices send anything.
     *
     * @return {@code true} if a sample is not zero.
     */
    private boolean isHeard()
    {
        boolean heard = false;
        for (int i = 0; i < input.length && !heard; i++)
        {
            heard = Math.abs(input[i]) > 0.0;
        }
        return heard;
    }

    /**
     * Empties the lines, so that the next sound does not find the rest of the echoes.
     */
    private void clear()
    {
        left = 0L;
        Arrays.fill(damped, 0.0);
        for (final double[] line : delays)
        {
            Arrays.fill(line, 0.0);
        }
        for (final double[] diffuser : allPasses)
        {
            Arrays.fill(diffuser, 0.0);
        }
    }

    /**
     * Spreads a sample over time through the all-pass filters.
     *
     * @param sample The sample.
     * @return The sample of the last filter.
     */
    private double diffuse(double sample)
    {
        double value = sample;
        for (int i = 0; i < DIFFUSERS; i++)
        {
            final double[] line = allPasses[i];
            final int position = diffuserPositions[i];
            final double delayed = line[position];
            final double entered = value - DIFFUSION * delayed;
            line[position] = entered;
            value = delayed + DIFFUSION * entered;
            diffuserPositions[i] = next(position, line.length);
        }
        return value;
    }

    /**
     * Adds a frame of echoes to a mix, and moves the lines by one frame.
     *
     * @param sample The sample entering the lines.
     * @param mix The mix.
     * @param target The index of the left sample in the mix.
     */
    private void mixFrame(double sample, double[] mix, int target)
    {
        for (int i = 0; i < LINES; i++)
        {
            final double heard = delays[i][positions[i]];
            mix[target + (i & 1)] += heard * OUTPUT_SIGNS[i] * OUTPUT_SCALE;
            damped[i] += (heard * gains[i] - damped[i]) * damping;
            mixed[i] = damped[i];
        }
        for (int half = 1; half < LINES; half *= 2)
        {
            mixPairs(half);
        }
        for (int i = 0; i < LINES; i++)
        {
            final double[] line = delays[i];
            line[positions[i]] = mixed[i] * MATRIX_SCALE + sample * INPUT_SIGNS[i];
            positions[i] = next(positions[i], line.length);
        }
    }

    /**
     * Replaces the lines, two by two, by their sum and their difference: a step of the Hadamard matrix.
     *
     * @param half The distance between the two lines of a pair.
     */
    private void mixPairs(int half)
    {
        for (int i = 0; i < LINES; i++)
        {
            if ((i & half) == 0)
            {
                final double first = mixed[i];
                final double second = mixed[i + half];
                mixed[i] = first + second;
                mixed[i + half] = first - second;
            }
        }
    }

    /**
     * Returns the position after another one in a line.
     *
     * @param position The position.
     * @param length The length of the line.
     * @return The next position, {@code 0} after the last one.
     */
    private static int next(int position, int length)
    {
        final int following = position + 1;
        return following == length ? 0 : following;
    }
}
