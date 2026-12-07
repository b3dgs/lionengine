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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test {@link ImageCache#pack(List, int)} and {@link ImageAtlas}: the pages, the borders, the sharing with later
 * loads, the images left alone, the atomic failures, the memory, the release, the reload and the refusals (ADR-0228,
 * REQ-ATLAS-001, REQ-ATLAS-002).
 */
final class ImageCachePackTest
{
    /** Key of an image of 3 by 2 pixels. */
    private static final ResourceKey HERO = new ResourceKey("sprites/hero.png");
    /** Key of an image of 2 by 2 pixels. */
    private static final ResourceKey COIN = new ResourceKey("sprites/coin.png");
    /** Key of an image of 1 by 3 pixels. */
    private static final ResourceKey POLE = new ResourceKey("sprites/pole.png");
    /** Key of an image of 3 by 2 pixels, the normals of the hero. */
    private static final ResourceKey NORMALS = new ResourceKey("sprites/hero-normals.png");
    /** Key without resource. */
    private static final ResourceKey MISSING = new ResourceKey("sprites/missing.png");
    /** Pixels of the hero, 3 by 2. */
    private static final int[] HERO_PIXELS =
    {
        0xFF000001, 0xFF000002, 0xFF000003, 0xFF000004, 0xFF000005, 0xFF000006
    };
    /** Pixels of the coin, 2 by 2. */
    private static final int[] COIN_PIXELS =
    {
        0xFF000011, 0xFF000012, 0xFF000013, 0xFF000014
    };
    /** Pixels of the normals of the hero, 3 by 2. */
    private static final int[] NORMAL_PIXELS =
    {
        0xFF8080FF, 0xFF8081FF, 0xFF8082FF, 0xFF8083FF, 0xFF8084FF, 0xFF8085FF
    };
    /** Pixels of the pole, 1 by 3. */
    private static final int[] POLE_PIXELS =
    {
        0xFF000021, 0xFF000022, 0xFF000023
    };
    /** Width of the page of the three images. */
    private static final int PAGE_WIDTH = 12;
    /** Height of the page of the three images. */
    private static final int PAGE_HEIGHT = 5;
    /** Bytes of the page of the three images. */
    private static final long PAGE_BYTES = 4L * PAGE_WIDTH * PAGE_HEIGHT;

    /**
     * Returns a pixel of a texture.
     *
     * @param backend The backend.
     * @param texture The texture.
     * @param x The column.
     * @param y The row.
     * @return The pixel.
     */
    private static int pixel(RecordingBackend backend, int texture, int x, int y)
    {
        return backend.getPixels(texture)[y * backend.getTextureWidth(texture) + x];
    }

    /** Provider of the images. */
    private FakeResourceProvider provider;
    /** Texture store. */
    private RecordingBackend backend;
    /** Cache under test. */
    private ImageCache cache;

    /**
     * Creates the cache of each test over a provider holding the test images.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(HERO, PngWriter.rgba(3, 2, HERO_PIXELS).write());
        provider.put(COIN, PngWriter.rgba(2, 2, COIN_PIXELS).write());
        provider.put(POLE, PngWriter.rgba(1, 3, POLE_PIXELS).write());
        provider.put(NORMALS, PngWriter.rgba(3, 2, NORMAL_PIXELS).write());
        backend = new RecordingBackend();
        cache = new ImageCache(new Resources(provider), backend);
    }

    /**
     * The images share one page cut to its content, each at its place of the skyline, with its own size and pixels;
     * the page is counted once in the memory.
     */
    @Test
    void testPack()
    {
        final ImageAtlas atlas = cache.pack(List.of(HERO, COIN, POLE));
        final Image hero = atlas.get(HERO);
        final Image coin = atlas.get(COIN);
        final Image pole = atlas.get(POLE);
        final int texture = hero.getTexture();

        assertEquals(3, atlas.size());
        assertEquals(1, atlas.getPageCount());
        assertTrue(atlas.isPacked(HERO));
        assertTrue(atlas.has(COIN));
        assertFalse(atlas.has(MISSING));
        assertEquals(texture, coin.getTexture());
        assertEquals(texture, pole.getTexture());
        assertEquals(PAGE_WIDTH, backend.getTextureWidth(texture));
        assertEquals(PAGE_HEIGHT, backend.getTextureHeight(texture));
        assertEquals(1, pole.getTextureX());
        assertEquals(1, pole.getTextureY());
        assertEquals(4, hero.getTextureX());
        assertEquals(1, hero.getTextureY());
        assertEquals(9, coin.getTextureX());
        assertEquals(1, coin.getTextureY());
        assertEquals(3, hero.getWidth());
        assertEquals(2, hero.getHeight());
        assertEquals(HERO_PIXELS[5], hero.getPixel(2, 1));
        assertEquals(COIN_PIXELS[2], coin.getPixel(0, 1));
        assertArrayEquals(HERO_PIXELS, hero.copyToBuffer().copyPixels());
        assertArrayEquals(POLE_PIXELS, pole.copyToBuffer().copyPixels());
        assertEquals(HERO_PIXELS[4], pixel(backend, texture, 5, 2));
        assertEquals(PAGE_BYTES, cache.getUsedBytes());
        assertEquals(3, cache.size());
        assertThrows(IndexOutOfBoundsException.class, () -> hero.getPixel(3, 0));
    }

    /**
     * Each image is bordered by one pixel repeating its edges, corners included.
     */
    @Test
    void testBorders()
    {
        final Image hero = cache.pack(List.of(HERO, COIN, POLE)).get(HERO);
        final int texture = hero.getTexture();
        final int left = hero.getTextureX();
        final int top = hero.getTextureY();

        assertEquals(HERO_PIXELS[0], pixel(backend, texture, left - 1, top - 1));
        assertEquals(HERO_PIXELS[1], pixel(backend, texture, left + 1, top - 1));
        assertEquals(HERO_PIXELS[2], pixel(backend, texture, left + 3, top - 1));
        assertEquals(HERO_PIXELS[0], pixel(backend, texture, left - 1, top));
        assertEquals(HERO_PIXELS[5], pixel(backend, texture, left + 3, top + 1));
        assertEquals(HERO_PIXELS[3], pixel(backend, texture, left - 1, top + 2));
        assertEquals(HERO_PIXELS[4], pixel(backend, texture, left + 1, top + 2));
        assertEquals(HERO_PIXELS[5], pixel(backend, texture, left + 3, top + 2));
    }

    /**
     * Later acquisitions share the packed image; the page stays while one of its images is cached and leaves with the
     * last one.
     */
    @Test
    void testShared()
    {
        final ImageAtlas atlas = cache.pack(List.of(HERO, COIN));
        final int opened = provider.getOpened();
        final Image hero = cache.load(HERO);
        final int texture = hero.getTexture();
        final SheetGroup group = new SheetGroup(cache);
        final SpriteSheet sheet = group.add(COIN, COIN, new SheetGrid(1, 1));

        assertEquals(opened, provider.getOpened());
        assertEquals(atlas.get(HERO).getTextureX(), hero.getTextureX());
        assertEquals(texture, sheet.getImage().getTexture());
        assertEquals(atlas.get(COIN).getTextureX() + 1, sheet.getCellX(1));
        assertEquals(atlas.get(COIN).getTextureY() + 1, sheet.getCellY(3));

        atlas.release();
        group.release();

        assertTrue(backend.isAlive(texture));
        assertTrue(cache.has(HERO, ImageCache.DECODED));
        assertFalse(cache.has(COIN, ImageCache.DECODED));

        hero.release();

        assertFalse(backend.isAlive(texture));
        assertEquals(0L, cache.getUsedBytes());
        assertEquals(0, cache.size());
    }

    /**
     * An image cached before the pack is shared as it is, with its own texture, and is not read again.
     */
    @Test
    void testAlreadyCached()
    {
        final Image hero = cache.load(HERO);
        final int opened = provider.getOpened();
        final ImageAtlas atlas = cache.pack(List.of(HERO, COIN));

        assertEquals(opened + 1, provider.getOpened());
        assertFalse(atlas.isPacked(HERO));
        assertTrue(atlas.isPacked(COIN));
        assertEquals(hero.getTexture(), atlas.get(HERO).getTexture());
        assertEquals(0, atlas.get(HERO).getTextureX());
        assertEquals(1, atlas.getPageCount());
        assertEquals(24L + 4L * 4L * 4L, cache.getUsedBytes());
    }

    /**
     * An image larger than a page with its border keeps its own texture; a packed image is never at the origin.
     */
    @Test
    void testTooLarge()
    {
        final ImageAtlas atlas = cache.pack(List.of(HERO, COIN), 4);
        final Image hero = atlas.get(HERO);
        final Image coin = atlas.get(COIN);
        final int page = coin.getTexture();

        assertFalse(atlas.isPacked(HERO));
        assertTrue(atlas.isPacked(COIN));
        assertEquals(0, hero.getTextureX());
        assertEquals(0, hero.getTextureY());
        assertArrayEquals(HERO_PIXELS, backend.getPixels(hero.getTexture()));
        assertEquals(1, coin.getTextureX());
        assertEquals(4, backend.getTextureWidth(page));
        assertEquals(24L + 4L * 4L * 4L, cache.getUsedBytes());

        atlas.release();

        assertEquals(0L, cache.getUsedBytes());
        assertFalse(backend.isAlive(page));
    }

    /**
     * The same images in the same order give the same pages and places in another cache.
     */
    @Test
    void testDeterministic()
    {
        final RecordingBackend other = new RecordingBackend();
        final ImageCache second = new ImageCache(new Resources(provider), other);
        final List<ResourceKey> keys = List.of(COIN, POLE, HERO);
        final ImageAtlas first = cache.pack(keys, 6);
        final ImageAtlas again = second.pack(keys, 6);

        assertEquals(first.getPageCount(), again.getPageCount());
        for (int i = 0; i < keys.size(); i++)
        {
            final Image image = first.get(keys.get(i));
            final Image same = again.get(keys.get(i));
            assertEquals(image.getTextureX(), same.getTextureX());
            assertEquals(image.getTextureY(), same.getTextureY());
            assertArrayEquals(backend.getPixels(image.getTexture()), other.getPixels(same.getTexture()));
        }
    }

    /**
     * A missing resource fails the pack, which caches nothing and creates no texture.
     */
    @Test
    void testMissing()
    {
        final List<ResourceKey> keys = List.of(HERO, MISSING);

        assertThrows(ResourceException.class, () -> cache.pack(keys));
        assertEquals(0, cache.size());
        assertEquals(0L, cache.getUsedBytes());
        assertFalse(backend.isAlive(1));
    }

    /**
     * A pack exceeding the limit of the cache fails and caches nothing.
     */
    @Test
    void testLimit()
    {
        final ImageCache limited = new ImageCache(new Resources(provider), backend, PAGE_BYTES - 1L);
        final List<ResourceKey> keys = List.of(HERO, COIN, POLE);

        final IllegalStateException error = assertThrows(IllegalStateException.class, () -> limited.pack(keys));
        assertTrue(error.getMessage().contains(HERO.toString()), error.getMessage());
        assertEquals(0, limited.size());
        assertEquals(0L, limited.getUsedBytes());
        assertFalse(backend.isAlive(1));
    }

    /**
     * Releasing the atlas releases its images and its pages, once; a released atlas refuses its lookups.
     */
    @Test
    void testRelease()
    {
        final ImageAtlas atlas = cache.pack(List.of(HERO, COIN, POLE));
        final int texture = atlas.get(HERO).getTexture();

        atlas.release();
        atlas.release();

        assertTrue(atlas.isReleased());
        assertFalse(backend.isAlive(texture));
        assertEquals(0, cache.size());
        assertEquals(0L, cache.getUsedBytes());
        assertEquals(3, atlas.size());
        assertEquals(1, atlas.getPageCount());
        assertThrows(IllegalStateException.class, () -> atlas.get(HERO));
        assertThrows(IllegalStateException.class, () -> atlas.has(HERO));
        assertThrows(IllegalStateException.class, () -> atlas.isPacked(HERO));
    }

    /**
     * An empty list gives an empty atlas.
     */
    @Test
    void testEmpty()
    {
        final ImageAtlas atlas = cache.pack(List.of());

        assertEquals(0, atlas.size());
        assertEquals(0, atlas.getPageCount());
        assertEquals(0L, cache.getUsedBytes());
        atlas.release();
        assertTrue(atlas.isReleased());
    }

    /**
     * Wrong arguments and unknown keys are refused.
     */
    @Test
    void testRefusals()
    {
        final List<ResourceKey> withNull = Arrays.asList(HERO, null);
        final List<ResourceKey> twice = List.of(HERO, COIN, HERO);
        final List<ResourceKey> keys = List.of(HERO);

        assertThrows(IllegalArgumentException.class, () -> cache.pack(null));
        assertThrows(IllegalArgumentException.class, () -> cache.pack(withNull));
        assertThrows(IllegalArgumentException.class, () -> cache.pack(twice));
        assertThrows(IllegalArgumentException.class, () -> cache.pack(keys, 0));
        assertThrows(IllegalArgumentException.class, () -> cache.pack(keys, ImageAtlas.MAX_PAGE_SIZE + 1));
        assertEquals(0, cache.size());

        final ImageAtlas atlas = cache.pack(keys, ImageAtlas.MAX_PAGE_SIZE);

        assertThrows(IllegalStateException.class, () -> atlas.get(COIN));
        assertThrows(IllegalArgumentException.class, () -> atlas.get(null));
        assertThrows(IllegalArgumentException.class, () -> atlas.has(null));
    }

    /**
     * A packed image reloaded with the same size gets the new pixels in a new page texture, at its place, the other
     * images unchanged; another size is refused and changes nothing.
     */
    @Test
    void testReload()
    {
        final ImageAtlas atlas = cache.pack(List.of(HERO, COIN));
        final Image hero = atlas.get(HERO);
        final Image coin = atlas.get(COIN);
        final int previous = hero.getTexture();
        final int left = hero.getTextureX();
        final int[] reversed = new int[HERO_PIXELS.length];
        for (int i = 0; i < reversed.length; i++)
        {
            reversed[i] = HERO_PIXELS[HERO_PIXELS.length - 1 - i];
        }
        provider.put(HERO, PngWriter.rgba(3, 2, reversed).write());

        cache.reload(HERO);

        final int texture = hero.getTexture();
        assertNotEquals(previous, texture);
        assertFalse(backend.isAlive(previous));
        assertEquals(texture, coin.getTexture());
        assertEquals(left, hero.getTextureX());
        assertArrayEquals(reversed, hero.copyToBuffer().copyPixels());
        assertEquals(reversed[0], pixel(backend, texture, left - 1, hero.getTextureY() - 1));
        assertArrayEquals(COIN_PIXELS, coin.copyToBuffer().copyPixels());
        assertEquals(4L * backend.getTextureWidth(texture) * backend.getTextureHeight(texture), cache.getUsedBytes());

        provider.put(HERO, PngWriter.rgba(2, 2, COIN_PIXELS).write());

        assertThrows(IllegalStateException.class, () -> cache.reload(HERO));
        assertEquals(texture, hero.getTexture());
        assertArrayEquals(reversed, hero.copyToBuffer().copyPixels());
    }

    /**
     * A variant baked from a packed image has its own texture; preparing a packed image prepares its page.
     */
    @Test
    void testBakeAndPrepare()
    {
        final ImageAtlas atlas = cache.pack(List.of(HERO, COIN));
        final Image hero = atlas.get(HERO);
        final Image mask = cache.bake(hero, ColorTransform.NONE.withMask(0xFFFFFF, 1.0));

        assertEquals(0, mask.getTextureX());
        assertNotEquals(hero.getTexture(), mask.getTexture());
        assertEquals(0xFFFFFFFF, mask.getPixel(2, 1));
        assertEquals(3, backend.getTextureWidth(mask.getTexture()));

        hero.prepare();

        assertTrue(backend.isPrepared(hero.getTexture()));
    }

    /**
     * A packed image takes a normal map packed at the same place, and refuses one with its own texture.
     */
    @Test
    void testNormalMap()
    {
        final Image hero = cache.pack(List.of(HERO)).get(HERO);
        final Image normals = cache.pack(List.of(NORMALS)).get(NORMALS);
        final Image coin = cache.load(COIN);
        final Image alone = cache.add(NORMALS, "alone", normals.copyToBuffer());
        final Sprite sprite = new Sprite(hero);

        sprite.setNormalMap(normals);

        assertEquals(normals, sprite.getNormalMap());
        assertThrows(IllegalArgumentException.class, () -> sprite.setNormalMap(alone));
        assertThrows(IllegalArgumentException.class, () -> sprite.setNormalMap(coin));
        assertEquals(normals, sprite.getNormalMap());
    }

    /**
     * Packing on another thread than the owner of the cache is refused.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testThread() throws InterruptedException
    {
        final List<ResourceKey> keys = List.of(HERO);
        final AtomicReference<RuntimeException> error = new AtomicReference<>();
        assertEquals(0, cache.size());
        final Thread thread = new Thread(() ->
        {
            try
            {
                cache.pack(keys);
            }
            catch (final IllegalStateException exception)
            {
                error.set(exception);
            }
        });

        thread.start();
        thread.join();

        assertInstanceOf(IllegalStateException.class, error.get());
        assertEquals(0, cache.size());
    }
}
