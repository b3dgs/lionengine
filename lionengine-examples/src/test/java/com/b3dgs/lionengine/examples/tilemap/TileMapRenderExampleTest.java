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

import java.io.IOException;
import java.io.OutputStream;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link TileMapRenderExample} on a tileset image built in memory (REQ-DOC-001, REQ-MAP-005).
 */
final class TileMapRenderExampleTest
{
    /**
     * Creates the test.
     */
    TileMapRenderExampleTest()
    {
        super();
    }

    /**
     * The frame holds the 12 ground tiles of columns 0 to 11 (10 visible ones, the half-visible eleventh and the
     * margin) and the 4 platform tiles of columns 3 to 6, the platform first, drawn half a tile left of the grid, the
     * ground row at the bottom of the view.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(TileMapRenderExample.TILES_IMAGE))
        {
            output.write(PngWriter.rgba(32, 16, new int[32 * 16]).write());
        }

        final TileMapRenderExample.Result result = TileMapRenderExample.run(new Resources(memory),
                                                                            new RecordingBackend());

        assertEquals(12 + 4, result.commands());
        assertEquals(3 * 16 - TileMapRenderExample.SCROLL_X, result.firstX());
        assertEquals(TileMapRenderExample.VIEW_HEIGHT - 3 * 16, result.firstY());
        assertEquals(16, result.firstSourceX());
        assertEquals(TileMapRenderExample.LAYER, result.layer());
        assertEquals(TileMapRenderExample.VIEW_HEIGHT - 16, result.groundY());
    }
}
