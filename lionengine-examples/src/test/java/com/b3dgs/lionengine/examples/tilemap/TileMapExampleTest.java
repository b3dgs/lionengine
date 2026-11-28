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

/**
 * Runs {@link TileMapExample} on a tileset image built in memory (REQ-DOC-001, REQ-MAP-001, REQ-MAP-003).
 */
final class TileMapExampleTest
{
    /**
     * Creates the test.
     */
    TileMapExampleTest()
    {
        super();
    }

    /**
     * The map holds the ground but the hole and the platform, its tile size is the cell size of the tileset, and the
     * tileset stays cached until the map is closed after the scene released its handle.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(TileMapExample.TILES_IMAGE))
        {
            output.write(PngWriter.rgba(32, 16, new int[32 * 16]).write());
        }

        final TileMapExample.Result result = TileMapExample.run(new Resources(memory), new RecordingBackend());

        assertEquals(16, result.tileWidth());
        assertEquals(TileMapExample.WIDTH - 1 + 4, result.tiles());
        assertEquals(TileMapExample.PLATFORM, result.platform());
        assertTrue(result.hole());
        assertEquals(1, result.cachedAfterScene());
        assertEquals(0, result.cachedAtEnd());
    }
}
