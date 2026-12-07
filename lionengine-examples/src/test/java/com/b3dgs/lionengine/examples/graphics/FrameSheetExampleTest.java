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
package com.b3dgs.lionengine.examples.graphics;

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
 * Runs {@link FrameSheetExample} on an image built in memory (REQ-DOC-001, REQ-ATLAS-003).
 */
final class FrameSheetExampleTest
{
    /**
     * Four frames, three entries (the last frame is empty), reading 1044 pixels instead of the 4096 of the untrimmed
     * frames; the image released with the group.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        final int width = FrameSheetExample.IMAGE_WIDTH;
        final int height = FrameSheetExample.IMAGE_HEIGHT;
        try (OutputStream output = memory.openWrite(FrameSheetExample.IMAGE))
        {
            output.write(PngWriter.rgba(width, height, new int[width * height]).write());
        }
        final ImageCache cache = new ImageCache(new Resources(memory), new RecordingBackend());

        final FrameSheetExample.Result result = FrameSheetExample.run(cache);

        assertEquals(new FrameSheetExample.Result(4, 3, 6L * 6L + 14L * 12L + 30L * 28L, 4L * 32L * 32L), result);
        assertEquals(0, cache.size());
    }
}
