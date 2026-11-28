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

import java.lang.management.ManagementFactory;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.sun.management.ThreadMXBean;

/**
 * Allocation measure of the cell accesses of {@link TileMap}: {@code set}, {@code get}, {@code isEmpty} and
 * {@code clear} allocate nothing (REQ-MAP-003, ADR-0030, ADR-0086).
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
    /** Allocation tolerance, in bytes, over every measured round. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Creates the test.
     */
    TileMapAllocationTest()
    {
        super();
    }

    /**
     * One hundred rounds of set, get, isEmpty and clear over the 10,000 cells of a map allocate nothing, after a
     * warm-up round.
     */
    @Test
    void testCellAccessesAllocateNothing()
    {
        final ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(2, 2, new int[TILE_COUNT]).write());
        final ImageCache cache = new ImageCache(new Resources(provider), new RecordingBackend());
        final SheetGroup group = new SheetGroup(cache);
        group.add(TILES, IMAGE, new SheetGrid(1, 1));
        final TileMap map = new TileMap(group, TILES, SIZE, SIZE);
        long total = round(map);

        final long before = bean.getCurrentThreadAllocatedBytes();
        for (int r = 0; r < ROUNDS; r++)
        {
            total += round(map);
        }
        final long allocated = bean.getCurrentThreadAllocatedBytes() - before;

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals((ROUNDS + 1L) * SIZE * SIZE * (TILE_COUNT - 1) / 2, total);
        map.close();
        group.release();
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
