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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordedIndexMap;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test {@link ImageCache#bakeIndexMap(Image, RasterPalette)} and {@link IndexMap}: the slots, the sharing, the
 * memory, the release, the refusals, the packed images and the development reload (ADR-0245, ADR-0249,
 * REQ-RASTER-004).
 */
final class IndexMapTest
{
    /** Key of the hero image: 4 by 2 pixels, source colors, other colors, translucent and transparent pixels. */
    private static final ResourceKey HERO = new ResourceKey("sprites/hero.png");
    /** Key of another image of 4 by 2 pixels. */
    private static final ResourceKey COIN = new ResourceKey("sprites/coin.png");
    /** Key of a third image, 1 by 3 pixels, for the atlas. */
    private static final ResourceKey POLE = new ResourceKey("sprites/pole.png");
    /** Width of the hero. */
    private static final int WIDTH = 4;
    /** Height of the hero. */
    private static final int HEIGHT = 2;
    /** Bytes of the index map of the hero: one per pixel. */
    private static final long MAP_BYTES = (long) WIDTH * HEIGHT;
    /** Bytes of the hero image: four per pixel. */
    private static final long IMAGE_BYTES = MAP_BYTES * 4L;
    /** Source red, green and blue, opaque. */
    private static final int[] SOURCES =
    {
        0xFFFF0000, 0xFF00FF00, 0xFF0000FF
    };
    /** Pixels of the hero: slots 1, 2, 0 (other), 1 (translucent) then 0 (transparent), 3, 0, 3 (translucent). */
    private static final int[] HERO_PIXELS =
    {
        0xFFFF0000, 0xFF00FF00, 0xFF123456, 0x80FF0000, 0x00FF0000, 0xFF0000FF, 0x00000000, 0x400000FF
    };
    /** Pixels of the coin: slots 2, 2, 2, 2, 1, 1, 1, 1. */
    private static final int[] COIN_PIXELS =
    {
        0xFF00FF00, 0xFF00FF00, 0xFF00FF00, 0xFF00FF00, 0xFFFF0000, 0xFFFF0000, 0xFFFF0000, 0xFFFF0000
    };
    /** Pixels of the pole: 1 by 3. */
    private static final int[] POLE_PIXELS =
    {
        0xFFFF0000, 0xFF00FF00, 0xFF0000FF
    };
    /** Pixels of the hero after a development reload: 1 by 1 blue. */
    private static final int[] RELOADED_PIXELS =
    {
        0xFF0000FF
    };
    /** Key of the image edited in the cache: 4 by 2 pixels. */
    private static final String EDITED = "edit";
    /** Number of source colors of the wide palette, above the largest signed byte. */
    private static final int WIDE_COLORS = 200;
    /** The hit flash: a white silhouette. */
    private static final ColorTransform FLASH = ColorTransform.NONE.withMask(0xFFFFFF, 1.0);

    /**
     * Creates a palette of the source colors with the given rows.
     *
     * @param sources The source colors, opaque.
     * @param rows The colors of the replacement rows, as many per row as sources.
     * @return The palette.
     */
    private static RasterPalette palette(int[] sources, int... rows)
    {
        final PixelBuffer pixels = new PixelBuffer(sources.length, 1 + rows.length / sources.length);
        final int[] argb = new int[sources.length + rows.length];
        System.arraycopy(sources, 0, argb, 0, sources.length);
        System.arraycopy(rows, 0, argb, sources.length, rows.length);
        pixels.setPixels(argb);
        return RasterPalette.of(pixels);
    }

    /**
     * Creates a buffer of 4 by 2 pixels.
     *
     * @param pixels The pixels.
     * @return The buffer.
     */
    private static PixelBuffer buffer(int[] pixels)
    {
        final PixelBuffer buffer = new PixelBuffer(WIDTH, HEIGHT);
        buffer.setPixels(pixels);
        return buffer;
    }

    /**
     * A store that holds no raster resource: only the abstract methods of the texture store, the defaults refusing.
     */
    private static final class PlainStore implements TextureStore
    {
        /** Last handle created. */
        private int last;

        /**
         * Creates the store.
         */
        PlainStore()
        {
            super();
        }

        @Override
        public int create(int width, int height, int[] argb)
        {
            last++;
            return last;
        }

        @Override
        public void prepare(int texture)
        {
            // Nothing to prepare.
        }

        @Override
        public void release(int texture)
        {
            // Nothing to release.
        }
    }

    /** The provider of the images. */
    private FakeResourceProvider provider;
    /** The render backend, whose texture store holds the index maps. */
    private RecordingBackend backend;
    /** The image cache. */
    private ImageCache cache;
    /** The palette of the tests: red, green and blue, one replacement row. */
    private RasterPalette palette;
    /** The hero image. */
    private Image hero;

    /**
     * Creates the cache, the palette and the hero image of each test.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(HERO, PngWriter.rgba(WIDTH, HEIGHT, HERO_PIXELS.clone()).write());
        provider.put(COIN, PngWriter.rgba(WIDTH, HEIGHT, COIN_PIXELS.clone()).write());
        provider.put(POLE, PngWriter.rgba(1, 3, POLE_PIXELS.clone()).write());
        backend = new RecordingBackend();
        cache = new ImageCache(new Resources(provider), backend);
        palette = palette(SOURCES, 0xFF111111, 0xFF222222, 0xFF333333);
        hero = cache.load(HERO);
    }

    /**
     * The index map has the size, the place and the colors of its image, the slots the palette gives to its pixels
     * (a translucent pixel of a source color keeps its slot, a transparent one has none), and the store holds the same.
     */
    @Test
    void testBake()
    {
        final IndexMap map = cache.bakeIndexMap(hero, palette);

        assertEquals(WIDTH, map.getWidth());
        assertEquals(HEIGHT, map.getHeight());
        assertEquals(hero.getTextureX(), map.getTextureX());
        assertEquals(hero.getTextureY(), map.getTextureY());
        assertEquals(palette.getColorCount(), map.getColorCount());
        assertFalse(map.isReleased());
        final byte[] stored = backend.getSlots(map.getHandle());
        for (int y = 0; y < HEIGHT; y++)
        {
            for (int x = 0; x < WIDTH; x++)
            {
                final int expected = palette.getSlot(hero.getPixel(x, y));
                assertEquals(expected, map.getSlot(x, y));
                assertEquals(expected, stored[y * WIDTH + x] & 0xFF);
            }
        }
    }

    /**
     * The slots of the sample are those its comments state, whatever the palette API says.
     */
    @Test
    void testSlotsOfTheSample()
    {
        final IndexMap map = cache.bakeIndexMap(hero, palette);

        assertEquals(1, map.getSlot(0, 0));
        assertEquals(2, map.getSlot(1, 0));
        assertEquals(0, map.getSlot(2, 0));
        assertEquals(1, map.getSlot(3, 0));
        assertEquals(0, map.getSlot(0, 1));
        assertEquals(3, map.getSlot(1, 1));
        assertEquals(0, map.getSlot(2, 1));
        assertEquals(3, map.getSlot(3, 1));
    }

    /**
     * The store holds an index map at the place and size of the image, with the colors of the palette.
     */
    @Test
    void testStore()
    {
        final IndexMap map = cache.bakeIndexMap(hero, palette);

        final RecordedIndexMap recorded = backend.getIndexMap(map.getHandle());

        assertEquals(new RecordedIndexMap(0, 0, WIDTH, HEIGHT, palette.getColorCount()), recorded);
        assertNotEquals(hero.getTexture(), map.getHandle());
    }

    /**
     * Two bakes of the same image for the same palette, or for another palette of the same source colors, share one
     * resource created once.
     */
    @Test
    void testShared()
    {
        final long before = cache.getUsedBytes();
        final RasterPalette other = palette(SOURCES, 0xFFAAAAAA, 0xFFBBBBBB, 0xFFCCCCCC);

        final IndexMap first = cache.bakeIndexMap(hero, palette);
        final long once = cache.getUsedBytes();
        final IndexMap second = cache.bakeIndexMap(hero, palette);
        final IndexMap third = cache.bakeIndexMap(hero, other);

        assertEquals(before + MAP_BYTES, once);
        assertEquals(once, cache.getUsedBytes());
        assertNotSame(first, second);
        assertNotSame(first, third);
        assertEquals(first.getHandle(), second.getHandle());
        assertEquals(first.getHandle(), third.getHandle());
    }

    /**
     * A palette of other source colors, another image and a baked variant of the image give other index maps.
     */
    @Test
    void testDistinct()
    {
        final RasterPalette fewer = palette(new int[]
        {
            0xFFFF0000, 0xFF00FF00
        }, 0xFF111111, 0xFF222222);
        final Image coin = cache.load(COIN);
        final Image flash = cache.bake(hero, FLASH);

        final IndexMap map = cache.bakeIndexMap(hero, palette);
        final IndexMap otherColors = cache.bakeIndexMap(hero, fewer);
        final IndexMap otherImage = cache.bakeIndexMap(coin, palette);
        final IndexMap variant = cache.bakeIndexMap(flash, palette);

        assertNotEquals(map.getHandle(), otherColors.getHandle());
        assertNotEquals(map.getHandle(), otherImage.getHandle());
        assertNotEquals(map.getHandle(), variant.getHandle());
        assertNotEquals(otherColors.getHandle(), otherImage.getHandle());
        assertNotEquals(otherImage.getHandle(), variant.getHandle());
        assertEquals(fewer.getColorCount(), otherColors.getColorCount());
        assertEquals(2, otherImage.getSlot(0, 0));
        assertEquals(1, otherImage.getSlot(0, 1));
        assertEquals(0, variant.getSlot(0, 0));
    }

    /**
     * An index map counts one byte per pixel, at the first bake only, and gives it back with the last release; the
     * image keeps its own bytes.
     */
    @Test
    void testMemory()
    {
        assertEquals(IMAGE_BYTES, cache.getUsedBytes());

        final IndexMap first = cache.bakeIndexMap(hero, palette);
        final IndexMap second = cache.bakeIndexMap(hero, palette);

        assertEquals(IMAGE_BYTES + MAP_BYTES, cache.getUsedBytes());
        first.release();
        assertEquals(IMAGE_BYTES + MAP_BYTES, cache.getUsedBytes());
        second.release();
        assertEquals(IMAGE_BYTES, cache.getUsedBytes());
    }

    /**
     * An index map that would exceed the limit of the cache is refused, nothing is cached and nothing is created in
     * the store.
     */
    @Test
    void testLimit()
    {
        final RecordingBackend store = new RecordingBackend();
        final ImageCache limited = new ImageCache(new Resources(provider), store, IMAGE_BYTES + MAP_BYTES - 1L);
        final Image image = limited.load(HERO);
        final int next = image.getTexture() + 1;

        assertThrows(IllegalStateException.class, () -> limited.bakeIndexMap(image, palette));

        assertEquals(IMAGE_BYTES, limited.getUsedBytes());
        assertEquals(1, limited.size());
        assertNull(store.getIndexMap(next));
        assertFalse(store.isAlive(next));
    }

    /**
     * Releasing one of two handles keeps the resource alive for the other; the last release releases the resource of
     * the store and a new bake creates a new one; the image is untouched.
     */
    @Test
    void testRelease()
    {
        final IndexMap first = cache.bakeIndexMap(hero, palette);
        final IndexMap second = cache.bakeIndexMap(hero, palette);
        final int handle = first.getHandle();
        final int texture = hero.getTexture();

        first.release();

        assertTrue(first.isReleased());
        assertFalse(second.isReleased());
        assertEquals(handle, second.getHandle());
        assertEquals(WIDTH, second.getWidth());
        assertEquals(0, backend.getIndexMap(handle).x());
        second.release();
        assertNull(backend.getIndexMap(handle));
        assertNull(backend.getSlots(handle));
        assertFalse(backend.isAlive(handle));
        assertFalse(hero.isReleased());
        assertTrue(backend.isAlive(texture));
        assertEquals(texture, hero.getTexture());
        final IndexMap again = cache.bakeIndexMap(hero, palette);
        assertNotEquals(handle, again.getHandle());
        assertEquals(palette.getColorCount(), backend.getIndexMap(again.getHandle()).colors());
        assertNull(backend.getIndexMap(handle));
    }

    /**
     * Releasing is idempotent, and every getter of a released handle throws.
     */
    @Test
    void testReleased()
    {
        final IndexMap map = cache.bakeIndexMap(hero, palette);
        final IndexMap other = cache.bakeIndexMap(hero, palette);

        map.release();
        map.release();

        assertTrue(map.isReleased());
        assertFalse(other.isReleased());
        assertEquals(WIDTH, other.getWidth());
        assertThrows(IllegalStateException.class, map::getHandle);
        assertThrows(IllegalStateException.class, map::getColorCount);
        assertThrows(IllegalStateException.class, map::getWidth);
        assertThrows(IllegalStateException.class, map::getHeight);
        assertThrows(IllegalStateException.class, map::getTextureX);
        assertThrows(IllegalStateException.class, map::getTextureY);
        assertThrows(IllegalStateException.class, () -> map.getSlot(0, 0));
    }

    /**
     * A {@code null} image or palette, an image of another cache and a released image are refused.
     */
    @Test
    void testInvalid()
    {
        final Image other = new ImageCache(new Resources(provider), backend).load(HERO);
        final Image released = cache.load(HERO);
        released.release();

        assertThrows(IllegalArgumentException.class, () -> cache.bakeIndexMap(null, palette));
        assertThrows(IllegalArgumentException.class, () -> cache.bakeIndexMap(hero, null));
        assertThrows(IllegalArgumentException.class, () -> cache.bakeIndexMap(other, palette));
        assertThrows(IllegalStateException.class, () -> cache.bakeIndexMap(released, palette));
        assertEquals(IMAGE_BYTES, cache.getUsedBytes());
    }

    /**
     * A pixel outside the image is refused on each of the four sides.
     */
    @Test
    void testSlotOutside()
    {
        final IndexMap map = cache.bakeIndexMap(hero, palette);

        assertThrows(IndexOutOfBoundsException.class, () -> map.getSlot(-1, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> map.getSlot(WIDTH, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> map.getSlot(0, -1));
        assertThrows(IndexOutOfBoundsException.class, () -> map.getSlot(0, HEIGHT));
    }

    /**
     * A bake on another thread than the owner of the cache is refused and nothing is cached (ADR-0055).
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testBakeOtherThread() throws InterruptedException
    {
        final IllegalStateException[] failure = new IllegalStateException[1];
        final Thread thread = new Thread(() ->
        {
            try
            {
                cache.bakeIndexMap(hero, palette);
            }
            catch (final IllegalStateException exception)
            {
                failure[0] = exception;
            }
        }, "worker");

        thread.start();
        thread.join();

        assertInstanceOf(IllegalStateException.class, failure[0]);
        assertEquals(IMAGE_BYTES, cache.getUsedBytes());
    }

    /**
     * A release on another thread than the owner of the cache is refused and the handle stays acquired.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testReleaseOtherThread() throws InterruptedException
    {
        final IndexMap map = cache.bakeIndexMap(hero, palette);
        final int handle = map.getHandle();
        final IllegalStateException[] failure = new IllegalStateException[1];
        final Thread thread = new Thread(() ->
        {
            try
            {
                map.release();
            }
            catch (final IllegalStateException exception)
            {
                failure[0] = exception;
            }
        }, "worker");

        thread.start();
        thread.join();

        assertInstanceOf(IllegalStateException.class, failure[0]);
        assertFalse(map.isReleased());
        assertEquals(handle, map.getHandle());
        assertEquals(IMAGE_BYTES + MAP_BYTES, cache.getUsedBytes());
        assertEquals(WIDTH, backend.getIndexMap(handle).width());
    }

    /**
     * The index map of a packed image lies at the place of the image in its page, with its size.
     */
    @Test
    void testPacked()
    {
        final ImageAtlas atlas = cache.pack(List.of(HERO, COIN, POLE));
        boolean shifted = false;

        for (final ResourceKey key : List.of(HERO, COIN, POLE))
        {
            final Image image = atlas.get(key);
            final IndexMap map = cache.bakeIndexMap(image, palette);
            final RecordedIndexMap recorded = backend.getIndexMap(map.getHandle());

            assertEquals(image.getTextureX(), recorded.x());
            assertEquals(image.getTextureY(), recorded.y());
            assertEquals(image.getWidth(), recorded.width());
            assertEquals(image.getHeight(), recorded.height());
            assertEquals(image.getTextureX(), map.getTextureX());
            assertEquals(image.getTextureY(), map.getTextureY());
            assertEquals(palette.getSlot(image.getPixel(0, 0)), map.getSlot(0, 0));
            shifted |= image.getTextureX() != 0 || image.getTextureY() != 0;
        }
        assertTrue(shifted);
    }

    /**
     * A development reload of the image leaves the baked index map unchanged.
     */
    @Test
    void testReload()
    {
        final IndexMap map = cache.bakeIndexMap(hero, palette);
        final int handle = map.getHandle();
        final byte[] slots = backend.getSlots(handle).clone();

        provider.put(HERO, PngWriter.rgba(1, 1, RELOADED_PIXELS.clone()).write());
        cache.reload(HERO);

        assertEquals(1, hero.getWidth());
        assertEquals(handle, map.getHandle());
        assertEquals(WIDTH, map.getWidth());
        assertEquals(HEIGHT, map.getHeight());
        assertEquals(1, map.getSlot(0, 0));
        assertEquals(3, map.getSlot(1, 1));
        assertEquals(WIDTH * HEIGHT, backend.getSlots(handle).length);
        for (int i = 0; i < slots.length; i++)
        {
            assertEquals(slots[i], backend.getSlots(handle)[i]);
        }
    }

    /**
     * Releasing a handle twice releases it once: with two handles, the resource of the store stays alive, the other
     * handle answers and the memory still counts the index map; the release of the other handle frees it.
     */
    @Test
    void testReleaseTwiceKeepsTheOtherHandle()
    {
        final IndexMap first = cache.bakeIndexMap(hero, palette);
        final IndexMap second = cache.bakeIndexMap(hero, palette);
        final int handle = first.getHandle();

        first.release();
        first.release();

        assertNotNull(backend.getIndexMap(handle));
        assertEquals(handle, second.getHandle());
        assertEquals(IMAGE_BYTES + MAP_BYTES, cache.getUsedBytes());
        second.release();
        assertNull(backend.getIndexMap(handle));
        assertEquals(IMAGE_BYTES, cache.getUsedBytes());
    }

    /**
     * A pixel outside the image throws exactly an {@link IndexOutOfBoundsException}, on each side, and the corner
     * pixels answer.
     */
    @Test
    void testSlotOutsideIsExactlyIndexOutOfBounds()
    {
        final IndexMap map = cache.bakeIndexMap(hero, palette);

        assertEquals(IndexOutOfBoundsException.class,
                     assertThrows(IndexOutOfBoundsException.class, () -> map.getSlot(-1, 1)).getClass());
        assertEquals(IndexOutOfBoundsException.class,
                     assertThrows(IndexOutOfBoundsException.class, () -> map.getSlot(WIDTH, 1)).getClass());
        assertEquals(IndexOutOfBoundsException.class,
                     assertThrows(IndexOutOfBoundsException.class, () -> map.getSlot(1, -1)).getClass());
        assertEquals(IndexOutOfBoundsException.class,
                     assertThrows(IndexOutOfBoundsException.class, () -> map.getSlot(1, HEIGHT)).getClass());
        assertEquals(palette.getSlot(hero.getPixel(0, 0)), map.getSlot(0, 0));
        assertEquals(palette.getSlot(hero.getPixel(WIDTH - 1, HEIGHT - 1)), map.getSlot(WIDTH - 1, HEIGHT - 1));
    }

    /**
     * A slot above 127 is read as an unsigned value.
     */
    @Test
    void testSlotAbove127()
    {
        final int[] sources = new int[WIDE_COLORS];
        final int[] rows = new int[WIDE_COLORS];
        for (int i = 0; i < WIDE_COLORS; i++)
        {
            sources[i] = 0xFF000000 | (i + 1) * 0x010203;
            rows[i] = 0xFF808080;
        }
        final RasterPalette wide = palette(sources, rows);
        final int[] pixels = new int[WIDTH * HEIGHT];
        Arrays.fill(pixels, sources[WIDE_COLORS - 1]);
        final Image last = cache.add(COIN, EDITED, buffer(pixels));

        final IndexMap map = cache.bakeIndexMap(last, wide);

        assertEquals(WIDE_COLORS, map.getSlot(0, 0));
        assertEquals(WIDE_COLORS, map.getSlot(WIDTH - 1, HEIGHT - 1));
        assertEquals(WIDE_COLORS, backend.getSlots(map.getHandle())[0] & 0xFF);
    }

    /**
     * A bake that exactly fits the limit of the cache is accepted and counted.
     */
    @Test
    void testLimitExactFit()
    {
        final RecordingBackend store = new RecordingBackend();
        final ImageCache limited = new ImageCache(new Resources(provider), store, IMAGE_BYTES + MAP_BYTES);
        final Image image = limited.load(HERO);

        final IndexMap map = limited.bakeIndexMap(image, palette);

        assertEquals(IMAGE_BYTES + MAP_BYTES, limited.getUsedBytes());
        assertNotNull(store.getIndexMap(map.getHandle()));
        assertEquals(WIDTH, map.getWidth());
    }

    /**
     * A store without raster resources refuses the bake, the memory is unchanged and the cache still loads images.
     */
    @Test
    void testStoreWithoutRaster()
    {
        final ImageCache plain = new ImageCache(new Resources(provider), new PlainStore());
        final Image image = plain.load(HERO);

        assertThrows(UnsupportedOperationException.class, () -> plain.bakeIndexMap(image, palette));

        assertEquals(IMAGE_BYTES, plain.getUsedBytes());
        assertEquals(WIDTH, plain.load(COIN).getWidth());
        assertEquals(IMAGE_BYTES + IMAGE_BYTES, plain.getUsedBytes());
        assertEquals(2, plain.size());
    }

    /**
     * A released image handle is refused even when its index map is cached; another handle of the image still bakes
     * and shares the cached index map.
     */
    @Test
    void testReleasedImageWithCachedIndexMap()
    {
        final Image second = cache.load(HERO);
        final IndexMap first = cache.bakeIndexMap(hero, palette);
        hero.release();

        final IllegalStateException failure = assertThrows(IllegalStateException.class,
                                                           () -> cache.bakeIndexMap(hero, palette));
        final IndexMap shared = cache.bakeIndexMap(second, palette);

        assertTrue(failure.getMessage().startsWith("Image released: "));
        assertEquals(first.getHandle(), shared.getHandle());
        assertEquals(IMAGE_BYTES + MAP_BYTES, cache.getUsedBytes());
    }

    /**
     * An index map computed from an image that left the cache is not served for the image added again under the same
     * key, whose pixels are others: the old handle keeps its slots, the memory counts both until each is released, and
     * releasing the old one never removes the new one.
     */
    @Test
    void testImageAddedAgainGivesAnotherIndexMap()
    {
        final Image old = cache.add(HERO, EDITED, buffer(HERO_PIXELS));
        final IndexMap oldMap = cache.bakeIndexMap(old, palette);
        old.release();
        final Image added = cache.add(HERO, EDITED, buffer(COIN_PIXELS));

        final IndexMap newMap = cache.bakeIndexMap(added, palette);

        assertNotEquals(oldMap.getHandle(), newMap.getHandle());
        assertNotNull(backend.getIndexMap(oldMap.getHandle()));
        assertNotNull(backend.getIndexMap(newMap.getHandle()));
        assertEquals(IMAGE_BYTES + IMAGE_BYTES + 2L * MAP_BYTES, cache.getUsedBytes());
        for (int y = 0; y < HEIGHT; y++)
        {
            for (int x = 0; x < WIDTH; x++)
            {
                assertEquals(palette.getSlot(COIN_PIXELS[y * WIDTH + x]), newMap.getSlot(x, y));
                assertEquals(palette.getSlot(HERO_PIXELS[y * WIDTH + x]), oldMap.getSlot(x, y));
            }
        }
        oldMap.release();
        assertEquals(IMAGE_BYTES + IMAGE_BYTES + MAP_BYTES, cache.getUsedBytes());
        assertNotNull(backend.getIndexMap(newMap.getHandle()));
        final IndexMap again = cache.bakeIndexMap(added, palette);
        assertEquals(newMap.getHandle(), again.getHandle());
        assertEquals(IMAGE_BYTES + IMAGE_BYTES + MAP_BYTES, cache.getUsedBytes());
    }

    /**
     * The release of the old index map after the new one was released and baked again never removes the newest.
     */
    @Test
    void testOldIndexMapReleasedLast()
    {
        final Image old = cache.add(HERO, EDITED, buffer(HERO_PIXELS));
        final IndexMap oldMap = cache.bakeIndexMap(old, palette);
        final int oldHandle = oldMap.getHandle();
        old.release();
        final Image added = cache.add(HERO, EDITED, buffer(COIN_PIXELS));
        final IndexMap newMap = cache.bakeIndexMap(added, palette);
        newMap.release();

        final IndexMap third = cache.bakeIndexMap(added, palette);
        oldMap.release();
        final IndexMap again = cache.bakeIndexMap(added, palette);

        assertNotEquals(oldHandle, third.getHandle());
        assertEquals(third.getHandle(), again.getHandle());
        assertNotNull(backend.getIndexMap(third.getHandle()));
        assertEquals(palette.getSlot(COIN_PIXELS[0]), third.getSlot(0, 0));
        assertEquals(IMAGE_BYTES + IMAGE_BYTES + MAP_BYTES, cache.getUsedBytes());
    }

    /**
     * An image baked unpacked, released, then packed at a non-zero place gets a new index map at its new place, which
     * a sprite of the packed image accepts.
     */
    @Test
    void testImagePackedAfterBake()
    {
        final IndexMap unpacked = cache.bakeIndexMap(hero, palette);
        hero.release();
        final ImageAtlas atlas = cache.pack(List.of(HERO, COIN, POLE));
        final Image packed = atlas.get(HERO);
        assertTrue(packed.getTextureX() != 0 || packed.getTextureY() != 0);

        final IndexMap map = cache.bakeIndexMap(packed, palette);

        assertNotEquals(unpacked.getHandle(), map.getHandle());
        assertEquals(packed.getTextureX(), map.getTextureX());
        assertEquals(packed.getTextureY(), map.getTextureY());
        assertEquals(packed.getTextureX(), backend.getIndexMap(map.getHandle()).x());
        assertEquals(packed.getTextureY(), backend.getIndexMap(map.getHandle()).y());
        assertEquals(0, unpacked.getTextureX());
        final Sprite sprite = new Sprite(packed);
        sprite.setRaster(map, new LinePalette(backend, palette, HEIGHT));
        assertSame(map, sprite.getIndexMap());
    }

    /**
     * A development reload of the image computes a new index map for the next bake, while the first handle keeps the
     * old slots.
     */
    @Test
    void testReloadThenBakeAgain()
    {
        final IndexMap first = cache.bakeIndexMap(hero, palette);
        final byte[] slots = backend.getSlots(first.getHandle()).clone();
        provider.put(HERO, PngWriter.rgba(WIDTH, HEIGHT, COIN_PIXELS.clone()).write());
        cache.reload(HERO);

        final IndexMap second = cache.bakeIndexMap(hero, palette);

        assertNotEquals(first.getHandle(), second.getHandle());
        for (int y = 0; y < HEIGHT; y++)
        {
            for (int x = 0; x < WIDTH; x++)
            {
                assertEquals(palette.getSlot(COIN_PIXELS[y * WIDTH + x]), second.getSlot(x, y));
                assertEquals(slots[y * WIDTH + x] & 0xFF, first.getSlot(x, y));
            }
        }
        assertEquals(IMAGE_BYTES + 2L * MAP_BYTES, cache.getUsedBytes());
    }
}
