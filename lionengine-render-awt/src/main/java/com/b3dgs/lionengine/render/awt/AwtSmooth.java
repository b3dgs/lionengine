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

/**
 * Reading of a smooth texture (ADR-0643, REQ-SPRITE-025), with the maths of the OpenGL backend: the four texels around
 * a point are mixed, and a texture drawn smaller is read in the two reduced images whose sizes are around the size
 * drawn.
 *
 * <p>
 * The images hold colors premultiplied by their alpha, in packed {@code 0xAARRGGBB}, so that the color of a transparent
 * texel is never mixed. The first one has the size of the texture, each other one half the sides of the previous one,
 * down to one pixel, each pixel being the mean of four. They are made at the first read, and again after
 * {@link #forget()}. Runtime thread only; a read allocates nothing.
 * </p>
 */
final class AwtSmooth
{
    /** Most images: a texture has at most 2^31 pixels on a side. */
    private static final int MAX_LEVELS = 32;
    /** Half a texel: the center of a texel. */
    private static final double HALF = 0.5;
    /** Bits of a weight. */
    private static final int BITS = 8;
    /** Weight of a whole texel. */
    private static final int ONE = 1 << BITS;
    /** Mask of a weight. */
    private static final int FRACTION = ONE - 1;
    /** Mask of two channels of a color, a byte apart. */
    private static final int PAIR = 0x00FF00FF;
    /** Half a unit in both channels of a pair, to round half up. */
    private static final int ROUND = 0x00800080;
    /** Pixels of which a reduced one is the mean. */
    private static final int MEAN = 4;
    /** Bits of a channel. */
    private static final int CHANNEL_BITS = 8;
    /** Bits of a color. */
    private static final int COLOR_BITS = 32;
    /** Position of the alpha in a color. */
    private static final int ALPHA_SHIFT = 24;
    /** Mask of a channel. */
    private static final int CHANNEL = 0xFF;
    /** Natural logarithm of two. */
    private static final double LOG_2 = Math.log(2.0);

    /** Pixels of the texture, straight alpha. */
    private final int[] source;
    /** Width of each image. */
    private final int[] widths = new int[MAX_LEVELS];
    /** Height of each image. */
    private final int[] heights = new int[MAX_LEVELS];
    /** Pixels of each image, {@code null} until made. */
    private final int[][] levels = new int[MAX_LEVELS][];
    /** Number of images. */
    private final int count;
    /** Whether the images hold the pixels of the texture. */
    private boolean made;

    /**
     * Creates the reading of a texture.
     *
     * @param source The pixels of the texture, straight alpha.
     * @param width The width in pixels.
     * @param height The height in pixels.
     */
    AwtSmooth(int[] source, int width, int height)
    {
        super();

        this.source = source;
        int level = 0;
        widths[0] = width;
        heights[0] = height;
        while (widths[level] > 1 || heights[level] > 1)
        {
            widths[level + 1] = Math.max(1, widths[level] / 2);
            heights[level + 1] = Math.max(1, heights[level] / 2);
            level++;
        }
        count = level + 1;
    }

    /**
     * Tells that the pixels of the texture changed.
     */
    void forget()
    {
        made = false;
    }

    /**
     * Returns how reduced the texture is at a pixel, from the change of the point read to the next pixels.
     *
     * @param rightU The change of the horizontal point to the pixel at the right, in texels.
     * @param rightV The change of the vertical point to the pixel at the right.
     * @param downU The change of the horizontal point to the pixel below.
     * @param downV The change of the vertical point to the pixel below.
     * @return The rank of the image to read, between two images for a value with a fraction; {@code 0.0} for a texture
     *         drawn at its size or larger.
     */
    static double reduction(double rightU, double rightV, double downU, double downV)
    {
        final double right = Math.sqrt(rightU * rightU + rightV * rightV);
        final double down = Math.sqrt(downU * downU + downV * downV);
        return Math.max(0.0, Math.log(Math.max(right, down)) / LOG_2);
    }

    /**
     * Reads the color of a point.
     *
     * @param u The horizontal position in the texture, in texels.
     * @param v The vertical position in the texture, in texels.
     * @param reduction How reduced the texture is, as {@link #reduction(double, double, double, double)} gives it.
     * @return The straight color.
     */
    int read(double u, double v, double reduction)
    {
        make();
        final double last = (double) count - 1;
        final double level = Math.min(reduction, last);
        final int first = (int) level;
        final int weight = (int) ((level - first) * ONE + HALF);
        final int near = readLevel(first, u, v);
        final int color = weight == 0 ? near : mix(near, readLevel(Math.min(first + 1, count - 1), u, v), weight);
        return color >>> ALPHA_SHIFT == CHANNEL ? color : AwtShapeBlend.straighten(color);
    }

    /**
     * Reads the color of a point in an image.
     *
     * @param level The rank of the image.
     * @param u The horizontal position in the texture, in texels.
     * @param v The vertical position in the texture, in texels.
     * @return The premultiplied color.
     */
    private int readLevel(int level, double u, double v)
    {
        final int width = widths[level];
        final int height = heights[level];
        final int[] pixels = levels[level];
        final int x = (int) Math.floor((u * width / widths[0] - HALF) * ONE + HALF);
        final int y = (int) Math.floor((v * height / heights[0] - HALF) * ONE + HALF);
        final int left = Math.clamp(x >> BITS, 0, width - 1);
        final int right = Math.clamp((x >> BITS) + 1L, 0, width - 1);
        final int top = Math.clamp(y >> BITS, 0, height - 1) * width;
        final int bottom = Math.clamp((y >> BITS) + 1L, 0, height - 1) * width;
        final int weightX = x & FRACTION;
        return mix(mix(pixels[top + left], pixels[top + right], weightX),
                   mix(pixels[bottom + left], pixels[bottom + right], weightX),
                   y & FRACTION);
    }

    /**
     * Mixes two colors, each channel rounded half up.
     *
     * @param first The first color.
     * @param second The second color.
     * @param weight The weight of the second one, from {@code 0} to {@link #ONE}.
     * @return The mix.
     */
    private static int mix(int first, int second, int weight)
    {
        final int kept = ONE - weight;
        final int low = (first & PAIR) * kept + (second & PAIR) * weight + ROUND >>> BITS & PAIR;
        final int high = (first >>> BITS & PAIR) * kept + (second >>> BITS & PAIR) * weight + ROUND & ~PAIR;
        return high | low;
    }

    /**
     * Makes the images when the pixels of the texture changed.
     */
    private void make()
    {
        if (!made)
        {
            if (levels[0] == null)
            {
                for (int level = 0; level < count; level++)
                {
                    levels[level] = new int[widths[level] * heights[level]];
                }
            }
            final int[] full = levels[0];
            for (int i = 0; i < full.length; i++)
            {
                full[i] = AwtShapeBlend.premultiply(source[i]);
            }
            for (int level = 1; level < count; level++)
            {
                reduce(level);
            }
            made = true;
        }
    }

    /**
     * Makes an image from the previous one.
     *
     * @param level The rank of the image, at least {@code 1}.
     */
    private void reduce(int level)
    {
        final int[] large = levels[level - 1];
        final int largeWidth = widths[level - 1];
        final int lastRow = heights[level - 1] - 1;
        final int[] small = levels[level];
        final int width = widths[level];
        for (int i = 0; i < small.length; i++)
        {
            final int left = i % width * 2;
            final int right = Math.min(left + 1, largeWidth - 1);
            final int top = i / width * 2 * largeWidth;
            final int bottom = Math.min(i / width * 2 + 1, lastRow) * largeWidth;
            small[i] = mean(large[top + left], large[top + right], large[bottom + left], large[bottom + right]);
        }
    }

    /**
     * Returns the mean of four colors, each channel rounded half up.
     *
     * @param first The first color.
     * @param second The second color.
     * @param third The third color.
     * @param fourth The fourth color.
     * @return The mean.
     */
    private static int mean(int first, int second, int third, int fourth)
    {
        int result = 0;
        for (int shift = 0; shift < COLOR_BITS; shift += CHANNEL_BITS)
        {
            final int above = (first >>> shift & CHANNEL) + (second >>> shift & CHANNEL);
            final int below = (third >>> shift & CHANNEL) + (fourth >>> shift & CHANNEL);
            result |= (above + below + MEAN / 2) / MEAN << shift;
        }
        return result;
    }
}
