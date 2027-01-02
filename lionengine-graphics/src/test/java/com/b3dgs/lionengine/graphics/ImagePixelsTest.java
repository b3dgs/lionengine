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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AsyncHandle;
import com.b3dgs.lionengine.FakeWorkerPool;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.render.PixelSource;
import com.b3dgs.lionengine.render.TextureSampling;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link ImageCache#setPixelsDropped(boolean)}: the pixels of the image files leave the memory at the upload
 * and are read again from their file, those made by code stay (ADR-0641, REQ-SPRITE-024); and of
 * {@link ImageCache#setSmooth(boolean)} (ADR-0643, REQ-SPRITE-025).
 */
final class ImagePixelsTest
{
    /** Key of the test image. */
    private static final ResourceKey HERO = new ResourceKey("hero.png");
    /** Key of a second image. */
    private static final ResourceKey TREE = new ResourceKey("tree.png");
    /** Key of a third image. */
    private static final ResourceKey OTHER = new ResourceKey("other.png");
    /** Key of an atlas file. */
    private static final ResourceKey ATLAS = new ResourceKey("atlas.json");
    /** Pixels of the test image, 3 by 2. */
    private static final int[] PIXELS =
    {
        0xFF102030, 0x80405060, 0x00708090, 0xFFFFFFFF, 0xFF000000, 0x40A0B0C0
    };
    /** Other pixels of the same size. */
    private static final int[] OTHERS =
    {
        0xFF000001, 0xFF000002, 0xFF000003, 0xFF000004, 0xFF000005, 0xFF000006
    };

    /** Files of the test. */
    private final FakeResourceProvider provider = new FakeResourceProvider(false);
    /** Store of the test. */
    private final CardTextures card = new CardTextures();
    /** Decoder that counts the images read. */
    private final CountingDecoder decoder = new CountingDecoder();
    /** Cache under test. */
    private final ImageCache cache = new ImageCache(new Resources(provider), card);

    /**
     * Puts the images.
     */
    @BeforeEach
    void prepare()
    {
        provider.put(HERO, PngWriter.rgba(3, 2, PIXELS).write());
        provider.put(TREE, PngWriter.rgba(3, 2, OTHERS).write());
        cache.setDecoder("png", decoder);
    }

    /**
     * By default the pixels of a file stay: the store has them, and reads nothing again.
     */
    @Test
    void testKeptByDefault()
    {
        final Image image = cache.load(HERO);

        assertTrue(card.sources.isEmpty());
        assertEquals(PIXELS[1], image.getPixel(1, 0));
        assertEquals(1, decoder.count);
    }

    /**
     * Once uploaded, the pixels are read again from the file at the next upload, and only then.
     */
    @Test
    void testDropped()
    {
        cache.setPixelsDropped(true);
        final Image image = cache.load(HERO);
        assertEquals(PIXELS[1], image.getPixel(1, 0));

        image.prepare();
        assertEquals(1, decoder.count);
        assertArrayEquals(PIXELS, card.uploaded.get(Integer.valueOf(image.getTexture())));
        assertEquals(24L, cache.getUsedBytes());

        card.uploaded.clear();
        image.prepare();
        assertEquals(2, decoder.count);
        assertArrayEquals(PIXELS, card.uploaded.get(Integer.valueOf(image.getTexture())));

        image.release();
        assertEquals(0L, cache.getUsedBytes());
        assertTrue(card.sources.isEmpty());
    }

    /**
     * A game that reads dropped pixels gets them from the file, read once until the next upload.
     */
    @Test
    void testReadAfterUpload()
    {
        cache.setPixelsDropped(true);
        final Image image = cache.load(HERO);
        image.prepare();

        for (int i = 0; i < PIXELS.length; i++)
        {
            assertEquals(PIXELS[i], image.getPixel(i % 3, i / 3));
        }
        assertArrayEquals(PIXELS, image.copyToBuffer().copyPixels());
        final Image gray = cache.bake(image, ColorTransform.NONE.withMask(0xFFFFFF, 1.0));
        assertEquals(0xFFFFFFFF, gray.getPixel(0, 0));
        assertEquals(2, decoder.count);

        image.prepare();
        assertEquals(2, decoder.count);
        assertEquals(PIXELS[0], image.getPixel(0, 0));
        assertEquals(3, decoder.count);
    }

    /**
     * An image loaded by a worker follows the choice too; an image made by code, a baked one and a packed page keep
     * their pixels.
     */
    @Test
    void testOrigins()
    {
        cache.setPixelsDropped(true);
        final FakeWorkerPool workers = new FakeWorkerPool(1);
        final InboxSpy inbox = new InboxSpy();
        final AsyncHandle<Image> handle = cache.loadAsync(HERO, workers, inbox);
        workers.runAll();
        inbox.deliverAll();
        final Image image = handle.get();
        assertEquals(1, card.sources.size());

        cache.add(HERO, "copy", image.copyToBuffer());
        cache.bake(image, ColorTransform.NONE.withMask(0, 1.0));
        cache.pack(List.of(TREE));
        assertEquals(1, card.sources.size());

        cache.setPixelsDropped(false);
        cache.load(new ResourceKey("hero.png"));
        cache.setPixelsDropped(true);
        assertEquals(1, card.sources.size());
    }

    /**
     * A reload reads the new file, and the image still drops its pixels.
     */
    @Test
    void testReload()
    {
        cache.setPixelsDropped(true);
        final Image image = cache.load(HERO);
        image.prepare();
        provider.put(HERO, PngWriter.rgba(2, 3, OTHERS).write());

        cache.reload(HERO);
        image.prepare();

        assertEquals(2, image.getWidth());
        assertEquals(1, card.sources.size());
        assertArrayEquals(OTHERS, card.uploaded.get(Integer.valueOf(image.getTexture())));
        assertEquals(OTHERS[2], image.getPixel(0, 1));
    }

    /**
     * A file that disappeared, or whose image has another size, is told with its key.
     */
    @Test
    void testFileChanged()
    {
        cache.setPixelsDropped(true);
        final Image image = cache.load(HERO);
        image.prepare();

        provider.put(HERO, PngWriter.rgba(2, 3, OTHERS).write());
        final ImageDecodingException changed = assertThrows(ImageDecodingException.class, image::prepare);
        assertTrue(changed.getMessage().startsWith("hero.png: size changed"), changed.getMessage());

        provider.put(HERO, PngWriter.rgba(3, 3, new int[9]).write());
        assertThrows(ImageDecodingException.class, image::copyToBuffer);

        provider.failOn(HERO);
        assertThrows(ResourceException.class, image::prepare);
    }

    /**
     * The page of an atlas file is read again from its own file; once an image of it is reloaded, no file holds the
     * page any more and it keeps its pixels.
     */
    @Test
    void testAtlasFile()
    {
        final AtlasBuilder builder = new AtlasBuilder(new Resources(provider),
                                                      new ImageCache(new Resources(provider), new RecordingBackend()),
                                                      ImageAtlas.DEFAULT_PAGE_SIZE);
        builder.addImage(HERO);
        builder.addImage(TREE);
        final BuiltAtlas built = builder.build(ATLAS);
        final PixelBuffer page = built.getPages().get(0);
        provider.put(ATLAS, built.toBytes());
        provider.put(built.getPageKeys().get(0),
                     PngWriter.rgba(page.getWidth(), page.getHeight(), page.copyPixels()).write());
        cache.setPixelsDropped(true);

        final ImageAtlas atlas = new AtlasLoader(new Resources(provider)).load(cache, ATLAS);
        final Image hero = atlas.get(HERO);
        hero.prepare();
        assertEquals(1, decoder.count);
        assertArrayEquals(PIXELS, hero.copyToBuffer().copyPixels());
        assertEquals(2, decoder.count);
        assertArrayEquals(OTHERS, atlas.get(TREE).copyToBuffer().copyPixels());
        assertEquals(2, decoder.count);

        hero.prepare();
        provider.put(HERO, PngWriter.rgba(3, 2, OTHERS).write());
        cache.reload(HERO);
        assertEquals(4, decoder.count);
        assertTrue(card.sources.isEmpty());
        assertArrayEquals(OTHERS, hero.copyToBuffer().copyPixels());
        assertEquals(4, decoder.count);
    }

    /**
     * A backend that draws from the pixels themselves shares the array of the cache, which is never read twice.
     */
    @Test
    void testBackendWithPixels()
    {
        final RecordingBackend backend = new RecordingBackend();
        final ImageCache images = new ImageCache(new Resources(provider), backend);
        images.setDecoder("png", decoder);
        images.setPixelsDropped(true);

        final Image image = images.load(HERO);
        image.prepare();

        assertArrayEquals(PIXELS, backend.getPixels(image.getTexture()));
        assertSame(decoder.last.array(), backend.getPixels(image.getTexture()));
        assertEquals(PIXELS[3], image.getPixel(0, 1));
        assertEquals(1, decoder.count);
    }

    /**
     * The images that enter the cache are sharp, or smooth when it asks so, and keep it once reloaded; those already
     * cached do not change.
     */
    @Test
    void testSmooth()
    {
        final RecordingBackend backend = new RecordingBackend();
        final ImageCache images = new ImageCache(new Resources(provider), backend);
        final Image hero = images.load(HERO);
        images.setSmooth(true);
        final Image again = images.load(HERO);
        final Image tree = images.load(TREE);
        images.setSmooth(false);
        final Image variant = images.add(TREE, "variant", tree.copyToBuffer());

        assertEquals(TextureSampling.SHARP, backend.getSampling(hero.getTexture()));
        assertEquals(hero.getTexture(), again.getTexture());
        assertEquals(TextureSampling.SMOOTH, backend.getSampling(tree.getTexture()));
        assertEquals(TextureSampling.SHARP, backend.getSampling(variant.getTexture()));

        images.reload(TREE);
        assertEquals(TextureSampling.SMOOTH, backend.getSampling(tree.getTexture()));
        images.setPixelsDropped(true);
        images.setSmooth(true);
        provider.put(OTHER, PngWriter.rgba(3, 2, OTHERS).write());
        assertEquals(TextureSampling.SMOOTH, backend.getSampling(images.load(OTHER).getTexture()));
    }

    /**
     * Store that uploads at each preparation, as in a new context each time, and drops the pixels then.
     */
    private static final class CardTextures implements TextureStore
    {
        /** Sources by handle. */
        private final Map<Integer, PixelSource> sources = new HashMap<>();
        /** Pixels uploaded by handle. */
        private final Map<Integer, int[]> uploaded = new HashMap<>();
        /** Last handle. */
        private int last;

        @Override
        public int create(int width, int height, int[] argb)
        {
            last++;
            return last;
        }

        @Override
        public int createFrom(int width, int height, PixelSource source)
        {
            last++;
            sources.put(Integer.valueOf(last), source);
            return last;
        }

        @Override
        public void prepare(int texture)
        {
            final PixelSource source = sources.get(Integer.valueOf(texture));
            if (source != null)
            {
                uploaded.put(Integer.valueOf(texture), source.getPixels().clone());
                source.dropPixels();
            }
        }

        @Override
        public void release(int texture)
        {
            sources.remove(Integer.valueOf(texture));
        }
    }

    /**
     * Decoder that counts the images it decodes and keeps the last one.
     */
    private static final class CountingDecoder implements ImageDecoder
    {
        /** The decoder. */
        private final ImageDecoder png = new PngDecoder();
        /** Number of images. */
        private int count;
        /** Last image. */
        private PixelBuffer last;

        @Override
        public PixelBuffer decode(InputStream input) throws IOException
        {
            count++;
            last = png.decode(input);
            return last;
        }
    }
}
