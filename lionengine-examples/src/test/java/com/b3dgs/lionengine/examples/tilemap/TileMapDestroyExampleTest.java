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
 * Runs {@link TileMapDestroyExample} on a tileset image built in memory (REQ-DOC-001, REQ-MAP-006, REQ-MAP-007).
 */
final class TileMapDestroyExampleTest
{
    /**
     * Creates the test.
     */
    TileMapDestroyExampleTest()
    {
        super();
    }

    /**
     * Destroying the middle tile empties it, turns its west neighbor into a right end and its east neighbor into a
     * left end, reports three changes, and the frame draws the four remaining tiles.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(TileMapDestroyExample.TILES_IMAGE))
        {
            output.write(PngWriter.rgba(48, 16, new int[48 * 16]).write());
        }

        final TileMapDestroyExample.Result result = TileMapDestroyExample.run(new Resources(memory),
                                                                              new RecordingBackend());

        assertEquals(3, result.changes());
        assertEquals(PlatformTiles.RIGHT_END, result.west());
        assertEquals(PlatformTiles.LEFT_END, result.east());
        assertTrue(result.hole());
        assertEquals(4, result.commands());
    }

    /**
     * The rules give the middle tile between two tiles, and the ends next to a hole; corners do not matter.
     */
    @Test
    void testRules()
    {
        final AutoTileRules rules = PlatformTiles.createRules();

        assertEquals(PlatformTiles.MIDDLE, rules.match(AutoTileRules.EAST | AutoTileRules.WEST));
        assertEquals(PlatformTiles.LEFT_END, rules.match(AutoTileRules.EAST | AutoTileRules.NORTH_WEST));
        assertEquals(PlatformTiles.RIGHT_END, rules.match(AutoTileRules.WEST | AutoTileRules.SOUTH));
        assertEquals(AutoTileRules.NO_MATCH, rules.match(AutoTileRules.NORTH));
    }
}
