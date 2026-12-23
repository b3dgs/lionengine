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
package com.b3dgs.lionengine.examples.composition;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Collections;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLoader;
import com.b3dgs.lionengine.level.LevelMaps;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.LevelWriter;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.level.ValuesCheck;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TiledLayers;
import com.b3dgs.lionengine.tilemap.TiledMapLoader;
import com.b3dgs.lionengine.tilemap.TilesetLoader;
import com.b3dgs.lionengine.tilemap.TilesetWriter;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests {@link LevelSceneExample} headless at 30, 60 and 120 steps per second: the objects of the level built in its
 * order, the runner stopped by the crate tiles and the crates resting on the ground, the crate tiles and the ledge, the
 * same at every rate; the level the hills of {@link PlatformGameExample} cell by cell, its files in the layouts of the
 * writers, and a wrong value refused at its place (REQ-EDIT-008, REQ-DOC-001, ADR-0383).
 */
final class LevelSceneExampleTest
{
    /** Duration of the run, in seconds. */
    private static final double DURATION = 4.0;
    /** The center of the runner against the crate tiles: their left at 14 m, minus half the runner. */
    private static final double RUNNER_STOP = 14.0 - LevelSceneObjects.WIDTH / 2.0;
    /** The center of the runner standing on the ground. */
    private static final double RUNNER_Y = 2.0 + LevelSceneObjects.HEIGHT / 2.0;
    /** Tolerance on positions, in meters. */
    private static final double TOLERANCE = 1.0E-9;
    /** The key of the tileset file of the level. */
    private static final ResourceKey TILESET = new ResourceKey("composition/level/tiles.json");

    /**
     * Creates the test.
     */
    LevelSceneExampleTest()
    {
        super();
    }

    /**
     * Returns the steps of the run.
     *
     * @param rate The steps per second.
     * @return The steps.
     */
    private static int steps(int rate)
    {
        return (int) Math.round(DURATION * rate);
    }

    /**
     * Asserts the position of an object.
     *
     * @param game The game.
     * @param id The object.
     * @param x The expected horizontal center, in meters.
     * @param y The expected vertical center, in meters.
     */
    private static void assertPosition(LevelSceneExample game, long id, double x, double y)
    {
        final Transformable transformable = game.getPosition(id);
        assertEquals(x, transformable.getX(), TOLERANCE);
        assertEquals(y, transformable.getY(), TOLERANCE);
    }

    /**
     * Reads a resource as text.
     *
     * @param resources The resources.
     * @param key The key.
     * @return The bytes of the resource.
     */
    private static byte[] bytes(Resources resources, ResourceKey key)
    {
        return resources.readBytes(key, JsonReader.DEFAULT_MAX_DOCUMENT_SIZE);
    }

    /**
     * The runner stops against the crate tiles and the crates rest on the ground, the crate tiles and the ledge, the
     * same at every rate; every frame drawn.
     *
     * @param rate The steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testRun(int rate)
    {
        final LoopConfig config = new LoopConfig(rate,
                                                 LoopConfig.DEFAULT_LAG_CAP_SECONDS,
                                                 LoopConfig.DEFAULT_TIME_SCALE,
                                                 LoopConfig.DEFAULT_SNAP_TOLERANCE_SECONDS,
                                                 LoopConfig.DEFAULT_INBOX_CAPACITY, LoopDriver.UNCAPPED);
        final HeadlessPlatform platform = new HeadlessPlatform(LevelSceneExample.WIDTH,
                                                               LevelSceneExample.HEIGHT,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.FIT,
                                                                                  Collections.emptyList()),
                                                               new Log().getSink());
        final RecordingBackend backend = new RecordingBackend();
        final long[] time = new long[1];
        final LevelSceneExample game = LevelSceneExample.create(platform,
                                                                backend,
                                                                LevelSceneExample.createResources(),
                                                                config,
                                                                () -> time[0],
                                                                new Log());
        final long[] ids = game.getObjects();
        assertEquals(4, ids.length);
        assertPosition(game, ids[1], 14.5, 7.5);

        game.start();
        // The first iteration starts the clock; each following one runs one step.
        platform.iterate();
        for (int step = 0; step < steps(rate); step++)
        {
            time[0] += config.stepNanos();
            platform.iterate();
        }

        assertPosition(game, ids[0], RUNNER_STOP, RUNNER_Y);
        assertPosition(game, ids[1], 14.5, 4.5);
        assertPosition(game, ids[2], 20.5, 2.5);
        assertPosition(game, ids[3], 24.5, 6.5);
        assertEquals(steps(rate) + 1, backend.getFrameCount());
        assertFalse(backend.getLastFrame().isEmpty());
        game.stop();
        game.close();
    }

    /**
     * The tiles broken by the play are back once restored, drawn by the scene and in its collision, while it plays.
     */
    @Test
    void testRestoreTiles()
    {
        final HeadlessPlatform platform = new HeadlessPlatform(LevelSceneExample.WIDTH,
                                                               LevelSceneExample.HEIGHT,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.FIT,
                                                                                  Collections.emptyList()),
                                                               new Log().getSink());
        final RecordingBackend backend = new RecordingBackend();
        final LevelSceneExample game = LevelSceneExample.create(platform,
                                                                backend,
                                                                LevelSceneExample.createResources(),
                                                                LoopConfig.DEFAULT,
                                                                () -> 0L,
                                                                new Log());
        assertThrows(IllegalStateException.class, game::restoreTiles);
        game.start();
        platform.iterate();
        final int drawn = backend.getLastFrame().size();
        final TileMap broken = game.getGround();
        final int tile = broken.get(1, 0);
        broken.clear(1, 0);
        platform.iterate();
        assertEquals(drawn - 1, backend.getLastFrame().size());

        game.restoreTiles();

        platform.iterate();
        assertEquals(drawn, backend.getLastFrame().size());
        assertEquals(tile, game.getGround().get(1, 0));
        assertTrue(broken.isClosed());
        game.stop();
        game.close();
    }

    /**
     * The tile map of the level is the map of the Tiled file of {@link PlatformGameExample}, cell by cell, with the
     * same collision; the level and its tileset are in the layouts of their writers.
     */
    @Test
    void testHills()
    {
        final Resources resources = LevelSceneExample.createResources();
        final RecordingBackend backend = new RecordingBackend();
        final ImageCache images = new ImageCache(resources, backend.getTextureStore());
        final SheetGroup sheets = new SheetGroup(images);
        final Level level = new LevelLoader(resources).load(LevelSceneExample.LEVEL);
        final LevelMaps maps = LevelMaps.create(level, sheets, resources);
        final TiledLayers tiled = new TiledMapLoader(resources).loadLayers(sheets, HillsFiles.LEVEL);
        final TileMap map = maps.getLayers().getMap(LevelSceneAssets.GROUND);
        final TileMap expected = tiled.layers().getMap(LevelSceneAssets.GROUND);

        assertEquals(expected.getWidth(), map.getWidth());
        assertEquals(expected.getHeight(), map.getHeight());
        for (int ty = 0; ty < map.getHeight(); ty++)
        {
            for (int tx = 0; tx < map.getWidth(); tx++)
            {
                assertEquals(expected.get(tx, ty), map.get(tx, ty));
                assertEquals(expected.getOrientation(tx, ty), map.getOrientation(tx, ty));
            }
        }
        for (int tile = 0; tile < map.getTileset().getTileCount(); tile++)
        {
            assertEquals(expected.getTileset().getCollision(tile), map.getTileset().getCollision(tile));
        }
        assertEquals(TILESET, ((TileLayer) level.layers().get(0)).tileset());
        assertArrayEquals(bytes(resources, LevelSceneExample.LEVEL), new LevelWriter().write(level));
        assertArrayEquals(bytes(resources, TILESET),
                          new TilesetWriter().write(new TilesetLoader(resources).read(TILESET)));
        expected.close();
        maps.getLayers().close();
        sheets.release();
    }

    /**
     * A wrong value of the runner is refused by the check of the builder where the level file writes it.
     */
    @Test
    void testWrongValue()
    {
        final Resources resources = LevelSceneExample.createResources();
        final String text = new String(bytes(resources, LevelSceneExample.LEVEL), StandardCharsets.UTF_8);
        final JsonValue root = new JsonReader().read(text.replace("\"speed\": 5.0", "\"speed\": -5.0"),
                                                     LevelSceneExample.LEVEL_PATH);
        final ValuesCheck check = new LevelSceneObjects(new LevelSceneWorld(), resources).getCheck();

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> LevelReader.read(root, null, check));

        assertEquals(LevelSceneExample.LEVEL_PATH, error.getSource(), error.getMessage());
        assertEquals("$.layers[1].objects[0].values.speed", error.getPath(), error.getMessage());
    }
}
