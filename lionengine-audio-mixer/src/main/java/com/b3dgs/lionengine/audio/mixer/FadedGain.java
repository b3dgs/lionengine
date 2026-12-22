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
 * The gain of a {@link MixVoice} and its fade.
 *
 * <p>
 * A fade ramps the gain once per mixed buffer, by {@link #step()}: each buffer moves the gain by the same part of the
 * way left to the target, so that the gain is linear over the buffers of the ramp and the last one is at the target.
 * A gain set during a ramp becomes its target, the buffers left being kept.
 * </p>
 *
 * <p>
 * Not thread-safe: the mixer calls it under its lock. Allocates nothing.
 * </p>
 */
final class FadedGain
{
    /** The gain, read once per mixed buffer. */
    private double gain;
    /** The target gain of the fade. */
    private double target;
    /** The buffers left of the fade, {@code 0} when not fading. */
    private long left;
    /** The fades started since the voice started. */
    private int fades;

    /**
     * Creates a gain of {@code 0}, without fade.
     */
    FadedGain()
    {
        super();
    }

    /**
     * Starts again with the gain of a voice that starts, no fade being counted.
     *
     * @param value The gain, in {@code [0, 1]}.
     */
    void start(double value)
    {
        gain = value;
        left = 0L;
        fades = 0;
    }

    /**
     * Ends the fade where it is, the gain and the number of fades being kept.
     */
    void stopFade()
    {
        left = 0L;
    }

    /**
     * Sets the gain, or the target of the current fade.
     *
     * @param value The gain, in {@code [0, 1]}.
     */
    void set(double value)
    {
        if (left > 0L)
        {
            target = value;
        }
        else
        {
            gain = value;
        }
    }

    /**
     * Starts a fade from the current gain, replacing the current one.
     *
     * @param value The target gain, in {@code [0, 1]}.
     * @param buffers The buffers of the ramp (positive).
     */
    void fade(double value, long buffers)
    {
        target = value;
        left = buffers;
        fades++;
    }

    /**
     * Returns the number of the last fade.
     *
     * @return The fades started since the voice started, {@code 0} if none.
     */
    int getFades()
    {
        return fades;
    }

    /**
     * Tells whether the gain is fading.
     *
     * @return {@code true} until the fade reaches its target.
     */
    boolean isFading()
    {
        return left > 0L;
    }

    /**
     * Moves the fade by one buffer.
     *
     * @return {@code true} if this buffer is the last one of the fade, at its target gain.
     */
    boolean step()
    {
        boolean reached = false;
        if (left > 0L)
        {
            if (left == 1L)
            {
                gain = target;
                reached = true;
            }
            else
            {
                gain += (target - gain) / left;
            }
            left--;
        }
        return reached;
    }

    /**
     * Returns the gain.
     *
     * @return The gain.
     */
    double get()
    {
        return gain;
    }
}
