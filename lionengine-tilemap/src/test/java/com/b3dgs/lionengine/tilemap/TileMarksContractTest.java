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
import com.b3dgs.lionengine.physics.MarkQuery;
import com.b3dgs.lionengine.physics.MarkQueryContract;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Binds the {@link MarkQuery} contract suite of the {@code physics} test JAR to {@link TileMarks}: a map of the size of
 * the suite at the default placement (origin {@code (0, 0)}, 1 m per tile), whose tile {@code 0} carries the mark
 * {@code 0} and tile {@code 1} none; a cell with the mark {@code 0} holds the tile {@code 0}, the other cells the tile
 * {@code 1} or nothing in turn, and the own marks of each cell are its other marks, so that the marks of a cell are
 * checked to be its own marks and those of its tile (REQ-MAP-023, ADR-0045, ADR-0424).
 */
final class TileMarksContractTest extends MarkQueryContract
{
    /** Key of the tileset image: 2 by 1 tiles of 1 pixel. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/marked.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/marked.tsj");
    /** Tiles of the tileset. */
    private static final int TILE_COUNT = 2;
    /** The tile carrying the mark 0. */
    private static final int MARKED = 0;
    /** The tile without marks. */
    private static final int PLAIN = 1;

    /**
     * Creates the test.
     */
    TileMarksContractTest()
    {
        super();
    }

    @Override
    protected MarkQuery create(int columns, int rows, int... marks)
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(TILE_COUNT, 1, new int[TILE_COUNT]).write());
        final SheetGroup group = new SheetGroup(new ImageCache(new Resources(provider), new RecordingBackend()));
        group.add(TILES, IMAGE, new SheetGrid(1, 1));
        final TileMap map = new TileMap(group, TILES, columns, rows);
        group.release();
        map.getTileset().setMarks(MARKED, 1);
        final TileMarks result = new TileMarks(map);
        for (int ty = 0; ty < rows; ty++)
        {
            for (int tx = 0; tx < columns; tx++)
            {
                final int cell = marks[ty * columns + tx];
                if ((cell & 1) != 0)
                {
                    map.set(tx, ty, MARKED);
                }
                else if ((tx + ty) % 2 == 0)
                {
                    map.set(tx, ty, PLAIN);
                }
                result.set(tx, ty, cell & ~1);
            }
        }
        return result;
    }
}
