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
 * Index map shared by the handles of an {@link ImageCache}: the slots of an image for the source colors of a palette,
 * its resource in the texture store and its reference count (ADR-0245, ADR-0249, REQ-RASTER-004).
 *
 * <p>
 * The slots are computed once, at the creation, and never change; the texture store shares their array. The entry
 * remembers the cached image it was computed from: once that image left the cache, was packed or was reloaded, the
 * cache bakes another entry under the same key, and this one lives on for its handles only. The last release frees
 * the resource of the store and removes the entry from the cache. Runtime thread only.
 * </p>
 */
final class IndexMapEntry
{
    /** Mask reading a slot, a byte, as an unsigned value. */
    private static final int BYTE = 0xFF;

    /** The cache holding the entry. */
    private final ImageCache cache;
    /** The texture store. */
    private final TextureStore textures;
    /** The key of the entry: the key and the discriminator of its image, followed by the source key of the palette. */
    private final ImageKey key;
    /** The cached image the slots were computed from. */
    private final ImageEntry source;
    /** The number of reloads of that image when the slots were computed. */
    private final int version;
    /** Width of the image in pixels. */
    private final int width;
    /** Height of the image in pixels. */
    private final int height;
    /** Left edge of the image in its texture. */
    private final int textureX;
    /** Top edge of the image in its texture. */
    private final int textureY;
    /** Number of source colors of the palette. */
    private final int colors;
    /** Handle of the index map in the texture store. */
    private final int handle;
    /** Slots of the pixels, one byte each, row by row; {@code null} once the last handle is released. */
    private byte[] slots;
    /** Number of handles not released. */
    private int references;

    /**
     * Creates the entry: computes the slots of an image and creates its index map in the texture store, at the place
     * of the image in its texture.
     *
     * @param cache The cache holding the entry.
     * @param key The key of the entry.
     * @param image The image, alive.
     * @param palette The palette whose source colors give the slots.
     */
    private IndexMapEntry(ImageCache cache, ImageKey key, Image image, RasterPalette palette)
    {
        super();

        this.cache = cache;
        textures = cache.getTextures();
        this.key = key;
        source = image.getEntry();
        version = source.getVersion();
        width = image.getWidth();
        height = image.getHeight();
        textureX = image.getTextureX();
        textureY = image.getTextureY();
        colors = palette.getColorCount();
        slots = index(image, palette);
        handle = textures.createIndexMap(textureX, textureY, width, height, colors, slots);
    }

    /**
     * Computes the slots of the pixels of an image, read one by one: no copy of the image is made.
     *
     * @param image The image.
     * @param palette The palette whose source colors give the slots.
     * @return The slots, one byte per pixel, row by row.
     */
    private static byte[] index(Image image, RasterPalette palette)
    {
        final int width = image.getWidth();
        final int height = image.getHeight();
        final byte[] slots = new byte[width * height];
        int previous = 0;
        byte slot = 0;
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                final int pixel = image.getPixel(x, y);
                if (pixel != previous)
                {
                    previous = pixel;
                    slot = (byte) palette.getSlot(pixel);
                }
                slots[y * width + x] = slot;
            }
        }
        return slots;
    }

    /**
     * Tells whether the slots are those of an image as it is cached now.
     *
     * @param image The image.
     * @return {@code true} if the slots were computed from the cached image of this handle, and that image was not
     *         reloaded since; {@code false} for an image cached again after it left the cache, packed since, or
     *         reloaded.
     */
    boolean isOf(Image image)
    {
        return image.getEntry() == source && source.getVersion() == version;
    }

    /**
     * Bakes the index map of an image for a palette.
     *
     * @param cache The cache holding the entry.
     * @param key The key of the entry.
     * @param image The image, alive.
     * @param palette The palette whose source colors give the slots.
     * @return The entry, without handle yet.
     */
    static IndexMapEntry bake(ImageCache cache, ImageKey key, Image image, RasterPalette palette)
    {
        return new IndexMapEntry(cache, key, image, palette);
    }

    /**
     * Acquires a new handle on the entry.
     *
     * @return The handle, one more reference.
     */
    IndexMap acquire()
    {
        references++;
        return new IndexMap(this);
    }

    /**
     * Releases one reference; the last one releases the index map of the store and removes the entry from the cache.
     *
     * @throws IllegalStateException If called on another thread than the owner of the cache.
     */
    void release()
    {
        cache.checkThread();
        references--;
        if (references == 0)
        {
            textures.release(handle);
            slots = null;
            cache.removeIndexMap(key, this);
        }
    }

    /**
     * Returns the bytes held by the slots.
     *
     * @return One byte per pixel.
     */
    long getBytes()
    {
        return (long) width * height;
    }

    /**
     * Returns the key of the image.
     *
     * @return The key of the entry.
     */
    ImageKey getKey()
    {
        return key;
    }

    /**
     * Returns the handle of the index map in the texture store.
     *
     * @return The handle.
     */
    int getHandle()
    {
        return handle;
    }

    /**
     * Returns the number of colors.
     *
     * @return The number of source colors of the palette.
     */
    int getColorCount()
    {
        return colors;
    }

    /**
     * Returns the width.
     *
     * @return The width of the image in pixels.
     */
    int getWidth()
    {
        return width;
    }

    /**
     * Returns the height.
     *
     * @return The height of the image in pixels.
     */
    int getHeight()
    {
        return height;
    }

    /**
     * Returns the left edge of the image in its texture.
     *
     * @return The left edge in texture pixels.
     */
    int getTextureX()
    {
        return textureX;
    }

    /**
     * Returns the top edge of the image in its texture.
     *
     * @return The top edge in texture pixels.
     */
    int getTextureY()
    {
        return textureY;
    }

    /**
     * Returns the slot of a pixel.
     *
     * @param x The column of the pixel, in {@code [0, getWidth())}.
     * @param y The row of the pixel, in {@code [0, getHeight())}.
     * @return The slot, {@code 0} for a pixel whose color is not a source color of the palette.
     * @throws IndexOutOfBoundsException If the pixel is outside the image.
     */
    int getSlot(int x, int y)
    {
        if (x < 0 || x >= width || y < 0 || y >= height)
        {
            throw new IndexOutOfBoundsException("Pixel outside the index map: " + x + ", " + y);
        }
        return slots[y * width + x] & BYTE;
    }
}
