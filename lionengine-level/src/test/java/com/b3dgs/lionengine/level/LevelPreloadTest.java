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
package com.b3dgs.lionengine.level;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AsyncState;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.FakeWorkerPool;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests {@link LevelPreload}: the states of a preload (pending, ready, failed on a refused
 * level, on a missing image and on a broken image, cancelled), its progress, at most one new image in the cache per
 * step, the sheets the group holds already, and the same errors as the reading at once (REQ-SCENE-009, ADR-0443).
 */
final class LevelPreloadTest
{
    /** The key of the level file. */
    private static final ResourceKey LEVEL = new ResourceKey("levels/next.json");
    /** The side of a tile, in pixels. */
    private static final int CELL = 16;

    /**
     * Returns the bytes of a PNG image of two tiles.
     *
     * @return The bytes.
     */
    private static byte[] png()
    {
        return PngWriter.rgba(CELL * 2, CELL, new int[CELL * 2 * CELL]).write();
    }

    /** The provider of the files. */
    private FakeResourceProvider provider;
    /** The resources. */
    private Resources resources;
    /** The image cache. */
    private ImageCache cache;
    /** The sheet group. */
    private SheetGroup group;
    /** The workers, one that runs when told. */
    private FakeWorkerPool workers;
    /** The inbox of the loop. */
    private InboxSpy inbox;

    /**
     * Creates the test.
     */
    LevelPreloadTest()
    {
        super();
    }

    /**
     * Prepares the files of a level over two tilesets of two tiles, the cache, the group, the workers and the inbox.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(LEVEL, LevelTilesetsTest.TWO_TILESETS.getBytes(StandardCharsets.UTF_8));
        provider.put(LevelTilesetsTest.TILESET, LevelTilesetsTest.tileset(CELL, CELL, 2));
        provider.put(LevelTilesetsTest.IMAGE, png());
        provider.put(LevelTilesetsTest.OTHER,
                     LevelTilesetsTest.tileset(LevelTilesetsTest.OTHER_IMAGE, CELL, CELL, 2));
        provider.put(LevelTilesetsTest.OTHER_IMAGE, png());
        resources = new Resources(provider);
        cache = new ImageCache(resources, new RecordingBackend());
        group = new SheetGroup(cache);
        workers = new FakeWorkerPool(1);
        inbox = new InboxSpy();
    }

    /**
     * Releases the group.
     */
    @AfterEach
    void release()
    {
        group.release();
    }

    /**
     * Starts the preload of the level of the tests.
     *
     * @return The preload.
     */
    private LevelPreload start()
    {
        return LevelPreload.start(new LevelLoader(resources), LEVEL, cache, group, workers, inbox);
    }

    /**
     * Runs one step of the loop: the workers finish, the inbox is delivered, the preload is updated.
     *
     * @param preload The preload.
     */
    private void step(LevelPreload preload)
    {
        workers.runAll();
        inbox.deliverAll();
        preload.update();
    }

    /**
     * Steps until the preload leaves its pending state, checking that no step adds two images to the cache.
     *
     * @param preload The preload.
     * @return The number of steps.
     */
    private int steps(LevelPreload preload)
    {
        int steps = 0;
        double progress = 0.0;
        while (preload.getState() == AsyncState.PENDING && steps < 20)
        {
            final int before = cache.size();
            step(preload);
            steps++;
            assertTrue(cache.size() - before <= 1, "Images added in step " + steps);
            assertTrue(preload.getProgress() >= progress, "Progress back at step " + steps);
            progress = preload.getProgress();
        }
        return steps;
    }

    /**
     * The preload reads the level on a worker, makes the two sheets one image per step, then the two maps one per step,
     * and is ready with the level and its maps, as {@link LevelMaps#create} makes them.
     */
    @Test
    void testReady()
    {
        final LevelPreload preload = start();

        assertEquals(AsyncState.PENDING, preload.getState());
        assertEquals(0.0, preload.getProgress());
        preload.update();
        assertEquals(AsyncState.PENDING, preload.getState());
        assertEquals(1, workers.getPendingCount());
        assertEquals(0, cache.size());

        final int steps = steps(preload);

        assertEquals(AsyncState.READY, preload.getState());
        assertEquals(1.0, preload.getProgress());
        assertNull(preload.getFailure());
        assertTrue(steps >= 5, "Steps: " + steps);
        assertEquals(2, cache.size());
        assertEquals(2, group.size());
        assertEquals(2, preload.getLevel().width());
        final LevelMaps maps = preload.getMaps();
        assertEquals(List.of("ground", "details"), maps.getLayers().getNames());
        assertEquals(1, maps.getLayers().getMap("ground").get(1, 0));
        assertEquals(0, maps.getLayers().getMap("details").get(1, 0));
        assertEquals(0.0, maps.getLayers().getMap("ground").getOriginX());
        assertSame(maps, preload.getMaps());
        assertFalse(preload.cancel());
        preload.update();
        assertEquals(AsyncState.READY, preload.getState());
        maps.getLayers().close();
    }

    /**
     * Nothing is read on the thread of the caller after the start: the level and each of its tileset files are read
     * once, on a worker, and the images too (ADR-0462).
     */
    @Test
    void testReadsOnWorkers()
    {
        final LevelPreload preload = start();
        assertEquals(0, provider.getOpened());

        workers.runAll();
        assertEquals(3, provider.getOpened());

        for (int i = 0; i < 10; i++)
        {
            workers.runAll();
            inbox.deliverAll();
            final int before = provider.getOpened();
            preload.update();
            assertEquals(before, provider.getOpened(), "Read in step " + i);
        }
        assertEquals(AsyncState.READY, preload.getState());
        assertEquals(5, provider.getOpened());
        preload.getMaps().getLayers().close();
    }

    /**
     * The sheets the group holds already make no request to the cache: only the reading of the level goes to a worker.
     */
    @Test
    void testSheetsInGroup()
    {
        final LevelPreload first = start();
        steps(first);
        final LevelMaps maps = first.getMaps();
        final int cached = cache.size();

        final LevelPreload second = start();
        final int steps = steps(second);

        assertEquals(AsyncState.READY, second.getState());
        assertEquals(cached, cache.size());
        assertEquals(5, steps);
        second.getMaps().getLayers().close();
        maps.getLayers().close();
    }

    /**
     * A level refused by the reader fails the preload with the exception of the reader, at the same place, and nothing
     * is made.
     */
    @Test
    void testFailedLevel()
    {
        provider.put(LEVEL, "{\"format\": \"lionengine.level\", \"version\": 1, \"width\": 0}"
                                .getBytes(StandardCharsets.UTF_8));
        final LevelLoader loader = new LevelLoader(resources);
        final DefinitionException expected = assertThrows(DefinitionException.class, () -> loader.load(LEVEL));
        final LevelPreload preload = start();

        steps(preload);

        assertEquals(AsyncState.FAILED, preload.getState());
        assertEquals(DefinitionException.class, preload.getFailure().getClass());
        assertEquals(expected.getMessage(), preload.getFailure().getMessage());
        assertEquals(0, cache.size());
        assertEquals(0, group.size());
        assertThrows(IllegalStateException.class, preload::getLevel);
        assertThrows(IllegalStateException.class, preload::getMaps);
        assertFalse(preload.cancel());
    }

    /**
     * A missing level file fails the preload with the resource exception.
     */
    @Test
    void testFailedMissing()
    {
        provider.failOn(LEVEL);
        final LevelPreload preload = start();

        steps(preload);

        assertEquals(AsyncState.FAILED, preload.getState());
        assertInstanceOf(ResourceException.class, preload.getFailure());
    }

    /**
     * An image that cannot be decoded fails the preload with the decoding exception; the sheet made before it stays in
     * the group and no map is made.
     */
    @Test
    void testFailedImage()
    {
        provider.put(LevelTilesetsTest.OTHER_IMAGE, new byte[] {1, 2, 3, 4});
        final LevelPreload preload = start();

        steps(preload);

        assertEquals(AsyncState.FAILED, preload.getState());
        assertInstanceOf(ImageDecodingException.class, preload.getFailure());
        assertEquals(1, group.size());
        assertTrue(preload.getProgress() < 1.0);
    }

    /**
     * A missing image fails the preload with the resource exception of the image.
     */
    @Test
    void testFailedMissingImage()
    {
        provider.failOn(LevelTilesetsTest.IMAGE);
        final LevelPreload preload = start();

        steps(preload);

        assertEquals(AsyncState.FAILED, preload.getState());
        assertInstanceOf(ResourceException.class, preload.getFailure());
        assertEquals(0, group.size());
    }

    /**
     * A tileset file that is not valid fails the preload at the sheet, with the error of the loader.
     */
    @Test
    void testFailedTileset()
    {
        provider.put(LevelTilesetsTest.OTHER, "{\"format\": \"lionengine.tileset\"}".getBytes(StandardCharsets.UTF_8));
        final LevelPreload preload = start();

        steps(preload);

        assertEquals(AsyncState.FAILED, preload.getState());
        assertInstanceOf(DefinitionException.class, preload.getFailure());
    }

    /**
     * A preload cancelled before its reading is delivered discards it: nothing enters the cache or the group, and the
     * later delivery changes nothing.
     */
    @Test
    void testCancelBeforeRead()
    {
        final LevelPreload preload = start();

        assertTrue(preload.cancel());
        assertFalse(preload.cancel());
        step(preload);
        step(preload);

        assertEquals(AsyncState.CANCELLED, preload.getState());
        assertEquals(0, cache.size());
        assertEquals(0, group.size());
        assertThrows(IllegalStateException.class, preload::getMaps);
    }

    /**
     * A preload cancelled while its first image is in flight discards the image: the cache stays empty.
     */
    @Test
    void testCancelDuringImage()
    {
        final LevelPreload preload = start();
        step(preload);
        preload.update();
        assertEquals(AsyncState.PENDING, preload.getState());
        assertEquals(1, workers.getPendingCount());

        assertTrue(preload.cancel());
        step(preload);

        assertEquals(AsyncState.CANCELLED, preload.getState());
        assertEquals(0, cache.size());
    }

    /**
     * A preload cancelled once its sheets are made and a map is closed, keeps nothing open; its progress stopped.
     */
    @Test
    void testCancelDuringMaps()
    {
        final LevelPreload preload = start();
        while (preload.getProgress() < 0.75)
        {
            step(preload);
        }

        assertTrue(preload.cancel());
        assertEquals(AsyncState.CANCELLED, preload.getState());
        assertNull(preload.getFailure());
        step(preload);
        assertEquals(AsyncState.CANCELLED, preload.getState());
    }

    /**
     * A cancel once the sheets and the first map are made leaves the sheets in the group, the same ones, and closes the
     * map: the next preload uses them without decoding an image, and the release of the group then empties the cache.
     */
    @Test
    void testCancelLeavesSheets()
    {
        final LevelPreload preload = start();
        while (preload.getProgress() < 0.75)
        {
            step(preload);
        }
        final SpriteSheet sheet = group.get(LevelTilesetsTest.TILESET);
        final SpriteSheet other = group.get(LevelTilesetsTest.OTHER);

        assertTrue(preload.cancel());

        assertThrows(IllegalStateException.class, preload::getMaps);
        assertEquals(2, group.size());
        assertSame(sheet, group.get(LevelTilesetsTest.TILESET));
        assertSame(other, group.get(LevelTilesetsTest.OTHER));
        assertEquals(2, cache.size());

        final int opened = provider.getOpened();
        final LevelPreload next = start();
        steps(next);

        assertEquals(AsyncState.READY, next.getState());
        assertEquals(opened + 3, provider.getOpened());
        assertSame(sheet, group.get(LevelTilesetsTest.TILESET));
        next.getMaps().getLayers().close();
        assertEquals(2, cache.size());

        group.release();
        assertEquals(0, cache.size());
    }

    /**
     * A cancel between two sheets leaves the one made: the image of the next one, decoded when the preload is
     * cancelled, is discarded, and the release of the group then empties the cache.
     */
    @Test
    void testCancelBetweenSheets()
    {
        final LevelPreload preload = start();
        while (preload.getProgress() < 0.25)
        {
            step(preload);
        }
        preload.update();
        workers.runAll();
        inbox.deliverAll();
        assertEquals(2, cache.size());

        assertTrue(preload.cancel());

        assertEquals(1, group.size());
        assertTrue(group.has(LevelTilesetsTest.TILESET));
        assertEquals(1, cache.size());
        group.release();
        assertEquals(0, cache.size());
    }

    /**
     * The arguments are checked.
     */
    @Test
    void testArguments()
    {
        final LevelLoader loader = new LevelLoader(resources);

        assertThrows(IllegalArgumentException.class,
                     () -> LevelPreload.start(null, LEVEL, cache, group, workers, inbox));
        assertThrows(IllegalArgumentException.class,
                     () -> LevelPreload.start(loader, null, cache, group, workers, inbox));
        assertThrows(IllegalArgumentException.class,
                     () -> LevelPreload.start(loader, LEVEL, null, group, workers, inbox));
        assertThrows(IllegalArgumentException.class,
                     () -> LevelPreload.start(loader, LEVEL, cache, null, workers, inbox));
        assertThrows(IllegalArgumentException.class,
                     () -> LevelPreload.start(loader, LEVEL, cache, group, null, inbox));
        assertThrows(IllegalArgumentException.class,
                     () -> LevelPreload.start(loader, LEVEL, cache, group, workers, null));
    }
}
