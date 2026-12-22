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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Comparator;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link TileMap#autoTile(int, int, int, int)}, {@link TileMap#autoTile()} and
 * {@link TileMap#place(int, int, int)}: seeded random layers against the reference of {@link BlobTiles}, the whole map
 * and any split into areas, a map drawn by the rules unchanged, the placement, the notifications and their order, the
 * orientations, the collision and the refusals (REQ-MAP-016, REQ-MAP-007, ADR-0089, ADR-0272, ADR-0275).
 */
final class TileMapAutoTileTest
{
    /** Key of the tileset image: 8 by 6 pixels, 48 tiles of 1 pixel. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/blob.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/blob.tsj");
    /** Number of seeded layers. */
    private static final int LAYERS = 100;
    /** Largest side of a random layer, in cells. */
    private static final int MAX_SIDE = 24;
    /** Rules of the small tests: a side that is empty gives a tile per side, a full cell tile 0. */
    private static final AutoTileRules SIDES = new AutoTileRules.Builder().add(0, AutoTileRules.NORTH, 1)
                                                                          .add(0, AutoTileRules.EAST, 2)
                                                                          .add(0, AutoTileRules.SOUTH, 3)
                                                                          .add(0, AutoTileRules.WEST, 4)
                                                                          .add(0, 0, 0)
                                                                          .build();

    /** The scene's handle on the sheet group. */
    private SheetGroup group;
    /** The maps of the test, closed after it. */
    private TileMap map;
    /** The notifications received, {@code tx,ty,old,new;} each. */
    private StringBuilder log;

    /**
     * Creates the test.
     */
    TileMapAutoTileTest()
    {
        super();
    }

    /**
     * Prepares a group holding the tileset and an empty map of 3 by 3 cells with a listener that logs.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(8, 6, new int[8 * 6]).write());
        group = new SheetGroup(new ImageCache(new Resources(provider), new RecordingBackend()));
        group.add(TILES, IMAGE, new SheetGrid(1, 1));
        log = new StringBuilder();
        map = createMap(3, 3);
    }

    /**
     * Closes the map and releases the group.
     */
    @AfterEach
    void close()
    {
        map.close();
        group.release();
    }

    /**
     * Creates a map with the listener of the test.
     *
     * @param width The width in cells.
     * @param height The height in cells.
     * @return The map.
     */
    private TileMap createMap(int width, int height)
    {
        final TileMap created = new TileMap(group, TILES, width, height);
        created.addTileChangedListener(this::onChange);
        return created;
    }

    /**
     * Replaces the map of the test by a map of a layer, the 47 shape rules set, the log emptied.
     *
     * @param layer The layer, {@code layer[ty][tx]}.
     * @param orientations The orientation of each filled cell, {@code orientations[ty][tx]}, or {@code null} for
     *            upright cells.
     */
    private void load(int[][] layer, int[][] orientations)
    {
        map.close();
        map = createMap(layer[0].length, layer.length);
        for (int ty = 0; ty < layer.length; ty++)
        {
            for (int tx = 0; tx < layer[0].length; tx++)
            {
                final int orientation = orientations == null || layer[ty][tx] == TileMap.EMPTY ? TileOrientation.NONE
                                                                                              : orientations[ty][tx];
                map.set(tx, ty, layer[ty][tx], orientation);
            }
        }
        map.getTileset().setAutoTileRules(BlobTiles.createRules());
        log.setLength(0);
    }

    /**
     * Records a notification.
     *
     * @param tx The horizontal tile coordinate.
     * @param ty The vertical tile coordinate.
     * @param oldTile The old tile.
     * @param newTile The new tile.
     */
    private void onChange(int tx, int ty, int oldTile, int newTile)
    {
        log.append(tx).append(',').append(ty).append(',').append(oldTile).append(',').append(newTile).append(';');
    }

    /**
     * Asserts that the map holds a layer.
     *
     * @param expected The layer, {@code expected[ty][tx]}.
     * @param seed The seed of the layer, for the message.
     */
    private void assertLayer(int[][] expected, long seed)
    {
        for (int ty = 0; ty < expected.length; ty++)
        {
            for (int tx = 0; tx < expected[0].length; tx++)
            {
                final int x = tx;
                final int y = ty;
                assertEquals(expected[ty][tx], map.get(tx, ty), () -> "Seed " + seed + ", cell " + x + ", " + y);
            }
        }
    }

    /**
     * Returns the notifications the reference gives for a layer: each cell whose tile changes, by rows from the
     * bottom one, each from the left.
     *
     * @param layer The layer before.
     * @param expected The layer after.
     * @return The notifications.
     */
    static String changes(int[][] layer, int[][] expected)
    {
        final StringBuilder changes = new StringBuilder();
        for (int ty = 0; ty < layer.length; ty++)
        {
            for (int tx = 0; tx < layer[0].length; tx++)
            {
                if (layer[ty][tx] != expected[ty][tx])
                {
                    changes.append(tx)
                           .append(',')
                           .append(ty)
                           .append(',')
                           .append(layer[ty][tx])
                           .append(',')
                           .append(expected[ty][tx])
                           .append(';');
                }
            }
        }
        return changes.toString();
    }

    /**
     * On 100 seeded random layers with oriented cells, the whole map takes the reference: each filled cell the tile of
     * its mask, upright when its tile changed and with its orientation when not, empty cells empty; the notifications
     * are the changed cells by rows from the bottom one; a second call changes nothing.
     */
    @Test
    void testWholeMap()
    {
        for (long seed = 0; seed < LAYERS; seed++)
        {
            final RandomSource random = new RandomSource(seed);
            final int[][] layer = BlobTiles.randomLayer(random,
                                                        1 + random.nextInt(MAX_SIDE),
                                                        1 + random.nextInt(MAX_SIDE));
            final int[][] orientations = new int[layer.length][layer[0].length];
            for (final int[] row : orientations)
            {
                for (int tx = 0; tx < row.length; tx++)
                {
                    row[tx] = random.nextInt(TileOrientation.COUNT);
                }
            }
            load(layer, orientations);
            final int[][] expected = BlobTiles.reference(layer);

            map.autoTile();

            assertLayer(expected, seed);
            assertEquals(changes(layer, expected), log.toString(), "Seed " + seed);
            assertOrientations(layer, expected, orientations);

            log.setLength(0);
            map.autoTile();
            assertEquals("", log.toString());
        }
    }

    /**
     * Asserts the orientations after an auto-tiling: a changed cell upright, a kept one as it was, an empty one
     * upright.
     *
     * @param layer The layer before.
     * @param expected The layer after.
     * @param orientations The orientations before.
     */
    private void assertOrientations(int[][] layer, int[][] expected, int[][] orientations)
    {
        for (int ty = 0; ty < layer.length; ty++)
        {
            for (int tx = 0; tx < layer[0].length; tx++)
            {
                final boolean kept = layer[ty][tx] != TileMap.EMPTY && layer[ty][tx] == expected[ty][tx];
                assertEquals(kept ? orientations[ty][tx] : TileOrientation.NONE, map.getOrientation(tx, ty));
            }
        }
    }

    /**
     * On 100 seeded random layers, auto-tiling the map by random areas, a grid of random cuts then random areas that
     * overlap and cross the edges, gives the result of the whole map.
     */
    @Test
    void testAreas()
    {
        for (long seed = 0; seed < LAYERS; seed++)
        {
            final RandomSource random = new RandomSource(seed);
            final int width = 1 + random.nextInt(MAX_SIDE);
            final int height = 1 + random.nextInt(MAX_SIDE);
            final int[][] layer = BlobTiles.randomLayer(random, width, height);
            load(layer, null);
            final int[][] expected = BlobTiles.reference(layer);

            final int cutX = random.nextInt(width);
            final int cutY = random.nextInt(height);
            autoTileArea(0, 0, Math.max(cutX, 1), Math.max(cutY, 1));
            autoTileArea(cutX, 0, width - cutX, Math.max(cutY, 1));
            autoTileArea(0, cutY, Math.max(cutX, 1), height - cutY);
            autoTileArea(cutX, cutY, width - cutX, height - cutY);

            assertLayer(expected, seed);
            assertEquals(changes(layer, expected), sorted(log.toString(), width), "Seed " + seed);

            load(layer, null);
            for (int a = 0; a < 40; a++)
            {
                final int tx = random.nextInt(width + 4) - 2;
                final int ty = random.nextInt(height + 4) - 2;
                if (tx < width && ty < height)
                {
                    map.autoTile(tx, ty, Math.max(1, 1 - tx) + random.nextInt(8), Math.max(1, 1 - ty) + random.nextInt(8));
                }
            }
            map.autoTile(-1, -1, width + 2, height + 2);

            assertLayer(expected, seed);
        }
    }

    /**
     * Auto-tiles an area of a positive size.
     *
     * @param tx The left cell.
     * @param ty The bottom cell.
     * @param width The width.
     * @param height The height.
     */
    private void autoTileArea(int tx, int ty, int width, int height)
    {
        if (width > 0 && height > 0)
        {
            map.autoTile(tx, ty, width, height);
        }
    }

    /**
     * Sorts notifications by row then column, each cell reported once at most.
     *
     * @param notifications The notifications.
     * @param width The width of the map.
     * @return The sorted notifications.
     */
    static String sorted(String notifications, int width)
    {
        if (notifications.isEmpty())
        {
            return notifications;
        }
        final String[] parts = notifications.split(";");
        Arrays.sort(parts, Comparator.comparingInt(part ->
        {
            final String[] values = part.split(",");
            return Integer.parseInt(values[1]) * width + Integer.parseInt(values[0]);
        }));
        return String.join(";", parts) + ";";
    }

    /**
     * On 100 seeded random layers auto-tiled first, random places and destroys keep the map equal to the reference of
     * its filled cells; each place reports the placed cell first, then its changed neighbors from north clockwise.
     */
    @Test
    void testPlaceAndDestroy()
    {
        for (long seed = 0; seed < LAYERS; seed++)
        {
            final RandomSource random = new RandomSource(seed);
            final int width = 1 + random.nextInt(MAX_SIDE);
            final int height = 1 + random.nextInt(MAX_SIDE);
            final int[][] layer = BlobTiles.randomLayer(random, width, height);
            load(layer, null);
            map.autoTile();
            for (int step = 0; step < 20; step++)
            {
                final int tx = random.nextInt(width);
                final int ty = random.nextInt(height);
                if (random.nextBoolean())
                {
                    layer[ty][tx] = BlobTiles.PLAIN;
                    log.setLength(0);
                    map.place(tx, ty, BlobTiles.PLAIN);
                    assertPlaceOrder(tx, ty);
                }
                else
                {
                    layer[ty][tx] = TileMap.EMPTY;
                    map.destroy(tx, ty);
                }
                assertLayer(BlobTiles.reference(layer), seed);
            }
        }
    }

    /**
     * Asserts that the notifications of a place start with the placed cell, then follow the neighbors from north
     * clockwise, each at most once.
     *
     * @param tx The placed cell.
     * @param ty The placed cell.
     */
    private void assertPlaceOrder(int tx, int ty)
    {
        final int[] dx =
        {
            0, 0, 1, 1, 1, 0, -1, -1, -1
        };
        final int[] dy =
        {
            0, 1, 1, 0, -1, -1, -1, 0, 1
        };
        int last = -1;
        for (final String part : log.toString().split(";"))
        {
            if (!part.isEmpty())
            {
                final String[] values = part.split(",");
                final int x = Integer.parseInt(values[0]) - tx;
                final int y = Integer.parseInt(values[1]) - ty;
                int rank = 0;
                while (dx[rank] != x || dy[rank] != y)
                {
                    rank++;
                }
                assertTrue(rank > last, log::toString);
                last = rank;
            }
        }
    }

    /**
     * An area reports its changes by rows from the bottom one, each from the left; empty cells and cells without a
     * match stay; the cells outside the area are read as they are and not changed.
     */
    @Test
    void testAreaOrder()
    {
        map.getTileset().setAutoTileRules(SIDES);
        map.set(0, 0, 5);
        map.set(1, 0, 5);
        map.set(2, 0, 5);
        map.set(0, 1, 5);
        map.set(2, 1, 5);
        map.set(1, 2, 5);
        log.setLength(0);

        map.autoTile(0, 0, 2, 2);

        assertEquals("0,0,5,0;1,0,5,1;0,1,5,1;", log.toString());
        assertEquals(TileMap.EMPTY, map.get(1, 1));
        assertEquals(5, map.get(2, 0));
        assertEquals(5, map.get(2, 1));
        assertEquals(5, map.get(1, 2));
    }

    /**
     * A placed cell takes the tile of its rule in one change, then its neighbors change from north clockwise.
     */
    @Test
    void testPlaceOrder()
    {
        map.getTileset().setAutoTileRules(SIDES);
        map.set(1, 2, 5);
        map.set(2, 1, 5);
        map.set(1, 0, 5);
        map.set(0, 1, 5);
        map.set(0, 0, 5);
        log.setLength(0);

        map.place(1, 1, 6);

        assertEquals("1,1,-1,0;1,2,5,2;2,1,5,1;1,0,5,2;0,0,5,0;0,1,5,1;", log.toString());
    }

    /**
     * Without a match, the placed cell keeps the given tile; with rules giving the given tile, a full cell reports
     * nothing more.
     */
    @Test
    void testPlaceNoMatch()
    {
        map.getTileset().setAutoTileRules(new AutoTileRules.Builder().add(AutoTileRules.ALL, AutoTileRules.ALL, 9)
                                                                     .build());

        map.place(1, 1, 6);

        assertEquals(6, map.get(1, 1));
        assertEquals("1,1,-1,6;", log.toString());

        map.place(0, 0, 7);

        assertEquals(7, map.get(0, 0));
        assertEquals("1,1,-1,6;0,0,-1,7;", log.toString());
    }

    /**
     * Without rules, place is set and the auto-tiling changes nothing.
     */
    @Test
    void testNoRules()
    {
        map.set(0, 0, 5, TileOrientation.FLIP_HORIZONTAL);
        map.set(1, 0, 6);
        log.setLength(0);

        map.autoTile();
        map.autoTile(0, 0, 3, 3);

        assertEquals("", log.toString());
        assertEquals(TileOrientation.FLIP_HORIZONTAL, map.getOrientation(0, 0));

        map.place(0, 0, 5);

        assertEquals(5, map.get(0, 0));
        assertEquals(TileOrientation.NONE, map.getOrientation(0, 0));
        assertEquals(6, map.get(1, 0));
        assertEquals("0,0,5,5;", log.toString());
    }

    /**
     * A placed cell is upright, an oriented one with the same tile reported as a change of its orientation; a
     * neighbor whose tile is the one of its rule keeps its orientation and reports nothing.
     */
    @Test
    void testPlaceOrientation()
    {
        map.getTileset().setAutoTileRules(new AutoTileRules.Builder().add(0, 0, 3).build());
        map.set(1, 1, 3, TileOrientation.ROTATE_90);
        map.set(0, 1, 3, TileOrientation.FLIP_VERTICAL);
        log.setLength(0);

        map.place(1, 1, 3);

        assertEquals(TileOrientation.NONE, map.getOrientation(1, 1));
        assertEquals(TileOrientation.FLIP_VERTICAL, map.getOrientation(0, 1));
        assertEquals("1,1,3,3;", log.toString());
    }

    /**
     * The cells changed by the auto-tiling are solid at once when their tile is.
     */
    @Test
    void testCollision()
    {
        map.getTileset().setCollision(0, TileCollision.SOLID);
        map.getTileset().setAutoTileRules(SIDES);
        for (int ty = 0; ty < 3; ty++)
        {
            for (int tx = 0; tx < 3; tx++)
            {
                map.set(tx, ty, 5);
            }
        }
        final Box[] results = new Box[9];
        for (int i = 0; i < results.length; i++)
        {
            results[i] = new Box();
        }
        final Box all = new Box();
        all.set(1.5, 1.5, 3.0, 3.0);
        assertEquals(0, map.query(all, results));

        map.autoTile();

        assertEquals(9, map.query(all, results));
    }

    /**
     * An area is clipped to the map, the ends of the {@code int} range included.
     *
     * @param tx The left cell.
     * @param ty The bottom cell.
     * @param width The width.
     * @param height The height.
     * @param changed The changes.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-5, -5, 6, 6, '0,0,5,0;'",
        "2, 2, 2147483647, 2147483647, '2,2,5,0;'",
        "-1000, -1000, 2147483647, 2147483647, '0,0,5,0;1,0,5,0;2,0,5,0;0,1,5,0;1,1,5,0;2,1,5,0;"
                                              + "0,2,5,0;1,2,5,0;2,2,5,0;'",
        "1, -1, 1, 2, '1,0,5,0;'"
    })
    void testClipped(int tx, int ty, int width, int height, String changed)
    {
        map.getTileset().setAutoTileRules(SIDES);
        for (int y = 0; y < 3; y++)
        {
            for (int x = 0; x < 3; x++)
            {
                map.set(x, y, 5);
            }
        }
        log.setLength(0);

        map.autoTile(tx, ty, width, height);

        assertEquals(changed, log.toString());
    }

    /**
     * An area of a size under 1 by 1, or that does not overlap the map, is refused, nothing changed.
     */
    @Test
    void testAreaRefused()
    {
        map.getTileset().setAutoTileRules(SIDES);
        map.set(1, 1, 5);
        log.setLength(0);

        assertThrows(IllegalArgumentException.class, () -> map.autoTile(0, 0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> map.autoTile(0, 0, 1, -1));
        assertThrows(IllegalArgumentException.class, () -> map.autoTile(9, 9, 0, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> map.autoTile(3, 0, 1, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> map.autoTile(0, 3, 1, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> map.autoTile(-2, 0, 2, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> map.autoTile(0, -2, 1, 2));
        assertThrows(IndexOutOfBoundsException.class, () -> map.autoTile(Integer.MAX_VALUE, 0, Integer.MAX_VALUE, 1));
        assertThrows(IndexOutOfBoundsException.class,
                     () -> map.autoTile(Integer.MIN_VALUE, 0, Integer.MAX_VALUE, 1));

        assertEquals(5, map.get(1, 1));
        assertEquals("", log.toString());
    }

    /**
     * A placed cell outside the map, an empty tile or a tile outside the tileset is refused, nothing changed.
     */
    @Test
    void testPlaceRefused()
    {
        map.getTileset().setAutoTileRules(SIDES);

        assertThrows(IndexOutOfBoundsException.class, () -> map.place(3, 0, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> map.place(0, -1, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> map.place(-1, 0, TileMap.EMPTY));
        assertThrows(IllegalArgumentException.class, () -> map.place(0, 0, TileMap.EMPTY));
        assertThrows(IllegalArgumentException.class, () -> map.place(0, 0, BlobTiles.TILE_COUNT));
        assertThrows(IllegalArgumentException.class, () -> map.place(0, 0, -2));

        assertEquals(TileMap.EMPTY, map.get(0, 0));
        assertEquals("", log.toString());
    }

    /**
     * From the listener, the three operations are refused; on a closed map too.
     */
    @Test
    void testRefusedFromListenerAndClosed()
    {
        final int[] refused = new int[1];
        map.addTileChangedListener((tx, ty, oldTile, newTile) ->
        {
            assertThrows(IllegalStateException.class, () -> map.autoTile());
            assertThrows(IllegalStateException.class, () -> map.autoTile(0, 0, 1, 1));
            assertThrows(IllegalStateException.class, () -> map.place(0, 0, 1));
            refused[0]++;
        });
        map.set(2, 2, 5);

        assertEquals(1, refused[0]);
        assertEquals(TileMap.EMPTY, map.get(0, 0));

        map.close();

        assertThrows(IllegalStateException.class, () -> map.autoTile());
        assertThrows(IllegalStateException.class, () -> map.autoTile(-9, -9, 0, 0));
        assertThrows(IllegalStateException.class, () -> map.place(-1, 0, TileMap.EMPTY));
    }

    /**
     * An exception of the listener propagates, the map left as changed so far, and the map can change again.
     */
    @Test
    void testListenerException()
    {
        map.getTileset().setAutoTileRules(SIDES);
        for (int tx = 0; tx < 3; tx++)
        {
            map.set(tx, 0, 5);
        }
        final IllegalStateException failure = new IllegalStateException("listener");
        final TileChangedListener failing = (tx, ty, oldTile, newTile) ->
        {
            if (tx == 1)
            {
                throw failure;
            }
        };
        map.addTileChangedListener(failing);

        assertSame(failure, assertThrows(IllegalStateException.class, () -> map.autoTile()));

        assertEquals(1, map.get(0, 0));
        assertEquals(1, map.get(1, 0));
        assertEquals(5, map.get(2, 0));
        map.removeTileChangedListener(failing);
        map.autoTile();
        assertEquals(1, map.get(2, 0));
    }
}
