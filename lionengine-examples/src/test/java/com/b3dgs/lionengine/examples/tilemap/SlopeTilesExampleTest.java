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

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link SlopeTilesExample} on a tileset image built in memory (REQ-DOC-001, REQ-MAP-014).
 */
final class SlopeTilesExampleTest
{
    /**
     * Creates the test.
     */
    SlopeTilesExampleTest()
    {
        super();
    }

    /**
     * The slope query finds the four cells of the hill; the floor is 0.625 m a quarter of the way up the rising low
     * half, 1 m at the top, where the cells of the two high halves meet, and 0.625 m again on the flipped low half.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(SlopeTilesExample.TILES_IMAGE))
        {
            output.write(PngWriter.rgba(48, 16, new int[48 * 16]).write());
        }

        final SlopeTilesExample.Result result = SlopeTilesExample.run(new ImageCache(new Resources(memory),
                                                                                     new RecordingBackend()));

        assertEquals(4, result.slopes());
        assertEquals(0.625, result.rise());
        assertEquals(1.0, result.top());
        assertEquals(0.625, result.fall());
    }
}
