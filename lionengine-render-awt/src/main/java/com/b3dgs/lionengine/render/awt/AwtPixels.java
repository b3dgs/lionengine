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
package com.b3dgs.lionengine.render.awt;

import com.b3dgs.lionengine.render.BlendMode;

/**
 * Operations on the packed pixels of the AWT renderer shared by its general loops: the channels of a color, a
 * translucent color laid over a frame pixel, and a color tinted, faded and blended with a frame pixel by the formulas
 * of ADR-0196 in {@code double} (ADR-0460).
 *
 * <p>
 * The loops held to the rounding of Java2D ({@link AwtScaled}) keep formulas of their own, which round differently on
 * purpose. Nothing is allocated. Stateless.
 * </p>
 */
final class AwtPixels
{
    /** Largest value of a channel. */
    private static final double CHANNEL_MAX = 255.0;
    /** Mask of a channel, its largest value. */
    static final int CHANNEL = 0xFF;
    /** Bits of a channel. */
    private static final int CHANNEL_BITS = 8;
    /** Shift of the red channel, the highest color channel. */
    private static final int RED_SHIFT = 16;
    /** Shift of the alpha channel. */
    static final int ALPHA_SHIFT = 24;
    /** Mask of the color channels of a pixel. */
    static final int RGB = 0xFFFFFF;
    /** Color channels of a pixel. */
    static final int CHANNELS = 3;
    /** Half a unit, to round half up. */
    private static final double HALF = 0.5;
    /** Twice the maximum value of a channel: the divisor of a product rounded half up. */
    private static final int DOUBLE_MAX = 510;

    /**
     * Returns the opacity of a color.
     *
     * @param argb The color, {@code 0xAARRGGBB}.
     * @return Its alpha, in {@code [0, 1]}.
     */
    static double opacity(int argb)
    {
        return (argb >>> ALPHA_SHIFT) / CHANNEL_MAX;
    }

    /**
     * Reads the color channels of a tint.
     *
     * @param argb The tint, {@code 0xAARRGGBB}.
     * @param tint The channels read, from blue to red, in {@code [0, 255]}: {@link #CHANNELS} values.
     */
    static void readTint(int argb, double[] tint)
    {
        for (int channel = 0; channel < CHANNELS; channel++)
        {
            tint[channel] = argb >> channel * CHANNEL_BITS & CHANNEL;
        }
    }

    /**
     * Lays a translucent color over a frame pixel: each channel {@code s * a + d * (1 - a)}, rounded half up.
     *
     * @param target The frame pixel.
     * @param source The color.
     * @param alpha The opacity of the color, in {@code [0, 255]}.
     * @return The frame pixel.
     */
    static int over(int target, int source, int alpha)
    {
        final int kept = CHANNEL - alpha;
        int result = 0;
        for (int shift = 0; shift <= RED_SHIFT; shift += CHANNEL_BITS)
        {
            final int sum = (source >> shift & CHANNEL) * alpha + (target >> shift & CHANNEL) * kept;
            result |= (sum * 2 + CHANNEL) / DOUBLE_MAX << shift;
        }
        return result;
    }

    /**
     * Combines a color with a frame pixel by a tint, an opacity and a blend mode (ADR-0196), each channel rounded half
     * up.
     *
     * @param target The frame pixel.
     * @param source The color, its alpha ignored.
     * @param tint The channels of the tint, as {@link #readTint(int, double[])} gives them.
     * @param alpha The opacity of the color: its alpha times the one of the entry, in {@code [0, 1]}.
     * @param mode The blend mode.
     * @return The frame pixel, its highest byte {@code 0}.
     */
    static int combine(int target, int source, double[] tint, double alpha, BlendMode mode)
    {
        int result = 0;
        for (int channel = 0; channel < CHANNELS; channel++)
        {
            final int shift = channel * CHANNEL_BITS;
            final double tinted = (source >> shift & CHANNEL) * tint[channel] / CHANNEL_MAX;
            result |= (int) (blend(target >> shift & CHANNEL, tinted, alpha, mode) + HALF) << shift;
        }
        return result & RGB;
    }

    /**
     * Combines a channel of a source with a channel of the frame by a blend mode (ADR-0196).
     *
     * @param target The channel of the frame, in {@code [0, 255]}.
     * @param source The channel of the source times its tint, in {@code [0, 255]}.
     * @param alpha The opacity of the source, in {@code [0, 1]}.
     * @param mode The blend mode.
     * @return The channel of the frame, in {@code [0, 255]}, not rounded.
     */
    private static double blend(double target, double source, double alpha, BlendMode mode)
    {
        return switch (mode)
        {
            case ADDITIVE -> Math.min(CHANNEL_MAX, target + source * alpha);
            case MULTIPLY -> target * (1.0 - alpha + alpha * source / CHANNEL_MAX);
            default -> source * alpha + target * (1.0 - alpha);
        };
    }

    /**
     * Adds a source pixel to a frame pixel: each channel {@code d + s * a}, rounded half up, at most 255.
     *
     * @param target The frame pixel.
     * @param source The source pixel, premultiplied by its alpha.
     * @param opacity The opacity of the entry, multiplying the source.
     * @return The frame pixel.
     */
    static int add(int target, int source, double opacity)
    {
        int result = 0;
        for (int shift = 0; shift <= RED_SHIFT; shift += CHANNEL_BITS)
        {
            final int sum = (int) ((target >> shift & CHANNEL) + (source >> shift & CHANNEL) * opacity + HALF);
            result |= Math.min(sum, CHANNEL) << shift;
        }
        return result;
    }

    /**
     * Multiplies a frame pixel by a source pixel blended toward white by its opacity: each channel
     * {@code d * (1 - a + a * s / 255)}, rounded half up.
     *
     * @param target The frame pixel.
     * @param source The source pixel, premultiplied by its alpha.
     * @param opacity The opacity of the entry, multiplying the source and its alpha.
     * @return The frame pixel.
     */
    static int multiply(int target, int source, double opacity)
    {
        final double kept = CHANNEL_MAX - (source >>> ALPHA_SHIFT) * opacity;
        int result = 0;
        for (int shift = 0; shift <= RED_SHIFT; shift += CHANNEL_BITS)
        {
            final double factor = kept + (source >> shift & CHANNEL) * opacity;
            result |= (int) ((target >> shift & CHANNEL) * factor / CHANNEL_MAX + HALF) << shift;
        }
        return result;
    }

    /**
     * Private constructor: static methods only.
     */
    private AwtPixels()
    {
        super();
    }
}
