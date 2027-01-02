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

import com.b3dgs.lionengine.render.TextureSampling;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Pixels and texture of cached images: the page of an atlas, shared by the images packed in it, each one bordered by
 * one pixel repeating its edges (ADR-0228 decisions 3, 10 and 11), or the page of one image that fills it.
 *
 * <p>
 * The pixels are never modified after creation; the texture store shares them read-only (ADR-0047). Those of an image
 * file may be dropped once uploaded, and read again from it ({@link FilePixels}, ADR-0641). The page counts
 * its bytes in the cache and its images still cached; the last one to leave the cache releases the texture and frees
 * the bytes. A development reload of an image of the page replaces the pixels and the texture together, with new ones.
 * Runtime thread only, checked by the cache.
 * </p>
 */
final class ImagePage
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
    /** The sampling of the texture, kept by a development reload. */
    private final TextureSampling sampling;
    /** {@code true} for the page of an atlas, {@code false} for the page of one image. */
    private final boolean atlas;
    /** Width in pixels. */
    private int width;
    /** Height in pixels. */
    private int height;
    /**
     * The pixels, packed {@code 0xAARRGGBB}, row-major; {@code null} once the page left memory, or when {@link #file}
     * gives them.
     */
    private int[] argb;
    /** The pixels that can be read again from their file, {@code null} when the page keeps them. */
    private FilePixels file;
    /** The texture of the pixels. */
    private int texture;
    /** Number of images of the page still cached. */
    private int images;

    /**
     * Creates a page and its texture, and counts its bytes in the cache, which reserved them.
     *
     * @param cache The cache holding its images.
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @param argb The pixels, owned by the page from now on and never modified.
     * @param atlas {@code true} for the page of an atlas, {@code false} for the page of one image.
     * @param key The image file to read the pixels from once they were dropped, {@code null} to keep them.
     */
    ImagePage(ImageCache cache, int width, int height, int[] argb, boolean atlas, ResourceKey key)
    {
        super();

        this.cache = cache;
        textures = cache.getTextures();
        sampling = cache.isSmooth() ? TextureSampling.SMOOTH : TextureSampling.SHARP;
        this.width = width;
        this.height = height;
        this.atlas = atlas;
        texture = create(argb, key);
        cache.claim(getBytes());
    }

    /**
     * Creates a texture of the size of the page and takes its pixels.
     *
     * @param pixels The pixels.
     * @param key The image file to read them from once they were dropped, {@code null} to keep them.
     * @return The texture.
     */
    private int create(int[] pixels, ResourceKey key)
    {
        final int created;
        if (key == null)
        {
            file = null;
            argb = pixels;
            created = textures.create(width, height, pixels, sampling);
        }
        else
        {
            file = new FilePixels(cache, key, width, height, pixels);
            argb = null;
            created = textures.createFrom(width, height, file, sampling);
        }
        return created;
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
            file = null;
            cache.free(getBytes());
        }
    }

    /**
     * Replaces an image of the page, of the same size, for a development reload: creates the texture of a copy of the
     * pixels with the new image, then releases the previous one. The page keeps its pixels from then on: no file holds
     * them.
     *
     * @param left The left edge of the image in the page.
     * @param top The top edge of the image in the page.
     * @param pixels The new pixels of the image.
     * @param imageWidth The width of the image.
     */
    void replace(int left, int top, int[] pixels, int imageWidth)
    {
        final int[] copy = getPixels().clone();
        draw(copy, width, left, top, pixels, imageWidth);
        final int previous = texture;
        texture = create(copy, null);
        textures.release(previous);
    }

    /**
     * Replaces the whole page of one image, whose size may change, for a development reload: creates the new texture,
     * then releases the previous one.
     *
     * @param newWidth The new width in pixels.
     * @param newHeight The new height in pixels.
     * @param newArgb The new pixels, owned by the page from now on and never modified.
     */
    void replace(int newWidth, int newHeight, int[] newArgb)
    {
        final int previous = texture;
        cache.free(getBytes());
        width = newWidth;
        height = newHeight;
        texture = create(newArgb, file == null ? null : file.getKey());
        textures.release(previous);
        cache.claim(getBytes());
    }

    /**
     * Tells whether the page is the one of an atlas.
     *
     * @return {@code true} for the page of an atlas, {@code false} for the page of one image.
     */
    boolean isAtlas()
    {
        return atlas;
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
     * Returns the pixels, read-only, decoded again from their file if they were dropped.
     *
     * @return The pixels of the page, never modified.
     * @throws com.b3dgs.lionengine.resources.ResourceException If they were dropped and the file can no longer be read.
     * @throws ImageDecodingException If they were dropped and the file is no longer an image of the same size.
     */
    int[] getPixels()
    {
        return file == null ? argb : file.getPixels();
    }

    /**
     * Prepares the texture: uploads it now instead of at its first draw.
     */
    void prepare()
    {
        textures.prepare(texture);
    }
}
