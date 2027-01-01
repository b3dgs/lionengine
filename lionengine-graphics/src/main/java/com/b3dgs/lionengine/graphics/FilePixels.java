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

import com.b3dgs.lionengine.render.PixelSource;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Pixels of a page that come from one image file as they are, forgotten once the texture store no longer needs them
 * and decoded again from the file when they are asked (ADR-0641, REQ-SPRITE-024).
 *
 * <p>
 * Pixels decoded again because the game reads them stay until the texture is uploaded again: an image read pixel by
 * pixel is decoded once. Runtime thread only.
 * </p>
 */
final class FilePixels implements PixelSource
{
    /** The cache, which reads the file. */
    private final ImageCache cache;
    /** The key of the file. */
    private final ResourceKey key;
    /** Width in pixels. */
    private final int width;
    /** Height in pixels. */
    private final int height;
    /** The pixels, {@code null} while they are forgotten. */
    private int[] argb;

    /**
     * Creates the pixels of a file decoded just now.
     *
     * @param cache The cache, which reads the file.
     * @param key The key of the file.
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @param argb The pixels, never modified.
     */
    FilePixels(ImageCache cache, ResourceKey key, int width, int height, int[] argb)
    {
        super();

        this.cache = cache;
        this.key = key;
        this.width = width;
        this.height = height;
        this.argb = argb;
    }

    /**
     * Returns a size as text.
     *
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @return The text.
     */
    private static String toText(int width, int height)
    {
        return width + " x " + height;
    }

    /**
     * Returns the key of the file.
     *
     * @return The key.
     */
    ResourceKey getKey()
    {
        return key;
    }

    /**
     * {@inheritDoc}
     *
     * @throws com.b3dgs.lionengine.resources.ResourceException If the file can no longer be read.
     * @throws ImageDecodingException If the file is no longer an image of the same size.
     */
    @Override
    public int[] getPixels()
    {
        if (argb == null)
        {
            final PixelBuffer pixels = cache.decode(key);
            if (pixels.getWidth() != width || pixels.getHeight() != height)
            {
                throw new ImageDecodingException(key
                                                 + ": size changed since its loading, reload it: "
                                                 + toText(pixels.getWidth(), pixels.getHeight())
                                                 + " instead of "
                                                 + toText(width, height));
            }
            argb = pixels.array();
        }
        return argb;
    }

    @Override
    public void dropPixels()
    {
        argb = null;
    }
}
