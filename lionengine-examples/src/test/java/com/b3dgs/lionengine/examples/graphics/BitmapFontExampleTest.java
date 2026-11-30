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

import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link BitmapFontExample} on a font image built in memory (REQ-DOC-001, REQ-SPRITE-011).
 */
final class BitmapFontExampleTest
{
    /**
     * The title is centered, the label starts at the margin and the score ends at it; every character but the space is
     * one command on the layer of the display.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(BitmapFontExample.FONT_IMAGE))
        {
            output.write(PngWriter.rgba(128, 24, new int[128 * 24]).write());
        }
        final CommandBuffer commands = new CommandBuffer(BitmapFontExample.WIDTH, 180, 4);

        final int titleWidth = BitmapFontExample.run(new Resources(memory), new RecordingBackend(), commands);

        assertEquals(9 * 6 * 3, titleWidth);
        assertEquals(8 + 5 + 4, commands.size());
        assertEquals(160.0F - titleWidth / 2.0F, commands.getX(0));
        assertEquals(8 * ('P' - 'A' + 1) % 128, commands.getSourceX(0));
        assertEquals(3.0F, commands.getScaleX(0));
        assertEquals(0xFFFFD34D, commands.getTint(0));
        assertEquals(BitmapFontExample.LAYER, commands.getLayer(0));
        assertEquals(8 * ('E' - 'A' + 1), commands.getSourceX(1));
        assertEquals(4.0F, commands.getX(8));
        assertEquals(BitmapFontExample.WIDTH - 4.0F - 4 * 6 * 2, commands.getX(13));
    }
}
