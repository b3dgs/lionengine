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
package com.b3dgs.lionengine.camera;

/**
 * The shake of a {@link Camera}: its amplitude, frequency, duration, elapsed steps, seed and the offset it gives to the
 * frames (REQ-CAM-006, ADR-0029, ADR-0034, ADR-0094). Package-private; the camera adds the offset to the frames.
 *
 * <p>
 * The noise is one-dimensional value noise per axis, in integer arithmetic only, so that it gives the same bits on
 * every platform (ADR-0034). The lattice value of an axis at an index is
 * {@code fmix32(seed + axis * 0x632BE5AB + index * 0x9E3779B9) >> 8}, the signed 24 high bits of the MurmurHash3
 * finalizer, worth {@code value / 2^23} in [-1, 1). The lattice coordinate is
 * {@code (long) (steps * step * frequency * 2^16)} in 16.16 fixed point, from the steps elapsed since the shake
 * started; between two lattice values the weight is the smoothstep {@code f * f * (3 - 2 * f)} of the fraction
 * {@code f}, in fixed point. The offset of an axis, in meters, is {@code amplitude * noise * decay}, with the linear
 * decay {@code 1 - steps * step / duration}, the only conversion to {@code double}.
 * </p>
 */
final class CameraShake
{
    /** Axis of the horizontal offset. */
    static final int AXIS_X = 0;
    /** Axis of the vertical offset. */
    static final int AXIS_Y = 1;

    /** Factor of the axis in the hash input (ADR-0034). */
    private static final int AXIS_FACTOR = 0x632BE5AB;
    /** Factor of the lattice index in the hash input, the 32-bit golden ratio (ADR-0034). */
    private static final int INDEX_FACTOR = 0x9E3779B9;
    /** First multiplier of the MurmurHash3 finalizer. */
    private static final int MIX_FIRST = 0x85EBCA6B;
    /** Second multiplier of the MurmurHash3 finalizer. */
    private static final int MIX_SECOND = 0xC2B2AE35;
    /** First and last shift of the MurmurHash3 finalizer. */
    private static final int MIX_SHIFT_OUTER = 16;
    /** Middle shift of the MurmurHash3 finalizer. */
    private static final int MIX_SHIFT_INNER = 13;
    /** Shift keeping the signed 24 high bits of a hash. */
    private static final int VALUE_SHIFT = 8;
    /** Fraction bits of the 16.16 fixed point. */
    private static final int FRACTION_BITS = 16;
    /** Mask of the fraction of a 16.16 coordinate. */
    private static final long FRACTION_MASK = (1L << FRACTION_BITS) - 1L;
    /** The value {@code 3} in 16.16 fixed point, for the smoothstep weight. */
    private static final long THREE = 3L << FRACTION_BITS;
    /** Shift from the 48 fraction bits of the smoothstep product to 16. */
    private static final int WEIGHT_SHIFT = 32;
    /** The value {@code 1} of the 16.16 fixed point, as a {@code double}. */
    private static final double FIXED_ONE = 1 << FRACTION_BITS;
    /** Value of the unit of a noise value: {@code 2^-23}. */
    private static final double NOISE_UNIT = 0x1.0p-23;
    /**
     * Time margin of the end of a shake, in seconds: one nanosecond, so that a duration of a whole number of steps ends
     * on its last step despite the rounding of {@code steps * step} (ADR-0093, ADR-0094).
     */
    private static final double TIME_MARGIN = 1.0E-9;

    /** Seed of the next shake. */
    private int seed = Camera.DEFAULT_SHAKE_SEED;
    /** Seed of the running shake. */
    private int shakeSeed = Camera.DEFAULT_SHAKE_SEED;
    /** {@code true} while a shake runs. */
    private boolean running;
    /** Amplitude of the running shake at its start, in meters. */
    private double amplitude;
    /** Frequency of the running shake, in Hz. */
    private double frequency;
    /** Duration of the running shake, in seconds. */
    private double duration;
    /** Update steps elapsed since the running shake started. */
    private long steps;
    /** Amplitude of the running shake after its decay at the last step, in meters; {@code 0} when none runs. */
    private double currentAmplitude;
    /** Horizontal offset of the current step, in meters. */
    private double offsetX;
    /** Vertical offset of the current step, in meters, Y up. */
    private double offsetY;
    /** Horizontal offset of the step start, in meters. */
    private double previousOffsetX;
    /** Vertical offset of the step start, in meters, Y up. */
    private double previousOffsetY;

    /**
     * Creates a camera shake, at rest, with the {@link Camera#DEFAULT_SHAKE_SEED}.
     */
    CameraShake()
    {
        super();
    }

    /**
     * Checks the arguments of a shake.
     *
     * @param amplitudeMeters The amplitude, in meters.
     * @param frequencyHz The frequency, in Hz.
     * @param durationSeconds The duration, in seconds.
     * @throws IllegalArgumentException If a value is not positive and finite.
     */
    static void check(double amplitudeMeters, double frequencyHz, double durationSeconds)
    {
        if (!CameraMath.isPositive(amplitudeMeters))
        {
            throw new IllegalArgumentException("Shake amplitude not positive and finite: " + amplitudeMeters);
        }
        if (!CameraMath.isPositive(frequencyHz))
        {
            throw new IllegalArgumentException("Shake frequency not positive and finite: " + frequencyHz);
        }
        if (!CameraMath.isPositive(durationSeconds))
        {
            throw new IllegalArgumentException("Shake duration not positive and finite: " + durationSeconds);
        }
    }

    /**
     * The MurmurHash3 32-bit finalizer.
     *
     * @param value The value to mix.
     * @return The mixed value.
     */
    static int fmix32(int value)
    {
        int hash = value;
        hash ^= hash >>> MIX_SHIFT_OUTER;
        hash *= MIX_FIRST;
        hash ^= hash >>> MIX_SHIFT_INNER;
        hash *= MIX_SECOND;
        hash ^= hash >>> MIX_SHIFT_OUTER;
        return hash;
    }

    /**
     * Returns a lattice value: the signed 24 high bits of
     * {@code fmix32(seed + axis * 0x632BE5AB + index * 0x9E3779B9)}, in 32-bit wrapping arithmetic.
     *
     * @param seed The seed.
     * @param axis The axis, {@link #AXIS_X} or {@link #AXIS_Y}.
     * @param index The lattice index.
     * @return The value, in [-2^23, 2^23 - 1], worth {@code value / 2^23}.
     */
    static int lattice(int seed, int axis, int index)
    {
        return fmix32(seed + axis * AXIS_FACTOR + index * INDEX_FACTOR) >> VALUE_SHIFT;
    }

    /**
     * Returns the value noise of an axis at a 16.16 coordinate: the two lattice values around it weighted by the
     * smoothstep of the fraction, in fixed point.
     *
     * @param seed The seed.
     * @param axis The axis, {@link #AXIS_X} or {@link #AXIS_Y}.
     * @param coordinate The lattice coordinate, in 16.16 fixed point, zero or positive.
     * @return The noise, in [-2^23, 2^23 - 1], worth {@code value / 2^23}.
     */
    static int noise(int seed, int axis, long coordinate)
    {
        final int index = (int) (coordinate >> FRACTION_BITS);
        final long fraction = coordinate & FRACTION_MASK;
        final long weight = fraction * fraction * (THREE - 2L * fraction) >> WEIGHT_SHIFT;
        final long first = lattice(seed, axis, index);
        final long second = lattice(seed, axis, index + 1);
        return (int) (first + ((second - first) * weight >> FRACTION_BITS));
    }

    /**
     * Sets the seed of the next shake; a running shake keeps its seed.
     *
     * @param value The seed.
     */
    void reseed(int value)
    {
        seed = value;
    }

    /**
     * Returns the seed of the next shake.
     *
     * @return The seed.
     */
    int getSeed()
    {
        return seed;
    }

    /**
     * Starts a shake, unless a running shake has a larger current amplitude. The arguments are checked by the caller.
     * The offsets change from the next {@link #update(double)}.
     *
     * @param amplitudeMeters The amplitude, in meters, positive and finite.
     * @param frequencyHz The frequency, in Hz, positive and finite.
     * @param durationSeconds The duration, in seconds, positive and finite.
     * @return {@code true} if the shake started, {@code false} if the running one is stronger and goes on.
     */
    boolean start(double amplitudeMeters, double frequencyHz, double durationSeconds)
    {
        final boolean started = !running || amplitudeMeters >= currentAmplitude;
        if (started)
        {
            amplitude = amplitudeMeters;
            frequency = frequencyHz;
            duration = durationSeconds;
            steps = 0L;
            currentAmplitude = amplitudeMeters;
            shakeSeed = seed;
            running = true;
        }
        return started;
    }

    /**
     * Tells whether a shake runs.
     *
     * @return {@code true} if a shake runs.
     */
    boolean isRunning()
    {
        return running;
    }

    /**
     * Returns the current amplitude: the amplitude of the running shake after its decay at the last step.
     *
     * @return The amplitude, in meters, {@code 0} when no shake runs.
     */
    double getCurrentAmplitude()
    {
        return currentAmplitude;
    }

    /**
     * Captures the offsets of the current step as the ones of the step start.
     */
    void capture()
    {
        previousOffsetX = offsetX;
        previousOffsetY = offsetY;
    }

    /**
     * Advances the running shake by one step and computes its offsets; the shake ends, with offsets of {@code 0}, on
     * the step that reaches its duration. Does nothing if no shake runs.
     *
     * @param stepSeconds The step, in seconds, positive and finite.
     */
    void update(double stepSeconds)
    {
        if (running)
        {
            steps++;
            final double time = steps * stepSeconds;
            if (time >= duration - TIME_MARGIN)
            {
                running = false;
                currentAmplitude = 0.0;
                offsetX = 0.0;
                offsetY = 0.0;
            }
            else
            {
                final double decay = 1.0 - time / duration;
                final long coordinate = (long) (time * frequency * FIXED_ONE);
                offsetX = amplitude * (noise(shakeSeed, AXIS_X, coordinate) * NOISE_UNIT) * decay;
                offsetY = amplitude * (noise(shakeSeed, AXIS_Y, coordinate) * NOISE_UNIT) * decay;
                currentAmplitude = amplitude * decay;
            }
        }
    }

    /**
     * Returns the horizontal offset of a frame: {@code previous + (current - previous) * alpha}.
     *
     * @param alpha The presentation factor, in [0, 1].
     * @return The offset, in meters.
     */
    double getOffsetX(double alpha)
    {
        return CameraMath.interpolate(previousOffsetX, offsetX, alpha);
    }

    /**
     * Returns the vertical offset of a frame: {@code previous + (current - previous) * alpha}.
     *
     * @param alpha The presentation factor, in [0, 1].
     * @return The offset, in meters, Y up.
     */
    double getOffsetY(double alpha)
    {
        return CameraMath.interpolate(previousOffsetY, offsetY, alpha);
    }
}
