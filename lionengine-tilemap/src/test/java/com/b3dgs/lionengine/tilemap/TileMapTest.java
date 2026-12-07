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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetFrame;
import com.b3dgs.lionengine.graphics.SheetFrames;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link TileMap} and {@link Tileset}: the grid from the bottom-left, set, get and clear with their bounds,
 * the sizes, the tileset handle and its release at close, the use after close and the thread rule (REQ-MAP-001,
 * REQ-MAP-003, REQ-SHEET-001, REQ-RES-003, REQ-RES-005, ADR-0028, ADR-0086).
 */
final class TileMapTest
{
    /** Key of the tileset image: 48 by 32 pixels, 3 by 2 tiles of 16 by 16 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/ground.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/ground.tsj");
    /** Size of a tile in pixels. */
    private static final int TILE = 16;
    /** Number of tiles of the tileset. */
    private static final int TILE_COUNT = 6;
    /** Width of the map in tiles. */
    private static final int WIDTH = 5;
    /** Height of the map in tiles. */
    private static final int HEIGHT = 3;

    /** The texture store. */
    private RecordingBackend backend;
    /** The image cache. */
    private ImageCache cache;
    /** The scene's handle on the sheet group. */
    private SheetGroup group;

    /**
     * Creates the test.
     */
    TileMapTest()
    {
        super();
    }

    /**
     * Prepares a cache and a group holding the tileset, used once on the test thread so that it owns the cache.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(48, 32, new int[48 * 32]).write());
        backend = new RecordingBackend();
        cache = new ImageCache(new Resources(provider), backend);
        group = new SheetGroup(cache);
        group.add(TILES, IMAGE, new SheetGrid(TILE, TILE));
    }

    /**
     * A new map has its size, the tile size of the sheet, its tileset, and only empty cells.
     */
    @Test
    void testNewMap()
    {
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);

        assertEquals(WIDTH, map.getWidth());
        assertEquals(HEIGHT, map.getHeight());
        assertEquals(TILE, map.getTileWidth());
        assertEquals(TILE, map.getTileHeight());
        assertEquals(TILES, map.getTileset().getId());
        assertSame(group.get(TILES), map.getTileset().getSheet());
        assertEquals(TILE_COUNT, map.getTileset().getTileCount());
        assertFalse(map.isClosed());
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                assertEquals(TileMap.EMPTY, map.get(tx, ty));
                assertTrue(map.isEmpty(tx, ty));
            }
        }
    }

    /**
     * A set tile is read back, other cells stay empty, and a cleared cell is empty again.
     */
    @Test
    void testSetGetClear()
    {
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);

        map.set(2, 1, 4);

        assertEquals(4, map.get(2, 1));
        assertFalse(map.isEmpty(2, 1));
        assertTrue(map.isEmpty(1, 2));
        assertTrue(map.isEmpty(2, 0));

        map.set(2, 1, 0);
        assertEquals(0, map.get(2, 1));

        map.clear(2, 1);
        assertEquals(TileMap.EMPTY, map.get(2, 1));
        assertTrue(map.isEmpty(2, 1));

        map.clear(2, 1);
        assertTrue(map.isEmpty(2, 1));
    }

    /**
     * Every tile of the tileset, from {@code 0} to the last one, can be set; setting {@link TileMap#EMPTY} empties the
     * cell.
     */
    @Test
    void testSetEveryTileAndEmpty()
    {
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);

        for (int tile = 0; tile < TILE_COUNT; tile++)
        {
            map.set(0, 0, tile);
            assertEquals(tile, map.get(0, 0));
        }
        map.set(0, 0, TileMap.EMPTY);

        assertTrue(map.isEmpty(0, 0));
    }

    /**
     * Cells are stored row by row from the bottom row: {@code (tx, ty)} at {@code ty * width + tx}, so the
     * bottom-left cell comes first and the top-right one last.
     */
    @Test
    void testRowMajorFromBottomLeft()
    {
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                map.set(tx, ty, (tx + ty) % TILE_COUNT);
            }
        }
        map.clear(1, 2);

        final int[] cells = map.getCells();

        assertEquals(WIDTH * HEIGHT, cells.length);
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                assertEquals(map.get(tx, ty), cells[ty * WIDTH + tx]);
            }
        }
        assertEquals(0, cells[0]);
        assertEquals(WIDTH - 1, cells[WIDTH - 1]);
        assertEquals(1, cells[WIDTH]);
        assertEquals(TileMap.EMPTY, cells[2 * WIDTH + 1]);
        assertEquals((WIDTH - 1 + HEIGHT - 1) % TILE_COUNT, cells[WIDTH * HEIGHT - 1]);
    }

    /**
     * The four corner cells are inside the map.
     */
    @Test
    void testCorners()
    {
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);

        map.set(0, 0, 1);
        map.set(WIDTH - 1, 0, 2);
        map.set(0, HEIGHT - 1, 3);
        map.set(WIDTH - 1, HEIGHT - 1, 4);

        assertEquals(1, map.get(0, 0));
        assertEquals(2, map.get(WIDTH - 1, 0));
        assertEquals(3, map.get(0, HEIGHT - 1));
        assertEquals(4, map.get(WIDTH - 1, HEIGHT - 1));
    }

    /**
     * A cell beyond each edge is refused by every cell access with an {@link IndexOutOfBoundsException}, and nothing
     * is changed.
     *
     * @param tx The horizontal tile coordinate.
     * @param ty The vertical tile coordinate.
     */
    @ParameterizedTest
    @CsvSource({"-1, 0", "5, 0", "0, -1", "0, 3", "-1, -1", "5, 3", "-2147483648, 0", "0, 2147483647"})
    void testOutside(int tx, int ty)
    {
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);

        assertThrows(IndexOutOfBoundsException.class, () -> map.get(tx, ty));
        assertThrows(IndexOutOfBoundsException.class, () -> map.isEmpty(tx, ty));
        assertThrows(IndexOutOfBoundsException.class, () -> map.set(tx, ty, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> map.clear(tx, ty));

        for (final int cell : map.getCells())
        {
            assertEquals(TileMap.EMPTY, cell);
        }
    }

    /**
     * The message of a cell outside the map names the cell and the size.
     */
    @Test
    void testOutsideMessage()
    {
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);

        final IndexOutOfBoundsException exception = assertThrows(IndexOutOfBoundsException.class,
                                                                 () -> map.get(WIDTH, 1));

        assertEquals("Cell outside the map: 5, 1 (size 5x3)", exception.getMessage());
    }

    /**
     * A tile that is neither empty nor a tile of the tileset is refused with an {@link IllegalArgumentException}, and
     * the cell keeps its tile.
     *
     * @param tile The tile.
     */
    @ParameterizedTest
    @CsvSource({"-2", "6", "-2147483648", "2147483647"})
    void testInvalidTile(int tile)
    {
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);
        map.set(1, 1, 3);

        assertThrows(IllegalArgumentException.class, () -> map.set(1, 1, tile));

        assertEquals(3, map.get(1, 1));
    }

    /**
     * A cell outside the map is reported before an invalid tile.
     */
    @Test
    void testOutsideBeforeInvalidTile()
    {
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);

        assertThrows(IndexOutOfBoundsException.class, () -> map.set(-1, 0, TILE_COUNT));
    }

    /**
     * A size below {@code 1} is refused, and no handle is acquired on the group.
     *
     * @param width The width in tiles.
     * @param height The height in tiles.
     */
    @ParameterizedTest
    @CsvSource({"0, 1", "1, 0", "-1, 1", "1, -1", "0, 0", "-2147483648, -2147483648"})
    void testInvalidSize(int width, int height)
    {
        assertThrows(IllegalArgumentException.class, () -> new TileMap(group, TILES, width, height));

        assertLastHandle();
    }

    /**
     * A number of cells above {@link Integer#MAX_VALUE} is refused before any allocation, even when the product
     * overflows an {@code int}; no handle is acquired on the group.
     *
     * @param width The width in tiles.
     * @param height The height in tiles.
     */
    @ParameterizedTest
    @CsvSource({"65536, 65536", "2147483647, 2", "46341, 46341", "2147483647, 2147483647"})
    void testTooManyCells(int width, int height)
    {
        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                () -> new TileMap(group, TILES, width, height));

        assertEquals("Too many cells: " + width + "x" + height, exception.getMessage());
        assertLastHandle();
    }

    /**
     * The smallest map has one cell.
     */
    @Test
    void testOneCell()
    {
        final TileMap map = new TileMap(group, TILES, 1, 1);
        map.set(0, 0, 5);

        assertEquals(5, map.get(0, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> map.get(1, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> map.get(0, 1));
    }

    /**
     * {@code null} arguments are refused with an {@link IllegalArgumentException}, and no handle is acquired.
     */
    @Test
    void testNullArguments()
    {
        assertThrows(IllegalArgumentException.class, () -> new TileMap(null, TILES, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> new TileMap(group, null, WIDTH, HEIGHT));

        assertLastHandle();
    }

    /**
     * A tileset not in the group is refused with an {@link IllegalStateException}, and no handle is acquired.
     */
    @Test
    void testUnknownTileset()
    {
        final ResourceKey unknown = new ResourceKey("tiles/water.tsj");

        final IllegalStateException exception = assertThrows(IllegalStateException.class,
                                                             () -> new TileMap(group, unknown, WIDTH, HEIGHT));

        assertEquals("Tileset not in the sheet group: " + unknown, exception.getMessage());
        assertLastHandle();
    }

    /**
     * A frame sheet is not a tileset: its frames are no grid of tiles (ADR-0237); no handle is acquired on the group.
     */
    @Test
    void testFrameSheetTileset()
    {
        final ResourceKey frames = new ResourceKey("tiles/frames");
        group.add(frames, IMAGE, new SheetFrames(TILE, TILE, List.of(new SheetFrame(0, 0, TILE, TILE))));

        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                () -> new TileMap(group, frames, WIDTH, HEIGHT));

        assertEquals("Frame sheet not a tileset: " + frames, exception.getMessage());
        assertLastHandle();
    }

    /**
     * A released group handle cannot create a map.
     */
    @Test
    void testReleasedGroup()
    {
        final SheetGroup other = group.acquire();
        other.release();

        assertThrows(IllegalStateException.class, () -> new TileMap(other, TILES, WIDTH, HEIGHT));

        assertLastHandle();
    }

    /**
     * The map keeps the images of the group after the scene released its handle, and its close releases them with
     * their textures: the reference count is back to its value before the map.
     */
    @Test
    void testCloseReleasesTileset()
    {
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);
        final int texture = map.getTileset().getSheet().getImage().getTexture();

        group.release();

        assertEquals(1, cache.size());
        assertTrue(backend.isAlive(texture));
        assertEquals(TILE_COUNT, map.getTileset().getTileCount());

        map.close();

        assertTrue(map.isClosed());
        assertEquals(0, cache.size());
        assertFalse(backend.isAlive(texture));
    }

    /**
     * Closing the map before the scene releases its handle leaves the images to the scene.
     */
    @Test
    void testCloseBeforeScene()
    {
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);

        map.close();

        assertEquals(1, cache.size());
        assertFalse(group.isReleased());
        assertEquals(1, group.size());
        assertLastHandle();
    }

    /**
     * Two maps over the same tileset hold one handle each.
     */
    @Test
    void testTwoMaps()
    {
        final TileMap first = new TileMap(group, TILES, WIDTH, HEIGHT);
        final TileMap second = new TileMap(group, TILES, 1, 1);
        group.release();

        first.close();
        assertEquals(1, cache.size());
        assertEquals(TILE_COUNT, second.getTileset().getTileCount());

        second.close();
        assertEquals(0, cache.size());
    }

    /**
     * A second close has no effect: the count of the group is not decremented twice.
     */
    @Test
    void testCloseTwice()
    {
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);

        map.close();
        map.close();

        assertTrue(map.isClosed());
        assertEquals(1, cache.size());
        assertLastHandle();
    }

    /**
     * Once closed, every call of the map but {@link TileMap#close()} and {@link TileMap#isClosed()} throws an
     * {@link IllegalStateException}, before any check of its arguments.
     */
    @Test
    void testUseAfterClose()
    {
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);
        map.close();

        assertClosed(map::getWidth);
        assertClosed(map::getHeight);
        assertClosed(map::getTileWidth);
        assertClosed(map::getTileHeight);
        assertClosed(map::getTileset);
        assertClosed(() -> map.get(0, 0));
        assertClosed(() -> map.isEmpty(0, 0));
        assertClosed(() -> map.set(0, 0, 1));
        assertClosed(() -> map.clear(0, 0));
        assertClosed(() -> map.get(-1, 0));
        assertTrue(map.isClosed());
    }

    /**
     * Once its map is closed, every call of the tileset throws an {@link IllegalStateException}.
     */
    @Test
    void testTilesetAfterClose()
    {
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);
        final Tileset tileset = map.getTileset();
        map.close();

        assertClosed(tileset::getId);
        assertClosed(tileset::getSheet);
        assertClosed(tileset::getTileCount);
    }

    /**
     * Creating or closing a map on another thread than the owner of the cache is refused and changes nothing; the map
     * stays open and is closed on the owner thread (ADR-0018, ADR-0055).
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testOtherThread() throws InterruptedException
    {
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);

        assertRefused(() -> new TileMap(group, TILES, WIDTH, HEIGHT));
        assertRefused(map::close);

        assertFalse(map.isClosed());
        group.release();
        assertEquals(1, cache.size());
        map.close();
        assertEquals(0, cache.size());
    }

    /**
     * A tileset of another grid gives its cell size and count to the map.
     */
    @Test
    void testOtherGrid()
    {
        final ResourceKey small = new ResourceKey("tiles/small.tsj");
        final SpriteSheet sheet = group.add(small, IMAGE, new SheetGrid(8, 4));
        final TileMap map = new TileMap(group, small, 2, 2);
        final int count = sheet.getCellCount();

        assertEquals(8, map.getTileWidth());
        assertEquals(4, map.getTileHeight());
        assertEquals(count, map.getTileset().getTileCount());
        map.set(1, 1, count - 1);
        assertThrows(IllegalArgumentException.class, () -> map.set(1, 1, count));
    }

    /**
     * Checks that the scene's handle is the last one: releasing it empties the cache.
     */
    private void assertLastHandle()
    {
        group.release();
        assertEquals(0, cache.size());
    }

    /**
     * Checks that a call throws the {@link IllegalStateException} of a closed map.
     *
     * @param call The call.
     */
    private static void assertClosed(Executable call)
    {
        final IllegalStateException exception = assertThrows(IllegalStateException.class, call);
        assertEquals("Tile map closed", exception.getMessage());
    }

    /**
     * Runs an action on another thread and checks that it throws an {@link IllegalStateException} of the thread rule.
     *
     * @param action The action.
     * @throws InterruptedException If interrupted.
     */
    private static void assertRefused(Runnable action) throws InterruptedException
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

        assertInstanceOf(IllegalStateException.class, failure[0]);
        assertTrue(failure[0].getMessage().startsWith("ImageCache used on the thread worker"),
                   failure[0].getMessage());
    }
}
