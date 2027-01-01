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

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Packing of a list of images into the pages of an atlas, for {@link ImageCache#pack(List, int)} (ADR-0228 decisions
 * 1, 3, 9 and 10).
 *
 * <p>
 * Atomic: every image not cached yet is decoded, the layout is computed and the bytes of the new pages and of the
 * images left with their own texture are reserved, before anything is cached. Load time only.
 * </p>
 */
final class ImagePacking
{
    /** Border of an image on each side, in pixels: half of {@link ImageAtlas#SPACING}. */
    private static final int BORDER = ImageAtlas.SPACING / 2;

    /**
     * Packs images into the pages of an atlas.
     *
     * @param cache The cache.
     * @param keys The keys.
     * @param pageSize The size of a page on each side.
     * @return The atlas holding one handle on each image of the list.
     * @throws IllegalArgumentException If the list is {@code null}, a key is {@code null} or repeated, or the page size
     *             is outside {@code [1, ImageAtlas.MAX_PAGE_SIZE]}.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a resource is missing or cannot be read.
     * @throws ImageDecodingException If no decoder is registered for a key, or a content is not a valid image.
     * @throws IllegalStateException If the pages and the images left alone would exceed the limit of the cache.
     */
    static ImageAtlas pack(ImageCache cache, List<ResourceKey> keys, int pageSize)
    {
        check(keys, pageSize);
        return new ImagePacking(cache, keys, pageSize).pack();
    }

    /**
     * Checks the arguments of a pack.
     *
     * @param keys The keys.
     * @param pageSize The size of a page.
     * @throws IllegalArgumentException If the list is {@code null}, a key is {@code null} or repeated, or the page size
     *             is outside {@code [1, ImageAtlas.MAX_PAGE_SIZE]}.
     */
    private static void check(List<ResourceKey> keys, int pageSize)
    {
        Checks.notNull(keys, "Keys");
        if (pageSize < 1 || pageSize > ImageAtlas.MAX_PAGE_SIZE)
        {
            throw new IllegalArgumentException("Page size outside [1, " + ImageAtlas.MAX_PAGE_SIZE + "]: " + pageSize);
        }
        final Set<ResourceKey> seen = new HashSet<>();
        for (int i = 0; i < keys.size(); i++)
        {
            final ResourceKey key = keys.get(i);
            Checks.notNull(key, "Key");
            if (!seen.add(key))
            {
                throw new IllegalArgumentException("Key listed twice: " + key);
            }
        }
    }

    /** The cache. */
    private final ImageCache cache;
    /** The keys, in the order of the list. */
    private final List<ResourceKey> keys;
    /** The size of a page on each side. */
    private final int pageSize;
    /** The decoded pixels of each key, {@code null} for an image already cached. */
    private final PixelBuffer[] decoded;
    /** The index of each key among the packed images, {@code -1} if not packed. */
    private final int[] packed;
    /** The number of packed images. */
    private int packedCount;

    /**
     * Decodes the images of a list not cached yet.
     *
     * @param cache The cache.
     * @param keys The keys, checked.
     * @param pageSize The size of a page, checked.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a resource is missing or cannot be read.
     * @throws ImageDecodingException If no decoder is registered for a key, or a content is not a valid image.
     */
    private ImagePacking(ImageCache cache, List<ResourceKey> keys, int pageSize)
    {
        super();

        this.cache = cache;
        this.keys = keys;
        this.pageSize = pageSize;
        final int count = keys.size();
        decoded = new PixelBuffer[count];
        packed = new int[count];
        for (int i = 0; i < count; i++)
        {
            final ResourceKey key = keys.get(i);
            packed[i] = -1;
            if (!cache.has(key, ImageCache.DECODED))
            {
                decoded[i] = cache.decode(key);
                if (fits(decoded[i]))
                {
                    packed[i] = packedCount;
                    packedCount++;
                }
            }
        }
    }

    /**
     * Lays out the images, reserves their bytes, then caches the pages and the images.
     *
     * @return The atlas holding one handle on each image of the list.
     * @throws IllegalStateException If the pages and the images left alone would exceed the limit of the cache;
     *             nothing is cached then.
     */
    private ImageAtlas pack()
    {
        final int[] widths = new int[packedCount];
        final int[] heights = new int[packedCount];
        for (int i = 0; i < decoded.length; i++)
        {
            if (packed[i] >= 0)
            {
                widths[packed[i]] = decoded[i].getWidth() + 2 * BORDER;
                heights[packed[i]] = decoded[i].getHeight() + 2 * BORDER;
            }
        }
        final AtlasPacker packer = new AtlasPacker(widths, heights, pageSize);
        reserve(packer);
        final ImagePage[] pages = createPages(packer);
        final Image[] images = new Image[decoded.length];
        for (int i = 0; i < decoded.length; i++)
        {
            images[i] = cache(i, packer, pages);
        }
        return new ImageAtlas(cache, keys, images, pages.length);
    }

    /**
     * Tells whether an image fits in a page with its border.
     *
     * @param pixels The image.
     * @return {@code true} if it fits.
     */
    private boolean fits(PixelBuffer pixels)
    {
        return pixels.getWidth() + 2 * BORDER <= pageSize && pixels.getHeight() + 2 * BORDER <= pageSize;
    }

    /**
     * Reserves the bytes of the new pages and of the images decoded but left with their own texture.
     *
     * @param packer The layout.
     * @throws IllegalStateException If they would exceed the limit of the cache.
     */
    private void reserve(AtlasPacker packer)
    {
        long bytes = 0L;
        for (int page = 0; page < packer.getPageCount(); page++)
        {
            bytes += ImageCache.bytes(packer.getPageWidth(page), packer.getPageHeight(page));
        }
        for (int i = 0; i < decoded.length; i++)
        {
            if (decoded[i] != null && packed[i] < 0)
            {
                bytes += ImageCache.bytes(decoded[i].getWidth(), decoded[i].getHeight());
            }
        }
        if (!keys.isEmpty())
        {
            cache.reserve(keys.get(0), bytes, 0L);
        }
    }

    /**
     * Creates the pages: their pixels with every packed image and its border, and their textures.
     *
     * @param packer The layout.
     * @return The pages, in their order.
     */
    private ImagePage[] createPages(AtlasPacker packer)
    {
        final int count = packer.getPageCount();
        final int[][] pixels = new int[count][];
        for (int page = 0; page < count; page++)
        {
            pixels[page] = new int[packer.getPageWidth(page) * packer.getPageHeight(page)];
        }
        for (int i = 0; i < decoded.length; i++)
        {
            if (packed[i] >= 0)
            {
                final int index = packed[i];
                final int page = packer.getPage(index);
                ImagePage.draw(pixels[page],
                               packer.getPageWidth(page),
                               packer.getLeft(index) + BORDER,
                               packer.getTop(index) + BORDER,
                               decoded[i].array(),
                               decoded[i].getWidth());
            }
        }
        final ImagePage[] pages = new ImagePage[count];
        for (int page = 0; page < count; page++)
        {
            final int width = packer.getPageWidth(page);
            pages[page] = new ImagePage(cache, width, packer.getPageHeight(page), pixels[page], true, null);
        }
        return pages;
    }

    /**
     * Caches the image of a key, or acquires the one already cached.
     *
     * @param i The index of the key.
     * @param packer The layout.
     * @param pages The pages.
     * @return A new handle on the image.
     */
    private Image cache(int i, AtlasPacker packer, ImagePage[] pages)
    {
        final ResourceKey key = keys.get(i);
        final Image image;
        if (decoded[i] == null)
        {
            image = cache.acquire(key, ImageCache.DECODED);
        }
        else if (packed[i] < 0)
        {
            image = cache.insert(key, decoded[i]);
        }
        else
        {
            final int index = packed[i];
            final ImageEntry entry = new ImageEntry(cache,
                                                    new ImageKey(key, ImageCache.DECODED),
                                                    pages[packer.getPage(index)],
                                                    packer.getLeft(index) + BORDER,
                                                    packer.getTop(index) + BORDER,
                                                    decoded[i].getWidth(),
                                                    decoded[i].getHeight());
            image = cache.store(entry);
        }
        return image;
    }
}
