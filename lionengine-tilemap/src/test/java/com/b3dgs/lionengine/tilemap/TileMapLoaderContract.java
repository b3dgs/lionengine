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
package com.b3dgs.lionengine.tilemap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Contract suite of {@link TileMapLoader} (REQ-MAP-004, REQ-RES-004, REQ-RES-005, ADR-0045, ADR-0086, ADR-0088).
 *
 * <p>
 * Published in the {@code tilemap} test JAR: every map format binds it by extending this class, creating its loader
 * and encoding maps in its format, so that all loaders honor the same contract (first {@link MemoryTileMapLoader},
 * the in-memory test format, then {@link TiledMapLoader}). The map is read from {@code maps/level.<extension>}; its
 * tileset is the image {@link #IMAGE} ({@link #IMAGE_PATH} relative to the folder of the map), 48 by 32 pixels, cut
 * into {@link #COLUMNS} columns of {@link #TILE_SIZE} pixel tiles, {@link #TILE_COUNT} tiles.
 * </p>
 *
 * <p>
 * The suite checks the size, the tile size, every cell from the bottom-left one and the tileset of a loaded map; the
 * map's own handle on the group, kept after the scene released its own and released at close; a tileset shared by two
 * maps of the same group; the {@link ResourceException} of a missing or unreadable map or image, the
 * {@link DefinitionException} of invalid content and of a tile outside the tileset, after which the group holds no
 * sheet and the cache no image; the refused arguments, released group and other thread, before any resource is read;
 * the closing of every stream; and the rendering of a loaded map.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class TileMapLoaderContract
{
    /** Path of the tileset image, relative to the folder of the map. */
    public static final String IMAGE_PATH = "tiles.png";
    /** Key of the tileset image. */
    public static final ResourceKey IMAGE = new ResourceKey("maps/" + IMAGE_PATH);
    /** Size of a tile in pixels. */
    public static final int TILE_SIZE = 16;
    /** Columns of the tileset image. */
    public static final int COLUMNS = 3;
    /** Number of tiles of the tileset. */
    public static final int TILE_COUNT = 6;

    /** Width of the maps of the suite. */
    private static final int WIDTH = 4;
    /** Height of the maps of the suite. */
    private static final int HEIGHT = 3;
    /** Cells of the map of the suite, from the bottom row: every tile and empty cells, no row equal to another. */
    private static final int[] CELLS =
    {
        0, 1, 2, TileMap.EMPTY,
        3, TileMap.EMPTY, 4, 5,
        TileMap.EMPTY, TileMap.EMPTY, 5, 0
    };

    /**
     * Runs an action on another thread and returns the state exception it threw.
     *
     * @param action The action.
     * @return The exception, {@code null} if none.
     * @throws InterruptedException If interrupted while waiting for the thread.
     */
    private static IllegalStateException runOnOtherThread(Runnable action) throws InterruptedException
    {
        final IllegalStateException[] failure = new IllegalStateException[1];
        final Thread thread = new Thread(() ->
        {
            try
            {
                action.run();
            }
            catch (final IllegalStateException exception)
            {
                failure[0] = exception;
            }
        }, "worker");
        thread.start();
        thread.join();
        return failure[0];
    }

    /** The provider of the resources. */
    private FakeResourceProvider provider;
    /** The image cache. */
    private ImageCache cache;
    /** The scene's handle on the sheet group. */
    private SheetGroup group;
    /** The loader under test. */
    private TileMapLoader loader;
    /** The key of the map. */
    private ResourceKey key;

    /**
     * Creates the loader under test.
     *
     * @param resources The resources the maps are read from.
     * @return The loader.
     */
    protected abstract TileMapLoader createLoader(Resources resources);

    /**
     * Returns the extension of the map files of the format.
     *
     * @return The extension, without the dot.
     */
    protected abstract String getExtension();

    /**
     * Returns the id of the tileset sheet of a map of the suite, whose tileset is part of the map file.
     *
     * @param map The key of the map.
     * @return The id the loader gives to the sheet.
     */
    protected abstract ResourceKey getTilesetId(ResourceKey map);

    /**
     * Encodes a map in the format, its tileset being the one of the suite ({@link #IMAGE_PATH}, {@link #TILE_SIZE},
     * {@link #COLUMNS}, {@link #TILE_COUNT}), held by the map file.
     *
     * @param width The width in tiles.
     * @param height The height in tiles.
     * @param cells The cells from the bottom row, the cell {@code (tx, ty)} at {@code ty * width + tx}:
     *            {@link TileMap#EMPTY} or a tile, possibly outside the tileset for the error test.
     * @return The bytes of the map file.
     */
    protected abstract byte[] encode(int width, int height, int... cells);

    /**
     * Returns content that is not a valid map of the format.
     *
     * @return The bytes.
     */
    protected abstract byte[] getInvalidContent();

    /**
     * Prepares the resources with the tileset image and the map of the suite, a cache owned by the test thread and a
     * group.
     */
    @BeforeEach
    void prepareLoader()
    {
        prepare(true);
    }

    /**
     * Prepares the resources, the cache, the group and the loader.
     *
     * @param image {@code true} to put the tileset image in the resources.
     */
    private void prepare(boolean image)
    {
        provider = new FakeResourceProvider(false);
        if (image)
        {
            provider.put(IMAGE,
                         PngWriter.rgba(COLUMNS * TILE_SIZE, 2 * TILE_SIZE, new int[TILE_COUNT * TILE_SIZE * TILE_SIZE])
                                  .write());
        }
        key = new ResourceKey("maps/level." + getExtension());
        provider.put(key, encode(WIDTH, HEIGHT, CELLS));
        final Resources resources = new Resources(provider);
        cache = new ImageCache(resources, new RecordingBackend());
        assertEquals(0, cache.size());
        group = new SheetGroup(cache);
        loader = createLoader(resources);
    }

    /**
     * Checks that a failed load left nothing: no sheet in the group, no image in the cache, no stream open.
     */
    private void assertNothingLeft()
    {
        assertEquals(0, group.size());
        assertEquals(0, cache.size());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A loaded map has the size, the tile size and every cell of the file from the bottom-left cell, and the tileset
     * of the format in the group; it is open and every stream is closed.
     */
    @Test
    void testLoad()
    {
        final TileMap map = loader.load(group, key);

        assertEquals(WIDTH, map.getWidth());
        assertEquals(HEIGHT, map.getHeight());
        assertEquals(TILE_SIZE, map.getTileWidth());
        assertEquals(TILE_SIZE, map.getTileHeight());
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                assertEquals(CELLS[ty * WIDTH + tx], map.get(tx, ty), tx + ", " + ty);
            }
        }
        assertEquals(getTilesetId(key), map.getTileset().getId());
        assertEquals(TILE_COUNT, map.getTileset().getTileCount());
        assertSame(group.get(getTilesetId(key)), map.getTileset().getSheet());
        assertEquals(1, group.size());
        assertFalse(map.isClosed());
        assertEquals(0, provider.getUnclosed());
        map.close();
    }

    /**
     * The bottom-left cell of the file is the cell {@code (0, 0)}, the top-right one {@code (width - 1, height - 1)}.
     */
    @Test
    void testCorners()
    {
        final int[] cells = new int[WIDTH * HEIGHT];
        Arrays.fill(cells, TileMap.EMPTY);
        cells[0] = 1;
        cells[cells.length - 1] = 2;
        provider.put(key, encode(WIDTH, HEIGHT, cells));

        final TileMap map = loader.load(group, key);

        assertEquals(1, map.get(0, 0));
        assertEquals(2, map.get(WIDTH - 1, HEIGHT - 1));
        assertTrue(map.isEmpty(0, HEIGHT - 1));
        assertTrue(map.isEmpty(WIDTH - 1, 0));
        map.close();
    }

    /**
     * The map holds its own handle on the group: the tileset image stays cached after the scene released its handle,
     * until the map is closed.
     */
    @Test
    void testHandle()
    {
        final TileMap map = loader.load(group, key);

        group.release();

        assertEquals(1, cache.size());
        assertEquals(TILE_SIZE, map.getTileset().getSheet().getCellWidth());
        map.close();
        assertEquals(0, cache.size());
    }

    /**
     * Two maps loaded into the same group share the tileset sheet: one sheet in the group, one image in the cache,
     * released when the last of the scene and the maps releases it.
     */
    @Test
    void testSharedTileset()
    {
        final TileMap first = loader.load(group, key);
        final TileMap second = loader.load(group, key);

        assertNotSame(first, second);
        assertSame(first.getTileset().getSheet(), second.getTileset().getSheet());
        assertEquals(1, group.size());
        assertEquals(1, cache.size());

        group.release();
        first.close();
        assertEquals(1, cache.size());
        assertEquals(CELLS[0], second.get(0, 0));
        second.close();
        assertEquals(0, cache.size());
    }

    /**
     * A missing map is the resource exception {@code MISSING} of its key; nothing is left.
     */
    @Test
    void testMissing()
    {
        final ResourceKey missing = new ResourceKey("maps/missing." + getExtension());

        final ResourceException exception = assertThrows(ResourceException.class, () -> loader.load(group, missing));

        assertEquals(missing, exception.getKey());
        assertEquals(ResourceException.Reason.MISSING, exception.getReason());
        assertNothingLeft();
    }

    /**
     * An unreadable map is the resource exception {@code INACCESSIBLE} of its key; nothing is left.
     */
    @Test
    void testUnreadable()
    {
        provider.failOn(key);

        final ResourceException exception = assertThrows(ResourceException.class, () -> loader.load(group, key));

        assertEquals(key, exception.getKey());
        assertEquals(ResourceException.Reason.INACCESSIBLE, exception.getReason());
        assertNothingLeft();
    }

    /**
     * A missing tileset image is the resource exception {@code MISSING} of the image key; nothing is left.
     */
    @Test
    void testMissingImage()
    {
        prepare(false);

        final ResourceException exception = assertThrows(ResourceException.class, () -> loader.load(group, key));

        assertEquals(IMAGE, exception.getKey());
        assertEquals(ResourceException.Reason.MISSING, exception.getReason());
        assertNothingLeft();
    }

    /**
     * Invalid content is a definition exception naming the map file; nothing is left.
     */
    @Test
    void testInvalid()
    {
        provider.put(key, getInvalidContent());

        final DefinitionException exception = assertThrows(DefinitionException.class, () -> loader.load(group, key));

        assertEquals(key.path(), exception.getSource());
        assertNothingLeft();
    }

    /**
     * A tile outside the tileset is a definition exception; nothing is left.
     */
    @Test
    void testTileOutside()
    {
        final int[] cells = CELLS.clone();
        cells[1] = TILE_COUNT;
        provider.put(key, encode(WIDTH, HEIGHT, cells));

        final DefinitionException exception = assertThrows(DefinitionException.class, () -> loader.load(group, key));

        assertEquals(key.path(), exception.getSource());
        assertNothingLeft();
    }

    /**
     * Null arguments are refused before any resource is read.
     */
    @Test
    void testNullArguments()
    {
        assertThrows(IllegalArgumentException.class, () -> loader.load(null, key));
        assertThrows(IllegalArgumentException.class, () -> loader.load(group, null));
        assertEquals(0, provider.getOpened());
    }

    /**
     * A released group is refused before any resource is read.
     */
    @Test
    void testReleasedGroup()
    {
        final SheetGroup other = group.acquire();
        other.release();

        assertThrows(IllegalStateException.class, () -> loader.load(other, key));
        assertEquals(0, provider.getOpened());
        assertEquals(0, cache.size());
    }

    /**
     * A load on another thread than the owner of the cache is refused before any resource is read, and adds nothing.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testOtherThread() throws InterruptedException
    {
        final IllegalStateException exception = runOnOtherThread(() -> loader.load(group, key));

        assertInstanceOf(IllegalStateException.class, exception);
        assertEquals(0, provider.getOpened());
        assertNothingLeft();
    }

    /**
     * A loaded map renders headless: one command per non-empty cell of a view of the whole map.
     */
    @Test
    void testRender()
    {
        final TileMap map = loader.load(group, key);
        final CommandBuffer commands = new CommandBuffer(WIDTH * TILE_SIZE, HEIGHT * TILE_SIZE, CELLS.length);

        map.render(commands, 0, 0, WIDTH * TILE_SIZE, HEIGHT * TILE_SIZE);

        int expected = 0;
        for (final int cell : CELLS)
        {
            if (cell != TileMap.EMPTY)
            {
                expected++;
            }
        }
        assertEquals(expected, commands.size());
        assertEquals(2.0F * TILE_SIZE, commands.getX(0));
        assertEquals(0.0F, commands.getY(0));
        assertEquals(map.getTileset().getSheet().getCellX(CELLS[(HEIGHT - 1) * WIDTH + 2]), commands.getSourceX(0));
        map.close();
    }
}
