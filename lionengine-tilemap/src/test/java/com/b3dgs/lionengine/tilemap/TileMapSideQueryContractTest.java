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
import com.b3dgs.lionengine.physics.SideQuery;
import com.b3dgs.lionengine.physics.SideQueryContract;
import com.b3dgs.lionengine.physics.SidedBox;
import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Binds the {@link SideQuery} contract suite of the {@code physics} test JAR to the side query of {@link TileMap}
 * ({@code map::querySides}): a map of 8 by 8 cells at the default placement (origin {@code (0, 0)}, 1 m per tile), its
 * tile {@code 0} solid, its tile {@code 1} one-way and the tile {@code 1 + sides} sided with each mask of
 * {@link TileSides}, the cells of the suite set to their tile, mirrored left to right on every other column with the
 * tile of the mirrored sides, and the other cells to the solid and the one-way tiles in turn, so that those cells are
 * checked to be left out (REQ-MAP-021, ADR-0045, ADR-0424).
 */
final class TileMapSideQueryContractTest extends SideQueryContract
{
    /** Key of the tileset image: 17 by 1 tiles of 1 pixel. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/walls.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/walls.tsj");
    /** Columns and rows of the suite. */
    private static final int SIZE = 8;
    /** Tiles of the tileset. */
    private static final int TILE_COUNT = 17;
    /** The solid tile. */
    private static final int ROCK = 0;
    /** The one-way tile. */
    private static final int PLANK = 1;

    /**
     * Creates the test.
     */
    TileMapSideQueryContractTest()
    {
        super();
    }

    @Override
    protected SideQuery create(SidedBox... boxes)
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
        for (int sides = TileSides.LEFT; sides <= TileSides.ALL; sides++)
        {
            tileset.setSides(PLANK + sides, sides);
        }
        for (int ty = 0; ty < SIZE; ty++)
        {
            for (int tx = 0; tx < SIZE; tx++)
            {
                map.set(tx, ty, (tx + ty) % 2 == 0 ? ROCK : PLANK);
            }
        }
        for (final SidedBox box : boxes)
        {
            final int tx = (int) Math.floor(box.getMinX());
            final int ty = (int) Math.floor(box.getMinY());
            if (tx % 2 == 0)
            {
                map.set(tx, ty, PLANK + box.getSides());
            }
            else
            {
                map.set(tx, ty, PLANK + TileSides.flipHorizontal(box.getSides()), TileOrientation.FLIP_HORIZONTAL);
            }
        }
        return map::querySides;
    }
}
