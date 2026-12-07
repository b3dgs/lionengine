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

import com.b3dgs.lionengine.render.TextureStore;

/**
 * Page of an atlas: the pixels and the texture shared by the images packed in it, each one bordered by one pixel
 * repeating its edges (ADR-0228 decisions 3, 10 and 11).
 *
 * <p>
 * The pixels are never modified after creation; the texture store shares them read-only (ADR-0047). The page counts
 * its images still cached; the last one to leave the cache releases the texture and frees the bytes of the page. A
 * development reload of an image of the page replaces the pixels and the texture together, with new ones. Runtime
 * thread only, checked by the cache.
 * </p>
 */
final class AtlasPage
{
    /**
     * Draws an image and its border of repeated edge pixels into the pixels of a page.
     *
     * @param page The pixels of the page.
     * @param pageWidth The width of the page.
     * @param left The left edge of the image in the page, the border being on its left.
     * @param top The top edge of the image in the page, the border being above it.
     * @param pixels The pixels of the image, row-major.
     * @param width The width of the image.
     */
    static void draw(int[] page, int pageWidth, int left, int top, int[] pixels, int width)
    {
        final int height = pixels.length / width;
        for (int row = -1; row <= height; row++)
        {
            final int source = Math.clamp(row, 0, height - 1) * width;
            final int target = (top + row) * pageWidth + left;
            page[target - 1] = pixels[source];
            System.arraycopy(pixels, source, page, target, width);
            page[target + width] = pixels[source + width - 1];
        }
    }

    /** The cache holding the images of the page. */
    private final ImageCache cache;
    /** The texture store. */
    private final TextureStore textures;
    /** Width in pixels. */
    private final int width;
    /** Height in pixels. */
    private final int height;
    /** The pixels, packed {@code 0xAARRGGBB}, row-major; {@code null} once the page left memory. */
    private int[] argb;
    /** The texture of the pixels. */
    private int texture;
    /** Number of images of the page still cached. */
    private int images;

    /**
     * Creates a page and its texture.
     *
     * @param cache The cache holding its images.
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @param argb The pixels, owned by the page from now on and never modified.
     */
    AtlasPage(ImageCache cache, int width, int height, int[] argb)
    {
        super();

        this.cache = cache;
        textures = cache.getTextures();
        this.width = width;
        this.height = height;
        this.argb = argb;
        texture = textures.create(width, height, argb);
    }

    /**
     * Counts one more image cached in the page.
     */
    void join()
    {
        images++;
    }

    /**
     * Counts one image less; the last one releases the texture and frees the bytes of the page.
     */
    void leave()
    {
        images--;
        if (images == 0)
        {
            textures.release(texture);
            argb = null;
            cache.free(getBytes());
        }
    }

    /**
     * Replaces an image of the page, of the same size, for a development reload: creates the texture of a copy of the
     * pixels with the new image, then releases the previous one.
     *
     * @param left The left edge of the image in the page.
     * @param top The top edge of the image in the page.
     * @param pixels The new pixels of the image.
     * @param imageWidth The width of the image.
     */
    void replace(int left, int top, int[] pixels, int imageWidth)
    {
        final int[] copy = argb.clone();
        draw(copy, width, left, top, pixels, imageWidth);
        final int newTexture = textures.create(width, height, copy);
        textures.release(texture);
        argb = copy;
        texture = newTexture;
    }

    /**
     * Returns the bytes held by the pixels of the page.
     *
     * @return The bytes, 4 per pixel.
     */
    long getBytes()
    {
        return ImageCache.bytes(width, height);
    }

    /**
     * Returns the width.
     *
     * @return The width in pixels.
     */
    int getWidth()
    {
        return width;
    }

    /**
     * Returns the texture.
     *
     * @return The texture handle.
     */
    int getTexture()
    {
        return texture;
    }

    /**
     * Returns the pixels, read-only.
     *
     * @return The pixels of the page, never modified.
     */
    int[] getPixels()
    {
        return argb;
    }

    /**
     * Prepares the texture: uploads it now instead of at its first draw.
     */
    void prepare()
    {
        textures.prepare(texture);
    }
}
