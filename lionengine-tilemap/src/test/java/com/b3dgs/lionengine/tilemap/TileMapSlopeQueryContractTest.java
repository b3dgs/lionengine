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

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.SlopeQuery;
import com.b3dgs.lionengine.physics.SlopeQueryContract;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Binds the {@link SlopeQuery} contract suite of the {@code physics} test JAR to the slope query of {@link TileMap}
 * ({@code map::querySlopes}): a map of 8 by 8 cells at the default placement (origin {@code (0, 0)}, 1 m per tile),
 * its tile {@code 0} solid, its tile {@code 1} one-way and one slope tile per pair of heights of the suite from tile
 * {@code 2} on, the slopes of the suite set to their tile and the other cells to the solid and the one-way tiles in
 * turn, so that those cells are checked to be left out (REQ-MAP-014, ADR-0045, ADR-0240).
 */
final class TileMapSlopeQueryContractTest extends SlopeQueryContract
{
    /** Key of the tileset image: 10 by 1 tiles of 1 pixel. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/hills.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/hills.tsj");
    /** Columns and rows of the suite. */
    private static final int SIZE = 8;
    /** Tiles of the tileset. */
    private static final int TILE_COUNT = 10;
    /** The solid tile. */
    private static final int ROCK = 0;
    /** The one-way tile. */
    private static final int PLANK = 1;
    /** The first slope tile. */
    private static final int FIRST_SLOPE = 2;

    /**
     * Creates the test.
     */
    TileMapSlopeQueryContractTest()
    {
        super();
    }

    /**
     * Returns the slope tile of a pair of heights, made a slope on first use.
     *
     * @param tileset The tileset.
     * @param slope The slope giving the heights.
     * @param used The number of slope tiles made so far.
     * @return The tile, or {@code -used - 1} once a new tile was made for the pair.
     */
    private static int findTile(Tileset tileset, Slope slope, int used)
    {
        for (int tile = FIRST_SLOPE; tile < FIRST_SLOPE + used; tile++)
        {
            if (tileset.getSlopeLeft(tile) == slope.getLeft() && tileset.getSlopeRight(tile) == slope.getRight())
            {
                return tile;
            }
        }
        tileset.setSlope(FIRST_SLOPE + used, slope.getLeft(), slope.getRight());
        return -used - 1;
    }

    @Override
    protected SlopeQuery create(Slope... slopes)
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(TILE_COUNT, 1, new int[TILE_COUNT]).write());
        final SheetGroup group = new SheetGroup(new ImageCache(new Resources(provider), new RecordingBackend()));
        group.add(TILES, IMAGE, new SheetGrid(1, 1));
        final TileMap map = new TileMap(group, TILES, SIZE, SIZE);
        group.release();
        final Tileset tileset = map.getTileset();
        tileset.setCollision(ROCK, TileCollision.SOLID);
        tileset.setCollision(PLANK, TileCollision.ONE_WAY);
        for (int ty = 0; ty < SIZE; ty++)
        {
            for (int tx = 0; tx < SIZE; tx++)
            {
                map.set(tx, ty, (tx + ty) % 2 == 0 ? ROCK : PLANK);
            }
        }
        int used = 0;
        for (final Slope slope : slopes)
        {
            int tile = findTile(tileset, slope, used);
            if (tile < 0)
            {
                tile = FIRST_SLOPE + used;
                used++;
            }
            map.set((int) Math.floor(slope.getMinX()), (int) Math.floor(slope.getMinY()), tile);
        }
        return map::querySlopes;
    }
}
