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

import java.io.IOException;
import java.io.OutputStream;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.AutoTileRules;

/**
 * Runs {@link AutoTileAreaExample} on a tileset image built in memory (REQ-DOC-001, REQ-MAP-016).
 */
final class AutoTileAreaExampleTest
{
    /**
     * Creates the test.
     */
    AutoTileAreaExampleTest()
    {
        super();
    }

    /**
     * The first auto-tiling changes every water cell, the second none; the channel joins the lake; the island changes
     * itself and its 8 neighbors, the one north of it becoming a shore open to the south; the frame draws the water.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(AutoTileAreaExample.TILES_IMAGE))
        {
            output.write(PngWriter.rgba(128, 96, new int[128 * 96]).write());
        }

        final AutoTileAreaExample.Result result = AutoTileAreaExample.run(new Resources(memory),
                                                                          new RecordingBackend());

        assertTrue(result.lake() > 60, () -> "Lake: " + result.lake());
        assertEquals(result.lake(), result.tiled());
        assertEquals(0, result.again());
        assertTrue(result.channel() >= 4, () -> "Channel: " + result.channel());
        assertEquals(9, result.island());
        assertEquals(LakeTiles.createRules().match(AutoTileRules.ALL & ~AutoTileRules.SOUTH), result.north());
        assertEquals(result.lake() + 3, result.commands());
    }

    /**
     * The rules give 47 shapes: open water last, a cell with only its north and south neighbors a shape of its own
     * whatever its corners, and every mask one shape.
     */
    @Test
    void testRules()
    {
        final AutoTileRules rules = LakeTiles.createRules();

        assertEquals(LakeTiles.SHAPES, rules.size());
        assertEquals(LakeTiles.OPEN_WATER, rules.match(AutoTileRules.ALL));
        final int sides = AutoTileRules.NORTH | AutoTileRules.SOUTH;
        assertEquals(rules.match(sides), rules.match(sides | AutoTileRules.NORTH_EAST | AutoTileRules.SOUTH_WEST));
        for (int mask = 0; mask <= AutoTileRules.ALL; mask++)
        {
            final int tile = rules.match(mask);
            assertTrue(tile >= 0 && tile < LakeTiles.SHAPES, () -> "Tile: " + tile);
        }
    }
}
