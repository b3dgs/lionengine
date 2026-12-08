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
 * Runs {@link MapOverviewExample} on a tileset image built in memory (REQ-DOC-001, REQ-MAP-017).
 */
final class MapOverviewExampleTest
{
    /**
     * Creates the test.
     */
    MapOverviewExampleTest()
    {
        super();
    }

    /**
     * The overview is drawn by one entry of 64 pixels at scale 2; felling the trees makes a new texture, an update
     * without change keeps it; the click on the first felled tree gives its cell, empty in the forest.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(MapOverviewExample.TILES_IMAGE))
        {
            final int[] pixels = new int[64 * 16];
            Arrays.fill(pixels, 0xFF4C8C3A);
            output.write(PngWriter.rgba(64, 16, pixels).write());
        }
        final RecordingBackend backend = new RecordingBackend();

        final MapOverviewExample.Result result = MapOverviewExample.run(new Resources(memory), backend);

        assertEquals(1, result.commands());
        assertEquals(MapOverviewExample.SIZE, result.width());
        assertEquals((float) MapOverviewExample.SCALE, result.scale());
        assertTrue(result.updated());
        assertTrue(result.kept());
        assertEquals(MapOverviewExample.FELLED_FIRST, result.cellX());
        assertEquals(MapOverviewExample.FELLED_ROW, result.cellY());
        assertTrue(result.felled());
    }
}
