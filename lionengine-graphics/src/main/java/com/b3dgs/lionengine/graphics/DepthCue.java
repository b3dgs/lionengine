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
package com.b3dgs.lionengine.graphics;

import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * Depth cue of a {@link DepthLayer}: a tint and an alpha that come in with the distance, unchanged up to a start
 * distance, complete from an end distance and linear in between (ADR-0250 decision 7, ADR-0252).
 *
 * <p>
 * Colors are packed {@code 0xAARRGGBB}. A tint multiplies, channel by channel, alpha included:
 * {@link CommandBuffer#NO_TINT} changes nothing. The product of two tints is integer arithmetic on the channels; the
 * tint and the alpha of a distance are {@code double} arithmetic, each channel rounded to the nearest: the same
 * values on every platform.
 * </p>
 */
final class DepthCue
{
    /** Largest value of a channel. */
    private static final int CHANNEL_MAX = 255;
    /** Half of the largest value of a channel, to round a product of two channels. */
    private static final int CHANNEL_HALF = 127;
    /** Bits of a channel. */
    private static final int CHANNEL_BITS = 8;
    /** Bits of a packed color. */
    private static final int COLOR_BITS = 32;
    /** Half, to round to the nearest. */
    private static final double HALF = 0.5;

    /** Tells whether the cue is set. */
    private boolean enabled;
    /** Distance up to which nothing changes, in meters. */
    private double start;
    /** Distance from which the tint and the alpha are complete, in meters. */
    private double end;
    /** Tint at the end distance. */
    private int tint = CommandBuffer.NO_TINT;
    /** Alpha at the end distance. */
    private double alpha = 1.0;

    /**
     * Creates a cue that is not set.
     */
    DepthCue()
    {
        super();
    }

    /**
     * Multiplies two tints, channel by channel.
     *
     * @param first The first tint.
     * @param second The second tint.
     * @return The product, each channel rounded to the nearest; the other tint when one is
     *         {@link CommandBuffer#NO_TINT}.
     */
    static int multiply(int first, int second)
    {
        int result = 0;
        for (int shift = 0; shift < COLOR_BITS; shift += CHANNEL_BITS)
        {
            final int product = (first >>> shift & CHANNEL_MAX) * (second >>> shift & CHANNEL_MAX);
            result |= (product + CHANNEL_HALF) / CHANNEL_MAX << shift;
        }
        return result;
    }

    /**
     * Sets the cue.
     *
     * @param start The distance up to which nothing changes, in meters.
     * @param end The distance from which the tint and the alpha are complete, in meters, above the start.
     * @param tint The tint at the end distance.
     * @param alpha The alpha at the end distance, in [0, 1].
     */
    void set(double start, double end, int tint, double alpha)
    {
        enabled = true;
        this.start = start;
        this.end = end;
        this.tint = tint;
        this.alpha = alpha;
    }

    /**
     * Removes the cue.
     */
    void clear()
    {
        enabled = false;
    }

    /**
     * Returns how far the cue has come in at a distance.
     *
     * @param distance The distance from the camera, in meters.
     * @return {@code 0} without a cue or up to the start distance, {@code 1} from the end distance, linear in between.
     */
    double getAmount(double distance)
    {
        final double amount;
        if (!enabled || distance <= start)
        {
            amount = 0.0;
        }
        else if (distance >= end)
        {
            amount = 1.0;
        }
        else
        {
            amount = (distance - start) / (end - start);
        }
        return amount;
    }

    /**
     * Returns the tint of the cue at an amount.
     *
     * @param amount The amount, in [0, 1].
     * @return The tint, each channel between {@code 255} and the channel of the end tint, rounded to the nearest.
     */
    int getTint(double amount)
    {
        int result = 0;
        for (int shift = 0; shift < COLOR_BITS; shift += CHANNEL_BITS)
        {
            final int channel = tint >>> shift & CHANNEL_MAX;
            final int value = (int) Math.floor(CHANNEL_MAX + (channel - CHANNEL_MAX) * amount + HALF);
            result |= value << shift;
        }
        return result;
    }

    /**
     * Returns the alpha of the cue at an amount.
     *
     * @param amount The amount, in [0, 1].
     * @return The alpha, between {@code 1} and the end alpha, both exact at the ends.
     */
    double getAlpha(double amount)
    {
        return alpha * amount + (1.0 - amount);
    }
}
