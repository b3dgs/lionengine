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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.AutoTileRules;

/**
 * Runs {@link TerrainTransitionsExample} on a tileset image built in memory (REQ-DOC-001, REQ-MAP-018).
 */
final class TerrainTransitionsExampleTest
{
    /**
     * Creates the test.
     */
    TerrainTransitionsExampleTest()
    {
        super();
    }

    /**
     * The first auto-tiling shapes the mud and the water, the second changes nothing; the path shapes its cells;
     * some puddles stay; the mud is full beside the water and the water draws the bank; the frame draws every cell.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(TerrainTransitionsExample.TILES_IMAGE))
        {
            output.write(PngWriter.rgba(160, 160, new int[160 * 160]).write());
        }

        final TerrainTransitionsExample.Result result = TerrainTransitionsExample.run(new Resources(memory),
                                                                                      new RecordingBackend());

        final AutoTileRules rules = PondTiles.createRules();
        assertTrue(result.tiled() > 40, result::toString);
        assertEquals(0, result.again());
        assertTrue(result.path() >= 5, result::toString);
        assertTrue(result.kept() > 0, result::toString);
        assertEquals(PondTiles.MUD_FULL, result.bank());
        final int bank = AutoTileRules.ALL & ~(AutoTileRules.SOUTH_WEST | AutoTileRules.WEST | AutoTileRules.NORTH_WEST);
        assertEquals(rules.match(PondTiles.WATER, bank), result.shore());
        assertEquals(TerrainTransitionsExample.WIDTH * TerrainTransitionsExample.HEIGHT, result.commands());
    }

    /**
     * The rules hold two terrains of 47 shapes each, the mud joining the water and not the reverse, the puddle a
     * variant of full mud, and the grass of no terrain.
     */
    @Test
    void testRules()
    {
        final AutoTileRules rules = PondTiles.createRules();

        assertEquals(LakeTiles.SHAPES * 2, rules.size());
        assertTrue(rules.joins(PondTiles.MUD, PondTiles.WATER));
        assertFalse(rules.joins(PondTiles.WATER, PondTiles.MUD));
        assertEquals(PondTiles.MUD_FULL, rules.match(PondTiles.MUD, AutoTileRules.ALL));
        assertEquals(PondTiles.WATER_FULL, rules.match(PondTiles.WATER, AutoTileRules.ALL));
        assertEquals(PondTiles.MUD_FULL, rules.getBaseTile(PondTiles.PUDDLE));
        assertEquals(PondTiles.MUD, rules.getTerrain(PondTiles.PUDDLE));
        assertEquals(AutoTileRules.NO_TERRAIN, rules.getTerrain(PondTiles.GRASS + 1));
        assertTrue(PondTiles.WATER_FULL < PondTiles.TILE_COUNT);
    }
}
