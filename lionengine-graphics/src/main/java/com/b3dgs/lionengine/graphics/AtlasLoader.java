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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Loads an atlas packed when the game was built, the file {@link #FORMAT} and its pages, into an {@link ImageCache}
 * (REQ-ATLAS-005, ADR-0568).
 *
 * <p>
 * A game loads the atlas of a scene first, then its sheets, fonts, particles and maps by the same keys as without an
 * atlas: an image packed whole is shared by every later acquisition of its key, as after
 * {@link ImageCache#pack(List)}, and a sheet whose cells were trimmed is given by {@link SheetLoader} as a sheet of
 * trimmed frames, {@link SpriteSheet#isGrid()} {@code false}, that {@link Sprite}, {@link AnimatedSprite} and
 * {@link ParticleEmitter} draw as the untrimmed one. The images packed need not be in the resources of the game.
 * </p>
 *
 * <p>
 * The trimmed cells are given only to a sheet of the same image and the same grid; {@link ImageCache#load(ResourceKey)}
 * of a trimmed image, or a sheet of another grid, reads the image itself, which must then be in the resources.
 * </p>
 *
 * <p>
 * An image already cached stays as it is, and a page is given a texture only when an image of it is taken. A failed
 * load changes nothing in the cache. The pixels of a page may leave the memory once the graphics card has them
 * ({@link ImageCache#setPixelsDropped(boolean)}).
 * </p>
 *
 * @since 11.0.0
 */
public final class AtlasLoader
{
    /** Format of the file. */
    public static final String FORMAT = "lionengine.atlas";
    /** Highest version of the format read. */
    public static final int VERSION = 1;

    /**
     * Returns the schema of the file.
     *
     * @return The closed schema, always the same instance.
     */
    public static Schema getSchema()
    {
        return AtlasSchema.SCHEMA;
    }

    /** The resources. */
    private final Resources resources;
    /** The reader. */
    private final JsonReader reader;

    /**
     * Creates a loader with the default limits of {@link JsonReader}.
     *
     * @param resources The resources holding the file and its pages (never {@code null}).
     * @throws IllegalArgumentException If the resources are {@code null}.
     */
    public AtlasLoader(Resources resources)
    {
        this(resources, new JsonReader());
    }

    /**
     * Creates a loader.
     *
     * @param resources The resources holding the file (never {@code null}).
     * @param reader The reader of the file (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public AtlasLoader(Resources resources, JsonReader reader)
    {
        super();

        Checks.notNull(resources, "Resources");
        Checks.notNull(reader, "Reader");
        this.resources = resources;
        this.reader = reader;
    }

    /**
     * Loads an atlas, on the thread that owns the cache.
     *
     * @param cache The cache, over the resources holding the pages (never {@code null}).
     * @param key The key of the atlas file (never {@code null}).
     * @return The atlas, which holds one handle on each of its images; the game releases it.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the pages would exceed the limit of the cache, or if called on another thread
     *             than the owner of the cache.
     * @throws ResourceException If the file or a page is missing or cannot be read.
     * @throws DefinitionException If the content of the file is not valid.
     * @throws ImageDecodingException If a page is not a valid image.
     */
    public ImageAtlas load(ImageCache cache, ResourceKey key)
    {
        Checks.notNull(cache, "Cache");
        Checks.notNull(key, "Key");
        cache.checkThread();
        final AtlasDefinition definition = new AtlasDefinition(resources.readJson(key, reader).asObject());
        final PixelBuffer[] pixels = decode(cache, definition);
        reserve(cache, key, pixels);
        return store(cache, definition, pixels);
    }

    /**
     * Decodes the pages holding an image that is not cached yet.
     *
     * @param cache The cache.
     * @param definition The content of the file.
     * @return The pages, {@code null} for one without a new image.
     */
    private static PixelBuffer[] decode(ImageCache cache, AtlasDefinition definition)
    {
        final List<AtlasEntry> entries = definition.getEntries();
        final PixelBuffer[] pixels = new PixelBuffer[definition.getPages().size()];
        for (int i = 0; i < entries.size(); i++)
        {
            final AtlasEntry entry = entries.get(i);
            final int page = entry.page();
            if (!cache.has(entry.image(), entry.getDiscriminator()))
            {
                if (pixels[page] == null)
                {
                    pixels[page] = cache.decode(definition.getPages().get(page));
                }
                definition.checkInside(i, pixels[page].getWidth(), pixels[page].getHeight());
            }
        }
        return pixels;
    }

    /**
     * Checks that the pages fit in the limit of the cache.
     *
     * @param cache The cache.
     * @param key The key of the atlas file.
     * @param pixels The pages.
     * @throws IllegalStateException If they would exceed it.
     */
    private static void reserve(ImageCache cache, ResourceKey key, PixelBuffer[] pixels)
    {
        long bytes = 0L;
        for (final PixelBuffer page : pixels)
        {
            if (page != null)
            {
                bytes += ImageCache.bytes(page.getWidth(), page.getHeight());
            }
        }
        cache.reserve(key, bytes, 0L);
    }

    /**
     * Caches the pages and the images.
     *
     * @param cache The cache.
     * @param definition The content of the file.
     * @param pixels The pages.
     * @return The atlas.
     */
    private static ImageAtlas store(ImageCache cache, AtlasDefinition definition, PixelBuffer[] pixels)
    {
        final ImagePage[] pages = new ImagePage[pixels.length];
        int count = 0;
        for (int i = 0; i < pages.length; i++)
        {
            if (pixels[i] != null)
            {
                pages[i] = new ImagePage(cache,
                                         pixels[i].getWidth(),
                                         pixels[i].getHeight(),
                                         pixels[i].array(),
                                         true,
                                         cache.getFile(definition.getPages().get(i)));
                count++;
            }
        }
        final List<AtlasEntry> entries = definition.getEntries();
        final List<ResourceKey> keys = new ArrayList<>(entries.size());
        final Image[] images = new Image[entries.size()];
        for (int i = 0; i < images.length; i++)
        {
            final AtlasEntry entry = entries.get(i);
            keys.add(entry.image());
            if (cache.has(entry.image(), entry.getDiscriminator()))
            {
                images[i] = cache.acquire(entry.image(), entry.getDiscriminator());
            }
            else
            {
                images[i] = cache.store(new ImageEntry(cache, pages[entry.page()], entry));
            }
        }
        return new ImageAtlas(cache, keys, images, count);
    }
}
