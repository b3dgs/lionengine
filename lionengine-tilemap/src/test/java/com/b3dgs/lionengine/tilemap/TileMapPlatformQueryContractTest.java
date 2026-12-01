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
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.physics.ShapeQueryContract;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Binds the {@link ShapeQuery} contract suite of the {@code physics} test JAR to the platform query of
 * {@link TileMap} ({@code map::queryPlatforms}): a map of 8 by 8 cells at the default placement (origin {@code (0, 0)},
 * 1 m per tile), its tile {@code 2} one-way and its tile {@code 1} solid, the shapes of the suite set to tile
 * {@code 2} and every other cell to tile {@code 1}, so that the solid cells are checked to be left out (REQ-MAP-009,
 * ADR-0045, ADR-0083, ADR-0130).
 */
final class TileMapPlatformQueryContractTest extends ShapeQueryContract
{
    /** Key of the tileset image: 3 by 1 tiles of 1 pixel. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/ground.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/ground.tsj");
    /** Columns and rows of the suite. */
    private static final int SIZE = 8;
    /** The solid tile. */
    private static final int ROCK = 1;
    /** The one-way tile. */
    private static final int PLANK = 2;

    /**
     * Creates the test.
     */
    TileMapPlatformQueryContractTest()
    {
        super();
    }

    @Override
    protected ShapeQuery create(Box... solids)
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(3, 1, new int[3]).write());
        final SheetGroup group = new SheetGroup(new ImageCache(new Resources(provider), new RecordingBackend()));
        group.add(TILES, IMAGE, new SheetGrid(1, 1));
        final TileMap map = new TileMap(group, TILES, SIZE, SIZE);
        group.release();
        map.getTileset().setCollision(ROCK, TileCollision.SOLID);
        map.getTileset().setCollision(PLANK, TileCollision.ONE_WAY);
        for (int ty = 0; ty < SIZE; ty++)
        {
            for (int tx = 0; tx < SIZE; tx++)
            {
                map.set(tx, ty, ROCK);
            }
        }
        for (final Box solid : solids)
        {
            map.set((int) Math.floor(solid.getX()), (int) Math.floor(solid.getY()), PLANK);
        }
        return map::queryPlatforms;
    }
}
