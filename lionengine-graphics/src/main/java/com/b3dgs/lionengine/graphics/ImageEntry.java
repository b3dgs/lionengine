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
 * Image held by an {@link ImageCache}: its immutable pixels, its texture and its reference count, shared by every
 * {@link Image} handle acquired on it (ADR-0019, ADR-0026, ADR-0047).
 *
 * <p>
 * The pixels are never modified after creation; the texture store shares them read-only. The texture is created with
 * the entry and released with its last reference, when the entry leaves the cache. A development reload replaces the
 * pixels and the texture together, with new ones (ADR-0055). Runtime thread only, checked by the cache.
 * </p>
 *
 * <p>
 * A packed entry has no pixels nor texture of its own: it is a region of an {@link AtlasPage}, whose pixels and
 * texture it reads at its offset, and which it joins at its creation and leaves with its last reference (ADR-0228).
 * </p>
 */
final class ImageEntry
{
    /** The cache holding the entry. */
    private final ImageCache cache;
    /** The texture store. */
    private final TextureStore textures;
    /** The key of the entry in the cache. */
    private final ImageKey key;
    /** Width in pixels. */
    private int width;
    /** Height in pixels. */
    private int height;
    /** The page of a packed entry, {@code null} for an entry with its own texture. */
    private final AtlasPage page;
    /** Left edge of the image in its texture, {@code 0} for an entry with its own texture. */
    private final int textureX;
    /** Top edge of the image in its texture, {@code 0} for an entry with its own texture. */
    private final int textureY;
    /** The texture of the pixels, unused by a packed entry. */
    private int texture;
    /** Pixels, packed {@code 0xAARRGGBB}, row-major; {@code null} once the entry left the cache, and when packed. */
    private int[] argb;
    /** Number of handles not released. */
    private int references;
    /** Number of times the pixels were replaced by a development reload. */
    private int version;

    /**
     * Creates the entry and its texture.
     *
     * @param cache The cache holding the entry.
     * @param key The key of the entry.
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @param argb The pixels, owned by the entry from now on and never modified.
     */
    ImageEntry(ImageCache cache, ImageKey key, int width, int height, int[] argb)
    {
        super();

        this.cache = cache;
        textures = cache.getTextures();
        this.key = key;
        this.width = width;
        this.height = height;
        this.argb = argb;
        page = null;
        textureX = 0;
        textureY = 0;
        texture = textures.create(width, height, argb);
    }

    /**
     * Creates a packed entry, a region of a page, and joins the page.
     *
     * @param cache The cache holding the entry.
     * @param key The key of the entry.
     * @param page The page holding the pixels and the texture.
     * @param textureX The left edge of the image in the page.
     * @param textureY The top edge of the image in the page.
     * @param width The width in pixels.
     * @param height The height in pixels.
     */
    ImageEntry(ImageCache cache, ImageKey key, AtlasPage page, int textureX, int textureY, int width, int height)
    {
        super();

        this.cache = cache;
        textures = cache.getTextures();
        this.key = key;
        this.width = width;
        this.height = height;
        this.page = page;
        this.textureX = textureX;
        this.textureY = textureY;
        page.join();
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
     * Releases one reference; the last one releases the texture and removes the entry from the cache.
     *
     * @throws IllegalStateException If called on another thread than the owner of the cache; nothing changes then.
     */
    void release()
    {
        cache.checkThread();
        references--;
        if (references == 0)
        {
            if (page == null)
            {
                textures.release(texture);
            }
            else
            {
                page.leave();
            }
            argb = null;
            cache.remove(key, getBytes());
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
        if (page == null)
        {
            final int newTexture = textures.create(newWidth, newHeight, newArgb);
            textures.release(texture);
            width = newWidth;
            height = newHeight;
            argb = newArgb;
            texture = newTexture;
        }
        else
        {
            page.replace(textureX, textureY, newArgb, newWidth);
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
     * Returns the bytes held by the pixels of the entry itself.
     *
     * @return The bytes, 4 per pixel, {@code 0} for a packed entry, whose pixels are counted by its page.
     */
    long getBytes()
    {
        final long bytes;
        if (page == null)
        {
            bytes = ImageCache.bytes(width, height);
        }
        else
        {
            bytes = 0L;
        }
        return bytes;
    }

    /**
     * Tells whether the entry is a region of an atlas page.
     *
     * @return {@code true} for a packed entry.
     */
    boolean isPacked()
    {
        return page != null;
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
        final int handle;
        if (page == null)
        {
            handle = texture;
        }
        else
        {
            handle = page.getTexture();
        }
        return handle;
    }

    /**
     * Uploads the texture ahead of its first use.
     *
     * @throws IllegalStateException If called on another thread than the owner of the cache.
     */
    void prepare()
    {
        cache.checkThread();
        if (page == null)
        {
            textures.prepare(texture);
        }
        else
        {
            page.prepare();
        }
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
        final int pixel;
        if (page == null)
        {
            pixel = argb[y * width + x];
        }
        else
        {
            pixel = page.getPixels()[(textureY + y) * page.getWidth() + textureX + x];
        }
        return pixel;
    }

    /**
     * Copies the pixels into a new buffer.
     *
     * @return The buffer, owned by the caller.
     */
    PixelBuffer copyToBuffer()
    {
        final PixelBuffer copy = new PixelBuffer(width, height);
        if (page == null)
        {
            copy.setPixels(argb);
        }
        else
        {
            final int[] pixels = page.getPixels();
            final int stride = page.getWidth();
            final int[] target = copy.array();
            for (int row = 0; row < height; row++)
            {
                System.arraycopy(pixels, (textureY + row) * stride + textureX, target, row * width, width);
            }
        }
        return copy;
    }
}
