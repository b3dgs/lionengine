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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Allocation measure of the cell accesses, the destruction, the auto-tiling, the rendering and the shape query of
 * {@link TileMap}: {@code set}, {@code get}, {@code isEmpty}, {@code clear}, {@code destroy} with its neighbor updates
 * and a listener, {@code autoTile} and {@code place}, {@code render} and {@code query} allocate nothing (REQ-MAP-003,
 * REQ-MAP-005, REQ-MAP-006, REQ-MAP-007, REQ-MAP-008, REQ-MAP-016, ADR-0030, ADR-0086, ADR-0087, ADR-0089, ADR-0090,
 * ADR-0275).
 */
final class TileMapAllocationTest
{
    /** Key of the tileset image. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/ground.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/ground.tsj");
    /** Width and height of the map, in tiles. */
    private static final int SIZE = 100;
    /** Number of tiles of the tileset. */
    private static final int TILE_COUNT = 4;
    /** Measured rounds over every cell. */
    private static final int ROUNDS = 100;
    /** Measured frames of the rendering. */
    private static final int FRAMES = 1000;
    /** Width of the rendered rectangle in pixels: 20 tiles of 1 pixel, 22 columns with the margin. */
    private static final int VIEW_WIDTH = 20;
    /** Height of the rendered rectangle in pixels: 15 tiles of 1 pixel, 17 rows with the margin. */
    private static final int VIEW_HEIGHT = 15;
    /** Measured shape queries. */
    private static final int QUERIES = 10_000;
    /** Allocation tolerance, in bytes, over every measured round. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Pattern of the terrain rounds: plain mud, plain water, grass, empty, plain mud. */
    private static final int[] TERRAIN_PATTERN =
    {
        TerrainTiles.MUD_FIRST + TerrainTiles.FULL,
        TerrainTiles.WATER_FIRST + TerrainTiles.FULL,
        TerrainTiles.GRASS,
        TileMap.EMPTY,
        TerrainTiles.MUD_FIRST + TerrainTiles.FULL
    };

    /**
     * Creates the test.
     */
    TileMapAllocationTest()
    {
        super();
    }

    /**
     * One hundred rounds of set, get, isEmpty and clear over the 10,000 cells of a map allocate nothing, measured in
     * steady state by {@link AllocationMeasure}, after a warm-up round.
     */
    @Test
    void testCellAccessesAllocateNothing()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(2, 2, new int[TILE_COUNT]).write());
        final ImageCache cache = new ImageCache(new Resources(provider), new RecordingBackend());
        final SheetGroup group = new SheetGroup(cache);
        group.add(TILES, IMAGE, new SheetGrid(1, 1));
        final TileMap map = new TileMap(group, TILES, SIZE, SIZE);
        final long[] total = new long[1];
        round(map);

        final long allocated = AllocationMeasure.steadyState(() -> total[0] = rounds(map), ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals((long) ROUNDS * SIZE * SIZE * (TILE_COUNT - 1) / 2, total[0]);
        map.close();
        group.release();
    }

    /**
     * One thousand frames rendering a scrolling rectangle of a full map into a command buffer that fits the frame
     * allocate nothing, measured in steady state by {@link AllocationMeasure}, after a warm-up frame.
     */
    @Test
    void testRenderAllocatesNothing()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(2, 2, new int[TILE_COUNT]).write());
        final ImageCache cache = new ImageCache(new Resources(provider), new RecordingBackend());
        final SheetGroup group = new SheetGroup(cache);
        group.add(TILES, IMAGE, new SheetGrid(1, 1));
        final TileMap map = new TileMap(group, TILES, SIZE, SIZE);
        round(map);
        for (int ty = 0; ty < SIZE; ty++)
        {
            for (int tx = 0; tx < SIZE; tx++)
            {
                map.set(tx, ty, (tx + ty) % TILE_COUNT);
            }
        }
        final CommandBuffer commands = new CommandBuffer(VIEW_WIDTH, VIEW_HEIGHT, 1);
        final long[] total = new long[1];
        frame(map, commands, 0);

        final long allocated = AllocationMeasure.steadyState(() -> total[0] = frames(map, commands),
                                                             ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals((long) FRAMES * (VIEW_WIDTH + 2) * (VIEW_HEIGHT + 2), total[0]);
        map.close();
        group.release();
    }

    /**
     * Ten thousand shape queries of a moving area over a map of solid and empty tiles, with a placement that is not
     * the default, allocate nothing, measured in steady state by {@link AllocationMeasure}, after a warm-up query.
     */
    @Test
    void testQueryAllocatesNothing()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(2, 2, new int[TILE_COUNT]).write());
        final ImageCache cache = new ImageCache(new Resources(provider), new RecordingBackend());
        final SheetGroup group = new SheetGroup(cache);
        group.add(TILES, IMAGE, new SheetGrid(1, 1));
        final TileMap map = new TileMap(group, TILES, SIZE, SIZE);
        round(map);
        for (int ty = 0; ty < SIZE; ty++)
        {
            for (int tx = 0; tx < SIZE; tx++)
            {
                map.set(tx, ty, (tx + ty) % TILE_COUNT);
            }
        }
        map.getTileset().setCollision(0, TileCollision.SOLID);
        map.getTileset().setCollision(2, TileCollision.SOLID);
        map.setPlacement(-3.0, 2.0, 0.5);
        final Box area = new Box();
        final Box[] results =
        {
            new Box(), new Box(), new Box(), new Box()
        };
        final long[] total = new long[1];
        query(map, area, results, 0);

        final long allocated = AllocationMeasure.steadyState(() -> total[0] = queries(map, area, results),
                                                             ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        // An area of 2 by 2 cells inside the map, half of them solid.
        assertEquals(QUERIES * 2L, total[0]);
        map.close();
        group.release();
    }

    /**
     * Runs the measured rounds over every cell.
     *
     * @param map The map.
     * @return The sum of the tiles read by the rounds.
     */
    private static long rounds(TileMap map)
    {
        long total = 0L;
        for (int r = 0; r < ROUNDS; r++)
        {
            total += round(map);
        }
        return total;
    }

    /**
     * Renders the measured frames.
     *
     * @param map The map.
     * @param commands The command buffer.
     * @return The number of entries of the frames.
     */
    private static long frames(TileMap map, CommandBuffer commands)
    {
        long total = 0L;
        for (int f = 1; f <= FRAMES; f++)
        {
            total += frame(map, commands, f);
        }
        return total;
    }

    /**
     * Runs the measured shape queries.
     *
     * @param map The map, placed at {@code (-3, 2)} with cells of 0.5 m.
     * @param area The area, moved.
     * @param results The results.
     * @return The number of found cells.
     */
    private static long queries(TileMap map, Box area, Box[] results)
    {
        long total = 0L;
        for (int q = 1; q <= QUERIES; q++)
        {
            total += query(map, area, results, q);
        }
        return total;
    }

    /**
     * Queries an area of 2 by 2 cells moving over the map.
     *
     * @param map The map, placed at {@code (-3, 2)} with cells of 0.5 m.
     * @param area The area, moved.
     * @param results The results.
     * @param step The step of the move.
     * @return The number of found cells.
     */
    private static int query(TileMap map, Box area, Box[] results, int step)
    {
        final int cell = step % (SIZE - 2);
        area.set(-3.0 + (cell + 1) * 0.5, 2.0 + (cell + 1) * 0.5, 1.0, 1.0);
        return map.query(area, results);
    }

    /**
     * One hundred rounds that fill a map and destroy every cell, with auto-tiling rules and a listener that allocates
     * nothing, allocate nothing, measured in steady state by {@link AllocationMeasure}, after a warm-up round.
     */
    @Test
    void testDestroyAllocatesNothing()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(2, 2, new int[TILE_COUNT]).write());
        final ImageCache cache = new ImageCache(new Resources(provider), new RecordingBackend());
        final SheetGroup group = new SheetGroup(cache);
        group.add(TILES, IMAGE, new SheetGrid(1, 1));
        final TileMap map = new TileMap(group, TILES, SIZE, SIZE);
        map.getTileset()
           .setAutoTileRules(new AutoTileRules.Builder().add(0, AutoTileRules.NORTH, 1)
                                                        .add(0, AutoTileRules.SOUTH, 2)
                                                        .add(AutoTileRules.ALL, AutoTileRules.ALL, 0)
                                                        .add(0, 0, 3)
                                                        .build());
        // Number of notifications, and the sum of the tile changes: every cell starts and ends empty.
        final long[] notified = new long[2];
        map.setTileChangedListener((tx, ty, oldTile, newTile) ->
        {
            notified[0]++;
            notified[1] += newTile - oldTile;
        });
        destroyRound(map);

        final long allocated = AllocationMeasure.steadyState(() -> destroyRounds(map, notified),
                                                             ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(notified[0] > 2L * ROUNDS * SIZE * SIZE, () -> "Notifications: " + notified[0]);
        assertEquals(0L, notified[1]);
        map.close();
        group.release();
    }

    /**
     * One hundred rounds that fill a map with a pattern, auto-tile it whole and by areas and place a row of cells,
     * with the 47 shape rules and a listener that allocates nothing, allocate nothing, measured in steady state by
     * {@link AllocationMeasure}, after a warm-up round (REQ-MAP-016, ADR-0275).
     */
    @Test
    void testAutoTileAllocatesNothing()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(8, 6, new int[BlobTiles.TILE_COUNT]).write());
        final ImageCache cache = new ImageCache(new Resources(provider), new RecordingBackend());
        final SheetGroup group = new SheetGroup(cache);
        group.add(TILES, IMAGE, new SheetGrid(1, 1));
        final TileMap map = new TileMap(group, TILES, SIZE, SIZE);
        map.getTileset().setAutoTileRules(BlobTiles.createRules());
        final long[] notified = new long[1];
        map.setTileChangedListener((tx, ty, oldTile, newTile) -> notified[0]++);
        autoTileRound(map);

        final long allocated = AllocationMeasure.steadyState(() -> autoTileRounds(map, notified),
                                                             ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(notified[0] > (long) ROUNDS * SIZE * SIZE / 2, () -> "Notifications: " + notified[0]);
        map.close();
        group.release();
    }

    /**
     * One hundred rounds that fill a map with mud, water, grass and empty cells, auto-tile it whole and by areas and
     * place a row of cells, with the rules of two terrains joined one way and a listener that allocates nothing,
     * allocate nothing, measured in steady state by {@link AllocationMeasure}, after a warm-up round (REQ-MAP-018,
     * ADR-0318).
     */
    @Test
    void testTerrainAutoTileAllocatesNothing()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(16, 8, new int[TerrainTiles.TILE_COUNT]).write());
        final ImageCache cache = new ImageCache(new Resources(provider), new RecordingBackend());
        final SheetGroup group = new SheetGroup(cache);
        group.add(TILES, IMAGE, new SheetGrid(1, 1));
        final TileMap map = new TileMap(group, TILES, SIZE, SIZE);
        map.getTileset().setAutoTileRules(TerrainTiles.createRules(true, false));
        final long[] notified = new long[1];
        map.setTileChangedListener((tx, ty, oldTile, newTile) -> notified[0]++);
        terrainRound(map);

        final long allocated = AllocationMeasure.steadyState(() -> terrainRounds(map, notified),
                                                             ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(notified[0] > (long) ROUNDS * SIZE * SIZE / 2, () -> "Notifications: " + notified[0]);
        map.close();
        group.release();
    }

    /**
     * Runs the measured terrain rounds, with the notification counter reset first.
     *
     * @param map The map.
     * @param notified The notification count, reset then updated by the rounds.
     */
    private static void terrainRounds(TileMap map, long[] notified)
    {
        notified[0] = 0L;
        for (int r = 0; r < ROUNDS; r++)
        {
            terrainRound(map);
        }
    }

    /**
     * Fills the map with a pattern of plain mud, plain water, grass and empty cells, auto-tiles it whole and by areas
     * of 10 by 10 cells, then places a row of water.
     *
     * @param map The map.
     */
    private static void terrainRound(TileMap map)
    {
        for (int ty = 0; ty < SIZE; ty++)
        {
            for (int tx = 0; tx < SIZE; tx++)
            {
                map.set(tx, ty, TERRAIN_PATTERN[(tx * 7 + ty * 3) % TERRAIN_PATTERN.length]);
            }
        }
        map.autoTile();
        for (int ty = 0; ty < SIZE; ty += 10)
        {
            for (int tx = 0; tx < SIZE; tx += 10)
            {
                map.autoTile(tx, ty, 10, 10);
            }
        }
        for (int tx = 0; tx < SIZE; tx++)
        {
            map.place(tx, SIZE / 2, TerrainTiles.WATER_FIRST + TerrainTiles.FULL);
        }
    }

    /**
     * Runs the measured auto-tiling rounds, with the notification counter reset first.
     *
     * @param map The map.
     * @param notified The notification count, reset then updated by the rounds.
     */
    private static void autoTileRounds(TileMap map, long[] notified)
    {
        notified[0] = 0L;
        for (int r = 0; r < ROUNDS; r++)
        {
            autoTileRound(map);
        }
    }

    /**
     * Fills the map with a pattern of plain and empty cells, auto-tiles it whole and by areas of 10 by 10 cells, then
     * places a row of cells.
     *
     * @param map The map.
     */
    private static void autoTileRound(TileMap map)
    {
        for (int ty = 0; ty < SIZE; ty++)
        {
            for (int tx = 0; tx < SIZE; tx++)
            {
                map.set(tx, ty, (tx * 7 + ty * 3) % 5 == 0 ? TileMap.EMPTY : BlobTiles.PLAIN);
            }
        }
        map.autoTile();
        for (int ty = 0; ty < SIZE; ty += 10)
        {
            for (int tx = 0; tx < SIZE; tx += 10)
            {
                map.autoTile(tx, ty, 10, 10);
            }
        }
        for (int tx = 0; tx < SIZE; tx++)
        {
            map.place(tx, SIZE / 2, BlobTiles.PLAIN);
        }
    }

    /**
     * Runs the measured destroy rounds, with the notification counters reset first.
     *
     * @param map The map, empty.
     * @param notified The notification count and the sum of the tile changes, reset then updated by the rounds.
     */
    private static void destroyRounds(TileMap map, long[] notified)
    {
        notified[0] = 0L;
        notified[1] = 0L;
        for (int r = 0; r < ROUNDS; r++)
        {
            destroyRound(map);
        }
    }

    /**
     * Fills every cell with tile {@code 0}, then destroys every cell.
     *
     * @param map The map, empty.
     */
    private static void destroyRound(TileMap map)
    {
        for (int ty = 0; ty < SIZE; ty++)
        {
            for (int tx = 0; tx < SIZE; tx++)
            {
                map.set(tx, ty, 0);
            }
        }
        for (int ty = 0; ty < SIZE; ty++)
        {
            for (int tx = 0; tx < SIZE; tx++)
            {
                map.destroy(tx, ty);
            }
        }
    }

    /**
     * Renders one frame: clears the buffer and renders a rectangle that scrolls by one pixel per frame.
     *
     * @param map The map.
     * @param commands The command buffer.
     * @param frame The frame number.
     * @return The number of entries of the frame.
     */
    private static long frame(TileMap map, CommandBuffer commands, int frame)
    {
        commands.clear();
        final int offset = 1 + frame % (SIZE - VIEW_WIDTH - 2);
        map.render(commands, offset, offset, VIEW_WIDTH, VIEW_HEIGHT);
        return commands.size();
    }

    /**
     * Sets every cell, reads it back, then clears every other cell.
     *
     * @param map The map.
     * @return The sum of the tiles read.
     */
    private static long round(TileMap map)
    {
        long sum = 0L;
        for (int ty = 0; ty < SIZE; ty++)
        {
            for (int tx = 0; tx < SIZE; tx++)
            {
                map.set(tx, ty, (tx + ty) % TILE_COUNT);
                sum += map.get(tx, ty);
                if ((tx & 1) == 0 && !map.isEmpty(tx, ty))
                {
                    map.clear(tx, ty);
                }
            }
        }
        return sum;
    }
}
