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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Images packed together into the shared textures of a few pages, by {@link ImageCache#pack(List, int)} or read by
 * {@link AtlasLoader} from an atlas packed when the game was built, held and released together (ADR-0228, ADR-0568,
 * REQ-ATLAS-001, REQ-ATLAS-002, REQ-ATLAS-005).
 *
 * <p>
 * The atlas holds one handle on each image of its list, in the order of the list; {@link #get(ResourceKey)} returns
 * that handle, owned by the atlas. While an image is cached, every other acquisition of its key ({@code load}, the
 * sheet, font, particle and tile map loaders) shares the same packed image, so a scene packs its images at its entry,
 * loads its sheets as before, and releases the atlas with them at its exit. Each page is at most the page size given
 * to the cache on each side ({@link #DEFAULT_PAGE_SIZE} by default), cut to its content; each image is bordered by one
 * pixel repeating its edges, so images are {@link #SPACING} pixels apart. An image too large for a page, or already
 * cached with its own texture when the list was packed, keeps its own texture ({@link #isPacked(ResourceKey)} is
 * {@code false}). A packed image starts at {@link Image#getTextureX()} and {@link Image#getTextureY()} in the texture
 * of its page.
 * </p>
 *
 * <p>
 * Releasing the atlas releases its handles, idempotently; an image leaves the cache with its last handle, and a page
 * and its texture with the last of its images. A released atlas refuses every call but {@link #isReleased()},
 * {@link #release()}, {@link #size()} and {@link #getPageCount()}. A key the atlas does not hold is refused with an
 * {@link IllegalStateException} naming it, as a {@link SheetGroup} refuses an id. Threads: runtime thread only
 * (ADR-0018, ADR-0055).
 * </p>
 *
 * @since 11.0.0
 */
public final class ImageAtlas
{
    /** Default size of a page on each side, in pixels: the guaranteed minimum of OpenGL ES 3 (ADR-0228). */
    public static final int DEFAULT_PAGE_SIZE = 2048;
    /** Largest size of a page on each side, in pixels: the largest texture of the desktop graphics cards. */
    public static final int MAX_PAGE_SIZE = 16_384;
    /** Pixels between two packed images: the border of one pixel repeating the edges of each image. */
    public static final int SPACING = 2;

    /** Error message of a released atlas. */
    private static final String ERROR_RELEASED = "Image atlas released";
    /** Error message of a key not in the atlas. */
    private static final String ERROR_KEY = "Image not in the atlas: ";
    /** Name of the key argument, for the messages. */
    private static final String NAME_KEY = "Key";

    /** The cache of the images. */
    private final ImageCache cache;
    /** The handles, in the order of the list. */
    private final Image[] images;
    /** The handles by key. */
    private final Map<ResourceKey, Image> byKey = new HashMap<>();
    /** The number of pages created by the pack. */
    private final int pageCount;
    /** {@code true} once released. */
    private boolean released;

    /**
     * Creates an atlas over the handles of its images, for {@link ImageCache} only.
     *
     * @param cache The cache of the images.
     * @param keys The keys, in the order of the list.
     * @param images The handles, in the same order, owned by the atlas from now on.
     * @param pageCount The number of pages created by the pack.
     */
    ImageAtlas(ImageCache cache, List<ResourceKey> keys, Image[] images, int pageCount)
    {
        super();

        this.cache = cache;
        this.images = images;
        this.pageCount = pageCount;
        for (int i = 0; i < images.length; i++)
        {
            if (images[i].getEntry().getTrim() == null)
            {
                byKey.put(keys.get(i), images[i]);
            }
        }
    }

    /**
     * Returns the number of images of the atlas.
     *
     * @return The number of keys packed, those left with their own texture and the trimmed sheets included.
     */
    public int size()
    {
        return images.length;
    }

    /**
     * Returns the number of pages the pack created.
     *
     * @return The number of pages, {@code 0} when no image was packed; pages shared with no other atlas.
     */
    public int getPageCount()
    {
        return pageCount;
    }

    /**
     * Tells whether the atlas holds the image of a key. The image of a trimmed sheet is not one: its cells are drawn
     * through the sheet, loaded by {@link SheetLoader}.
     *
     * @param key The resource key (never {@code null}).
     * @return {@code true} if the image was packed whole.
     * @throws IllegalArgumentException If the key is {@code null}.
     * @throws IllegalStateException If the atlas is released, or if called on another thread than the owner of the
     *             cache.
     */
    public boolean has(ResourceKey key)
    {
        checkUsable();
        Checks.notNull(key, NAME_KEY);
        return byKey.containsKey(key);
    }

    /**
     * Returns the handle the atlas holds on an image, to draw it or to build a sprite; the atlas owns it.
     *
     * @param key The resource key, one of the list packed (never {@code null}).
     * @return The handle, released with the atlas: acquire the image from the cache to keep it longer.
     * @throws IllegalArgumentException If the key is {@code null}.
     * @throws IllegalStateException If the key is not in the atlas, if the atlas is released, or if called on another
     *             thread than the owner of the cache.
     */
    public Image get(ResourceKey key)
    {
        checkUsable();
        Checks.notNull(key, NAME_KEY);
        final Image image = byKey.get(key);
        if (image == null)
        {
            throw new IllegalStateException(ERROR_KEY + key);
        }
        return image;
    }

    /**
     * Tells whether an image is a region of a page.
     *
     * @param key The resource key, one of the list packed (never {@code null}).
     * @return {@code true} if the image is drawn from a page, {@code false} if it keeps its own texture: too large for
     *         a page, or already cached with its own texture when the list was packed.
     * @throws IllegalArgumentException If the key is {@code null}.
     * @throws IllegalStateException If the key is not in the atlas, if the atlas is released, or if called on another
     *             thread than the owner of the cache.
     */
    public boolean isPacked(ResourceKey key)
    {
        return get(key).isPacked();
    }

    /**
     * Tells whether the atlas is released.
     *
     * @return {@code true} once {@link #release()} was called.
     */
    public boolean isReleased()
    {
        return released;
    }

    /**
     * Releases the handles of the atlas, in the order of the list; a second release does nothing.
     *
     * @throws IllegalStateException If called on another thread than the owner of the cache; nothing is released then.
     */
    public void release()
    {
        if (!released)
        {
            cache.checkThread();
            for (int i = 0; i < images.length; i++)
            {
                images[i].release();
            }
            released = true;
        }
    }

    /**
     * Checks that the atlas may be used.
     *
     * @throws IllegalStateException If the atlas is released, or if called on another thread than the owner of the
     *             cache.
     */
    private void checkUsable()
    {
        cache.checkThread();
        if (released)
        {
            throw new IllegalStateException(ERROR_RELEASED);
        }
    }
}
