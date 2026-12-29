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

/**
 * The one-pole low-pass filter of a {@link MixVoice}, {@code y += a × (x - y)} per channel with
 * {@code a = 1 - exp(-2 pi × cutoff / outputRate)}, bypassed ({@code y = x}) when the cutoff is at or above half the
 * output rate (ADR-0213).
 *
 * <p>
 * Not thread-safe: {@link #setCutoff(double, int)}, {@link #reset()} and {@link #latch()} are called under the lock of
 * the mixer, {@link #left(double)} and {@link #right(double)} by the mixing thread, which reads only the coefficient
 * latched.
 * </p>
 */
final class LowPassFilter
{
    /**
     * Returns the coefficient of a one-pole low-pass filter.
     *
     * @param cutoff The cutoff, in Hz, positive.
     * @param outputRate The output rate, in Hz.
     * @return The coefficient, {@code 1} for a filter that lets everything pass.
     */
    static double coefficient(double cutoff, int outputRate)
    {
        final double value;
        if (cutoff * 2.0 >= outputRate)
        {
            value = 1.0;
        }
        else
        {
            value = 1.0 - Math.exp(-Math.TAU * cutoff / outputRate);
        }
        return value;
    }

    /** The coefficient, {@code 1} when bypassed, set under the lock. */
    private double coefficient = 1.0;
    /** The coefficient for the buffer being mixed, latched. */
    private double latched = 1.0;
    /** The left output, the state of the filter, mixing thread only. */
    private double left;
    /** The right output, the state of the filter, mixing thread only. */
    private double right;

    /**
     * Creates the filter, bypassed and at rest.
     */
    LowPassFilter()
    {
        super();
    }

    /**
     * Sets the cutoff, applied from the next latch, keeping the state of the filter.
     *
     * @param cutoff The cutoff, in Hz, positive.
     * @param outputRate The output rate, in Hz.
     */
    void setCutoff(double cutoff, int outputRate)
    {
        coefficient = coefficient(cutoff, outputRate);
    }

    /**
     * Bypasses the filter and puts it at rest, at the start of a voice.
     */
    void reset()
    {
        coefficient = 1.0;
        left = 0.0;
        right = 0.0;
    }

    /**
     * Copies the coefficient set so far to the one read while mixing the next buffer.
     */
    void latch()
    {
        latched = coefficient;
    }

    /**
     * Filters a left sample.
     *
     * @param sample The sample.
     * @return The filtered sample.
     */
    double left(double sample)
    {
        if (latched < 1.0)
        {
            left += (sample - left) * latched;
        }
        else
        {
            left = sample;
        }
        return left;
    }

    /**
     * Filters a right sample.
     *
     * @param sample The sample.
     * @return The filtered sample.
     */
    double right(double sample)
    {
        if (latched < 1.0)
        {
            right += (sample - right) * latched;
        }
        else
        {
            right = sample;
        }
        return right;
    }
}
