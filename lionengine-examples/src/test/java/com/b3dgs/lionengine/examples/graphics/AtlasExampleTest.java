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
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.io.OutputStream;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link AtlasExample} on images built in memory (REQ-DOC-001, REQ-ATLAS-001, REQ-ATLAS-002).
 */
final class AtlasExampleTest
{
    /**
     * Eight texture changes before packing, one after, in one page of the four images with their borders in a row;
     * every texture released at the end.
     *
     * @throws IOException If an image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        final int width = 2 * AtlasExample.CELL;
        final int height = AtlasExample.CELL;
        for (final ResourceKey key : AtlasExample.IMAGES)
        {
            try (OutputStream output = memory.openWrite(key))
            {
                output.write(PngWriter.rgba(width, height, new int[width * height]).write());
            }
        }
        final RecordingBackend backend = new RecordingBackend();

        final AtlasExample.Result result = AtlasExample.run(new Resources(memory), backend);

        assertEquals(AtlasExample.SPRITES, result.changesBefore());
        assertEquals(1, result.changesAfter());
        assertEquals(1, result.pages());
        assertEquals(4L * 4L * width * height, result.bytesBefore());
        // One row of the four images, each with its border of one pixel.
        assertEquals(4L * (4 * (width + 2)) * (height + 2), result.bytesAfter());
        assertEquals(0, result.cachedAtEnd());
        for (int texture = 1; texture < 8; texture++)
        {
            assertFalse(backend.isAlive(texture));
        }
    }

    /**
     * The texture changes of a frame are the runs of entries with the same texture, in presentation order.
     */
    @Test
    void testCountTextureChanges()
    {
        final CommandBuffer commands = new CommandBuffer(16, 16, 4);

        assertEquals(0, AtlasExample.countTextureChanges(commands));

        commands.add(1, 0, 0, 1, 1);
        commands.add(1, 0, 0, 1, 1);
        commands.add(2, 0, 0, 1, 1);
        commands.add(1, 0, 0, 1, 1).layer(-1);

        assertEquals(2, AtlasExample.countTextureChanges(commands));
    }
}
