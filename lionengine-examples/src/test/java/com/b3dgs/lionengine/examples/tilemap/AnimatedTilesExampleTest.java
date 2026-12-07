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

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link AnimatedTilesExample} on a tileset image built in memory (REQ-DOC-001, REQ-MAP-013).
 */
final class AnimatedTilesExampleTest
{
    /**
     * Creates the test.
     */
    AnimatedTilesExampleTest()
    {
        super();
    }

    /**
     * After 0.5 s at 60 steps per second, the waterfall shows its third frame, two frames of 0.2 s having passed, while
     * its cells keep the placed tile; the map is drawn as 20 entries tile by tile, and by chunks as one entry with the
     * 4 water cells over it, the chunk not baked again.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        final int[] pixels = new int[64 * 16];
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] = 0xFF000000 | i;
        }
        try (OutputStream output = memory.openWrite(AnimatedTilesExample.TILES_IMAGE))
        {
            output.write(PngWriter.rgba(64, 16, pixels).write());
        }

        final RecordingBackend backend = new RecordingBackend();
        final ImageCache cache = new ImageCache(new Resources(memory), backend);

        final AnimatedTilesExample.Result result = AnimatedTilesExample.run(cache, backend);

        assertEquals(0.5, (double) AnimatedTilesExample.STEPS / AnimatedTilesExample.STEPS_PER_SECOND);
        assertEquals(AnimatedTilesExample.WATER_LAST, result.shownTile());
        assertEquals(AnimatedTilesExample.WATER, result.placedTile());
        assertEquals(AnimatedTilesExample.WIDTH * AnimatedTilesExample.HEIGHT, result.tiles());
        assertEquals(1 + AnimatedTilesExample.HEIGHT, result.chunks());
        assertTrue(result.sameChunkTexture());
    }
}
