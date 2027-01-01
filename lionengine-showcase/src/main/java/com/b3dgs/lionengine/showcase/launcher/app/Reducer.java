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
package com.b3dgs.lionengine.showcase.launcher.app;

import java.util.Arrays;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.PixelBuffer;

/**
 * Reduces a picture to any smaller size: each pixel is the mean of the pixels it covers, those of its edges counted for
 * the part of them it covers.
 */
final class Reducer
{
    /** Place of the alpha in a color. */
    private static final int ALPHA_SHIFT = 24;
    /** Bits of a channel. */
    private static final int CHANNEL_BITS = 8;
    /** Mask of a channel. */
    private static final int CHANNEL_MASK = 0xFF;

    /**
     * Reduces a picture.
     *
     * @param source The picture.
     * @param width The width, in pixels, at most the one of the picture.
     * @param height The height, in pixels, at most the one of the picture.
     * @return The reduced picture.
     */
    static PixelBuffer reduce(Image source, int width, int height)
    {
        final PixelBuffer reduced = new PixelBuffer(width, height);
        final long[] sums = new long[ALPHA_SHIFT / CHANNEL_BITS + 1];
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                sum(source, x, y, width, height, sums);
                reduced.setPixel(x, y, mean(sums, (long) source.getWidth() * source.getHeight()));
            }
        }
        return reduced;
    }

    /**
     * Adds up the channels under a pixel of the reduced picture, weighted by the area covered. A pixel of the source
     * is {@code width} by {@code height} units large, a reduced one as many as the size of the source.
     *
     * @param source The picture.
     * @param x The horizontal place of the reduced pixel.
     * @param y The vertical place of the reduced pixel.
     * @param width The width of the reduced picture.
     * @param height The height of the reduced picture.
     * @param sums The blue, the green and the red, each weighted by the alpha, then the alpha.
     */
    private static void sum(Image source, int x, int y, int width, int height, long[] sums)
    {
        Arrays.fill(sums, 0L);
        final int left = x * source.getWidth();
        final int top = y * source.getHeight();
        for (int row = top / height; row * height < top + source.getHeight(); row++)
        {
            final long tall = overlap(row, height, top, source.getHeight());
            for (int column = left / width; column * width < left + source.getWidth(); column++)
            {
                add(source.getPixel(column, row), tall * overlap(column, width, left, source.getWidth()), sums);
            }
        }
    }

    /**
     * Adds a color to the sums.
     *
     * @param color The color.
     * @param area The area it covers.
     * @param sums The sums.
     */
    private static void add(int color, long area, long[] sums)
    {
        final long weight = area * (color >>> ALPHA_SHIFT);
        for (int channel = 0; channel < sums.length - 1; channel++)
        {
            sums[channel] += weight * (color >> channel * CHANNEL_BITS & CHANNEL_MASK);
        }
        sums[sums.length - 1] += weight;
    }

    /**
     * Returns the length that a pixel of the source and a reduced one share, along one axis.
     *
     * @param place The place of the pixel of the source.
     * @param size The length of a pixel of the source.
     * @param start The start of the reduced pixel.
     * @param length The length of the reduced pixel.
     * @return The length shared.
     */
    private static int overlap(int place, int size, int start, int length)
    {
        return Math.min((place + 1) * size, start + length) - Math.max(place * size, start);
    }

    /**
     * Returns the color of weighted sums.
     *
     * @param sums The sums.
     * @param area The area of a reduced pixel.
     * @return The color, transparent black without any alpha.
     */
    private static int mean(long[] sums, long area)
    {
        final long weight = sums[sums.length - 1];
        int color = 0;
        if (weight > 0L)
        {
            color = (int) ((weight + area / 2L) / area) << ALPHA_SHIFT;
            for (int channel = 0; channel < sums.length - 1; channel++)
            {
                color |= (int) ((sums[channel] + weight / 2L) / weight) << channel * CHANNEL_BITS;
            }
        }
        return color;
    }

    /**
     * Private constructor.
     */
    private Reducer()
    {
        throw new UnsupportedOperationException();
    }
}
