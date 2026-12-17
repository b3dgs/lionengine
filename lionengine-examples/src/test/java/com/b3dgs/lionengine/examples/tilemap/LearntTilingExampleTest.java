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
 * Test of {@link LearntTilingExample}: the hole is filled back as it was, with no cell reported, the same at every run,
 * and the ledge put changes its three cells (REQ-MAP-024, REQ-MAP-025, ADR-0434).
 */
final class LearntTilingExampleTest
{
    /**
     * Creates the test.
     */
    LearntTilingExampleTest()
    {
        super();
    }

    /**
     * Runs the example over an image of the tiles held in memory.
     *
     * @return The result.
     * @throws IOException If the image cannot be written.
     */
    private static LearntTilingExample.Result run() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        final int width = LearntTilingExample.TILE_COUNT * 16;
        try (OutputStream output = memory.openWrite(LearntTilingExample.TILES_IMAGE))
        {
            output.write(PngWriter.rgba(width, 16, new int[width * 16]).write());
        }
        return LearntTilingExample.run(new Resources(memory), new RecordingBackend());
    }

    /**
     * The hole is filled back, the same cells at every run, and the ledge is put.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final LearntTilingExample.Result result = run();

        final int cells = LearntTilingExample.HOLE_WIDTH * LearntTilingExample.HOLE_HEIGHT;
        assertEquals(0, result.reported());
        assertEquals(cells, result.restored());
        assertTrue(result.filled() > 0, () -> "Filled: " + result.filled());
        assertEquals(LearntTilingExample.LEDGE_WIDTH, result.put());
        assertTrue(result.meets());
        assertEquals(LearntTilingExample.PLANK, result.end());
        assertEquals(result, run());
    }
}
