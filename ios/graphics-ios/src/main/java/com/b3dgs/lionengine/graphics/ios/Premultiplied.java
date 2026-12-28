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
package com.b3dgs.lionengine.graphics.ios;

import com.b3dgs.lionengine.graphics.PixelBuffer;

/**
 * Conversion of the pixels Core Graphics draws, their colors multiplied by their alpha, to straight alpha. Plain Java.
 */
final class Premultiplied
{
    /** Largest component. */
    private static final int MAX = 0xFF;
    /** Shift of the alpha. */
    private static final int ALPHA = 24;
    /** Shift of the red. */
    private static final int RED = 16;
    /** Shift of the green. */
    private static final int GREEN = 8;
    /** Bytes per pixel. */
    private static final int PIXEL_BYTES = 4;

    /**
     * Converts the pixels of an image.
     *
     * @param bytes The red, green, blue and alpha of each pixel, by row from the top.
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @return The pixels.
     */
    static PixelBuffer toPixels(byte[] bytes, int width, int height)
    {
        final PixelBuffer pixels = new PixelBuffer(width, height);
        int offset = 0;
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                final int alpha = bytes[offset + PIXEL_BYTES - 1] & MAX;
                pixels.setPixel(x,
                                y,
                                alpha << ALPHA
                                   | straight(bytes[offset], alpha) << RED
                                   | straight(bytes[offset + 1], alpha) << GREEN
                                   | straight(bytes[offset + 2], alpha));
                offset += PIXEL_BYTES;
            }
        }
        return pixels;
    }

    /**
     * Divides a component by the alpha, rounded.
     *
     * @param component The component multiplied by the alpha.
     * @param alpha The alpha.
     * @return The component, {@code 0} for a transparent pixel.
     */
    private static int straight(byte component, int alpha)
    {
        final int value = component & MAX;
        final int straight;
        if (alpha == 0)
        {
            straight = 0;
        }
        else
        {
            straight = Math.min(MAX, (value * MAX + alpha / 2) / alpha);
        }
        return straight;
    }

    /**
     * Private constructor.
     */
    private Premultiplied()
    {
        super();
    }
}
