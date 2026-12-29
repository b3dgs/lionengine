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
 * Blending of the triangles, by picture and blend mode, with the results of the OpenGL backend rounded to 8 bits.
 */
final class AwtShapeBlend
{
    /** Largest value of a channel. */
    private static final int MAX = 0xFF;
    /** Half of the largest value, to round a division. */
    private static final int HALF = 127;
    /** Shift of the alpha. */
    private static final int ALPHA_SHIFT = 24;
    /** Shift of the red. */
    private static final int RED_SHIFT = 16;
    /** Bits of a channel. */
    private static final int CHANNEL_BITS = 8;
    /** Alpha from which a mesh hides the normals under it. */
    private static final int HIDING = 128;
    /** Mask of the alpha. */
    private static final int ALPHA = 0xFF000000;

    /**
     * Returns the output of an entry drawn on the opaque frame.
     *
     * @param mode The blend mode.
     * @return The output.
     */
    static AwtShapeOutput onFrame(BlendMode mode)
    {
        return switch (mode)
        {
            case ADDITIVE -> (pixels, index, color) -> pixels[index] = add(pixels[index], color);
            case MULTIPLY -> (pixels, index, color) -> pixels[index] = multiply(pixels[index], color);
            default -> (pixels, index, color) -> pixels[index] = over(pixels[index], color);
        };
    }

    /**
     * Returns the output of an entry drawn on a transparent picture of premultiplied colors (ADR-0583).
     *
     * @param mode The blend mode.
     * @return The output.
     */
    static AwtShapeOutput onTarget(BlendMode mode)
    {
        return switch (mode)
        {
            case ADDITIVE -> AwtShapeBlend::addOnTarget;
            case MULTIPLY -> AwtShapeBlend::multiplyOnTarget;
            default -> AwtShapeBlend::coverOnTarget;
        };
    }

    /**
     * Adds a color and its opacity to a pixel of a transparent picture.
     *
     * @param pixels The pixels.
     * @param index The index of the pixel.
     * @param color The straight color.
     */
    private static void addOnTarget(int[] pixels, int index, int color)
    {
        final int target = pixels[index];
        final int alpha = Math.min(MAX, (target >>> ALPHA_SHIFT) + (color >>> ALPHA_SHIFT));
        pixels[index] = add(target, color) | alpha << ALPHA_SHIFT;
    }

    /**
     * Darkens a pixel of a transparent picture by a color, its opacity kept.
     *
     * @param pixels The pixels.
     * @param index The index of the pixel.
     * @param color The straight color.
     */
    private static void multiplyOnTarget(int[] pixels, int index, int color)
    {
        final int target = pixels[index];
        pixels[index] = multiply(target, color) | target & ALPHA;
    }

    /**
     * Covers a pixel of a transparent picture by a color.
     *
     * @param pixels The pixels.
     * @param index The index of the pixel.
     * @param color The straight color.
     */
    private static void coverOnTarget(int[] pixels, int index, int color)
    {
        final int target = pixels[index];
        final int source = color >>> ALPHA_SHIFT;
        final int alpha = divide(source * MAX + (target >>> ALPHA_SHIFT) * (MAX - source));
        pixels[index] = over(target, color) | alpha << ALPHA_SHIFT;
    }

    /**
     * Returns the output of a mesh on the normals, which it removes where it hides what is under it (ADR-0582).
     *
     * @return The output.
     */
    static AwtShapeOutput onNormals()
    {
        return (pixels, index, color) ->
        {
            if (color >>> ALPHA_SHIFT >= HIDING)
            {
                pixels[index] = AwtNormals.NONE;
            }
        };
    }

    /**
     * Multiplies the channels of a color by its alpha.
     *
     * @param color The straight color.
     * @return The premultiplied color.
     */
    static int premultiply(int color)
    {
        final int alpha = color >>> ALPHA_SHIFT;
        int result = alpha << ALPHA_SHIFT;
        for (int shift = 0; shift <= RED_SHIFT; shift += CHANNEL_BITS)
        {
            result |= divide((color >> shift & MAX) * alpha) << shift;
        }
        return result;
    }

    /**
     * Divides the channels of a color by its alpha.
     *
     * @param color The premultiplied color.
     * @return The straight color, {@code 0} when it is transparent.
     */
    static int straighten(int color)
    {
        final int alpha = color >>> ALPHA_SHIFT;
        int result = alpha << ALPHA_SHIFT;
        if (alpha > 0)
        {
            for (int shift = 0; shift <= RED_SHIFT; shift += CHANNEL_BITS)
            {
                final int channel = ((color >> shift & MAX) * MAX + alpha / 2) / alpha;
                result |= Math.min(MAX, channel) << shift;
            }
        }
        return result;
    }

    /**
     * Divides by the largest value of a channel.
     *
     * @param value The value (positive or zero).
     * @return The rounded quotient.
     */
    private static int divide(int value)
    {
        return (value + HALF) / MAX;
    }

    /**
     * Draws a color over another.
     *
     * @param target The color under it.
     * @param color The straight color.
     * @return The color without alpha.
     */
    private static int over(int target, int color)
    {
        final int alpha = color >>> ALPHA_SHIFT;
        return alpha == MAX ? color : AwtPixels.over(target, color, alpha);
    }

    /**
     * Adds a color to another.
     *
     * @param target The color it is added to.
     * @param color The straight color.
     * @return The color without alpha.
     */
    private static int add(int target, int color)
    {
        final int alpha = color >>> ALPHA_SHIFT;
        int result = 0;
        for (int shift = 0; shift <= RED_SHIFT; shift += CHANNEL_BITS)
        {
            final int sum = (target >> shift & MAX) + divide((color >> shift & MAX) * alpha);
            result |= Math.min(MAX, sum) << shift;
        }
        return result;
    }

    /**
     * Multiplies a color by another.
     *
     * @param target The color multiplied.
     * @param color The straight color.
     * @return The color without alpha.
     */
    private static int multiply(int target, int color)
    {
        final int alpha = color >>> ALPHA_SHIFT;
        int result = 0;
        for (int shift = 0; shift <= RED_SHIFT; shift += CHANNEL_BITS)
        {
            final int factor = MAX - alpha + divide((color >> shift & MAX) * alpha);
            result |= divide((target >> shift & MAX) * factor) << shift;
        }
        return result;
    }

    /**
     * Private constructor.
     */
    private AwtShapeBlend()
    {
        super();
    }
}
