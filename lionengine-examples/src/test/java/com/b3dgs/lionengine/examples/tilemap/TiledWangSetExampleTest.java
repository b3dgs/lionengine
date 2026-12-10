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
package com.b3dgs.lionengine.examples.tilemap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link TiledWangSetExample}: the packaged Tiled map loaded with the terrain rules of the wang set of its
 * tileset, its painting kept by the auto-tiling, the canal shaped (REQ-MAP-019, REQ-MAP-018, REQ-DOC-001).
 */
final class TiledWangSetExampleTest
{
    /** Tile of the north row of the canal: water at the bottom-right and bottom-left corners, bits 1 and 2. */
    private static final int NORTH_SHORE = 6;
    /** Tile of the south row of the canal: water at the top-right and top-left corners, bits 0 and 3. */
    private static final int SOUTH_SHORE = 9;

    /**
     * Creates the test.
     */
    TiledWangSetExampleTest()
    {
        super();
    }

    /**
     * 32 rules read; the auto-tiling changes no cell of the painted map and keeps its six cells of waves; the canal
     * changes at least its twelve cells, its north row shows the shore to the north, its south row the shore to the
     * south, the bank of the lake opens to it; the frame draws the 240 cells.
     */
    @Test
    void testRun()
    {
        final Resources resources = TiledWangSetExample.createResources();
        final ImageCache cache = new ImageCache(resources, new RecordingBackend());

        final TiledWangSetExample.Result result = TiledWangSetExample.run(resources, cache);

        assertEquals(32, result.rules());
        assertEquals(0, result.tiled());
        assertEquals(6, result.waves());
        assertTrue(result.canal() >= 12, result::toString);
        assertEquals(NORTH_SHORE, result.north());
        assertEquals(SOUTH_SHORE, result.south());
        assertEquals(NORTH_SHORE, result.bank());
        assertEquals(240, result.commands());
        assertEquals(0, cache.size());
    }
}
