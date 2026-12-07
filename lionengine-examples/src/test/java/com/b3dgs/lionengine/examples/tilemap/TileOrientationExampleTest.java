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
import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * Runs {@link TileOrientationExample} on a tileset image built in memory (REQ-DOC-001, REQ-MAP-012).
 */
final class TileOrientationExampleTest
{
    /**
     * Creates the test.
     */
    TileOrientationExampleTest()
    {
        super();
    }

    /**
     * The frame holds 16 cells drawn tile by tile, one entry by chunks; the bottom-right corner is the corner tile
     * turned by 180 degrees; the top-right corner is mirrored left to right, the left edge turned by 90 degrees
     * counter-clockwise and the right edge by 90 degrees clockwise.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        final int[] pixels = new int[32 * 16];
        Arrays.fill(pixels, 0xFF336699);
        try (OutputStream output = memory.openWrite(TileOrientationExample.TILES_IMAGE))
        {
            output.write(PngWriter.rgba(32, 16, pixels).write());
        }

        final TileOrientationExample.Result result = TileOrientationExample.run(new Resources(memory),
                                                                                new RecordingBackend());

        assertEquals(2 * TileOrientationExample.WIDTH + 2 * (TileOrientationExample.HEIGHT - 2), result.tiles());
        assertEquals(1, result.chunks());
        assertEquals(TileOrientationExample.CORNER, result.bottomRightTile());
        assertEquals(TileOrientation.ROTATE_180, result.bottomRightOrientation());
        assertEquals(-1.0F, result.topRightScaleX());
        assertEquals(90.0F, result.leftEdgeRotation());
        assertEquals(270.0F, result.rightEdgeRotation());
    }
}
