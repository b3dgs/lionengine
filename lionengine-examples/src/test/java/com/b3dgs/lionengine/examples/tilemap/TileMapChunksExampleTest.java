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
import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link TileMapChunksExample} on a tileset image built in memory (REQ-DOC-001, REQ-MAP-005, ADR-0158).
 */
final class TileMapChunksExampleTest
{
    /**
     * Creates the test.
     */
    TileMapChunksExampleTest()
    {
        super();
    }

    /**
     * The view shows two chunks of 8 tiles, drawn by two commands; the first one starts half a tile left of the view
     * and two tiles above it (a chunk is 8 tiles high, the view 6); the chunk of the changed tile is baked again.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(TileMapRenderExample.TILES_IMAGE))
        {
            final int[] pixels = new int[32 * 16];
            Arrays.fill(pixels, 0xFF336699);
            output.write(PngWriter.rgba(32, 16, pixels).write());
        }

        final TileMapChunksExample.Result result = TileMapChunksExample.run(new Resources(memory),
                                                                            new RecordingBackend());

        assertEquals(2, result.commands());
        assertEquals(2, result.baked());
        assertEquals(-TileMapRenderExample.SCROLL_X, result.firstX());
        assertEquals(TileMapRenderExample.VIEW_HEIGHT - TileMapChunksExample.CHUNK_TILES * 16, result.firstY());
        assertEquals(TileMapChunksExample.CHUNK_TILES * 16, result.chunkWidth());
        assertTrue(result.bakedAgain());
    }
}
