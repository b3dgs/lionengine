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

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Image held by an {@link ImageCache}: a region of an {@link ImagePage}, which holds its immutable pixels and its
 * texture, and its reference count, shared by every {@link Image} handle acquired on it (ADR-0019, ADR-0026, ADR-0047).
 *
 * <p>
 * An entry reads the pixels and the texture of its page at its offset; it joins the page at its creation and leaves it
 * with its last reference, when it leaves the cache. The page of a packed entry is the one of an atlas, shared with
 * others (ADR-0228); the page of another entry is its own and has its size. A development reload replaces the pixels
 * and the texture of the page together, with new ones (ADR-0055). Runtime thread only, checked by the cache.
 * </p>
 */
final class ImageEntry
{
    /**
     * Creates an entry with its own texture, on a page of its size.
     *
     * @param cache The cache holding the entry.
     * @param key The key of the entry.
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @param argb The pixels, owned by the page of the entry from now on and never modified.
     * @param file The image file to read the pixels from once they were dropped, {@code null} to keep them.
     * @return The entry, without handle yet.
     */
    static ImageEntry create(ImageCache cache, ImageKey key, int width, int height, int[] argb, ResourceKey file)
    {
        return new ImageEntry(cache, key, new ImagePage(cache, width, height, argb, false, file), 0, 0, width, height);
    }

    /** The cache holding the entry. */
    private final ImageCache cache;
    /** The key of the entry in the cache. */
    private final ImageKey key;
    /** Width in pixels. */
    private int width;
    /** Height in pixels. */
    private int height;
    /** The page holding the pixels and the texture. */
    private final ImagePage page;
    /** Left edge of the image in its texture, {@code 0} for an entry with its own texture. */
    private final int textureX;
    /** Top edge of the image in its texture, {@code 0} for an entry with its own texture. */
    private final int textureY;
    /** The trimmed cells of a sheet, {@code null} for an image that holds every pixel of its resource. */
    private final SheetTrim trim;
    /** Number of handles not released. */
    private int references;
    /** Number of times the pixels were replaced by a development reload. */
    private int version;

    /**
     * Creates an entry, a region of a page, and joins the page.
     *
     * @param cache The cache holding the entry.
     * @param key The key of the entry.
     * @param page The page holding the pixels and the texture.
     * @param textureX The left edge of the image in the page.
     * @param textureY The top edge of the image in the page.
     * @param width The width in pixels.
     * @param height The height in pixels.
     */
    ImageEntry(ImageCache cache, ImageKey key, ImagePage page, int textureX, int textureY, int width, int height)
    {
        super();

        this.cache = cache;
        this.key = key;
        this.width = width;
        this.height = height;
        this.page = page;
        this.textureX = textureX;
        this.textureY = textureY;
        trim = null;
        page.join();
    }

    /**
     * Creates an entry from an image of an atlas file, and joins its page (ADR-0568).
     *
     * @param cache The cache holding the entry.
     * @param page The page of the image.
     * @param entry The image of the file.
     */
    ImageEntry(ImageCache cache, ImagePage page, AtlasEntry entry)
    {
        super();

        this.cache = cache;
        key = new ImageKey(entry.image(), entry.getDiscriminator());
        width = entry.width();
        height = entry.height();
        this.page = page;
        textureX = entry.x();
        textureY = entry.y();
        trim = entry.trim();
        page.join();
    }

    /**
     * Returns the trimmed cells of a sheet.
     *
     * @return The trim, {@code null} for an image that holds every pixel of its resource.
     */
    SheetTrim getTrim()
    {
        return trim;
    }

    /**
     * Tells whether the entry belongs to a cache.
     *
     * @param owner The cache.
     * @return {@code true} if the entry is held by this cache.
     */
    boolean belongsTo(ImageCache owner)
    {
        return cache == owner;
    }

    /**
     * Acquires a new handle on the entry.
     *
     * @return The handle, one more reference.
     */
    Image acquire()
    {
        references++;
        return new Image(this);
    }

    /**
     * Releases one reference; the last one leaves the page and removes the entry from the cache.
     *
     * @throws IllegalStateException If called on another thread than the owner of the cache; nothing changes then.
     */
    void release()
    {
        cache.checkThread();
        references--;
        if (references == 0)
        {
            page.leave();
            cache.remove(key);
        }
    }

    /**
     * Replaces the pixels and the texture, for a development reload: creates the new texture, then releases the
     * previous one. A packed entry keeps its size and its offset: its page gets the new texture.
     *
     * @param newWidth The new width in pixels.
     * @param newHeight The new height in pixels.
     * @param newArgb The new pixels, owned by the entry from now on and never modified (copied into the page of a
     *            packed entry).
     */
    void replace(int newWidth, int newHeight, int[] newArgb)
    {
        version++;
        if (isPacked())
        {
            page.replace(textureX, textureY, newArgb, newWidth);
        }
        else
        {
            page.replace(newWidth, newHeight, newArgb);
            width = newWidth;
            height = newHeight;
        }
    }

    /**
     * Returns the number of times the pixels were replaced, for what was computed from them.
     *
     * @return The number of development reloads of the entry.
     */
    int getVersion()
    {
        return version;
    }

    /**
     * Returns the bytes held by the page of the entry.
     *
     * @return The bytes, 4 per pixel of the page.
     */
    long getBytes()
    {
        return page.getBytes();
    }

    /**
     * Tells whether the entry is a region of an atlas page.
     *
     * @return {@code true} for a packed entry.
     */
    boolean isPacked()
    {
        return page.isAtlas();
    }

    /**
     * Returns the left edge of the image in its texture.
     *
     * @return The left edge in pixels, {@code 0} for an entry with its own texture.
     */
    int getTextureX()
    {
        return textureX;
    }

    /**
     * Returns the top edge of the image in its texture.
     *
     * @return The top edge in pixels, {@code 0} for an entry with its own texture.
     */
    int getTextureY()
    {
        return textureY;
    }

    /**
     * Returns the key of the entry.
     *
     * @return The key.
     */
    ImageKey getKey()
    {
        return key;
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
     * Returns the height.
     *
     * @return The height in pixels.
     */
    int getHeight()
    {
        return height;
    }

    /**
     * Returns the texture.
     *
     * @return The texture handle.
     */
    int getTexture()
    {
        return page.getTexture();
    }

    /**
     * Uploads the texture ahead of its first use.
     *
     * @throws IllegalStateException If called on another thread than the owner of the cache.
     */
    void prepare()
    {
        cache.checkThread();
        page.prepare();
    }

    /**
     * Returns a pixel.
     *
     * @param x The column.
     * @param y The row.
     * @return The pixel.
     * @throws IndexOutOfBoundsException If the pixel is outside the image.
     */
    int getPixel(int x, int y)
    {
        if (x < 0 || x >= width || y < 0 || y >= height)
        {
            throw new IndexOutOfBoundsException("Pixel (" + x + ", " + y + ") outside " + width + " x " + height);
        }
        return page.getPixels()[(textureY + y) * page.getWidth() + textureX + x];
    }

    /**
     * Copies the pixels into a new buffer.
     *
     * @return The buffer, owned by the caller.
     */
    PixelBuffer copyToBuffer()
    {
        final PixelBuffer copy = new PixelBuffer(width, height);
        final int[] pixels = page.getPixels();
        final int stride = page.getWidth();
        final int[] target = copy.array();
        for (int row = 0; row < height; row++)
        {
            System.arraycopy(pixels, (textureY + row) * stride + textureX, target, row * width, width);
        }
        return copy;
    }
}
