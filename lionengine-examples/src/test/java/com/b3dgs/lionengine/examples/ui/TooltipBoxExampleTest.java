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
package com.b3dgs.lionengine.examples.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.io.OutputStream;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link TooltipBoxExample} on a font image built in memory (REQ-DOC-001, REQ-UI-007, ADR-0477).
 */
final class TooltipBoxExampleTest
{
    /**
     * Creates the test.
     */
    TooltipBoxExampleTest()
    {
        super();
    }

    /**
     * The box of three lines ends above the town, centered on it, its first line in gold and the others in gray; every
     * image and texture is released.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(MenuExample.FONT_IMAGE))
        {
            output.write(PngWriter.rgba(128, 24, new int[128 * 24]).write());
        }
        final RecordingBackend backend = new RecordingBackend();
        final ImageCache cache = new ImageCache(new Resources(memory), backend);
        final CommandBuffer commands = new CommandBuffer(320, 180, 64);

        final int height = TooltipBoxExample.run(cache, backend, commands);

        assertEquals(3 * 8 + 2 * 2, height);
        final int width = "THE GATE IS CLOSED".length() * 6 + 2 * 2;
        assertEquals((float) width, commands.getScaleX(0));
        assertEquals((float) (TooltipBoxExample.TOWN_X - width / 2), commands.getX(0));
        assertEquals((float) (TooltipBoxExample.TOWN_Y - height), commands.getY(0));
        assertEquals(TooltipBoxExample.LAYER, commands.getLayer(0));
        final int name = "NORTHTOWN".length();
        for (int i = 1; i < commands.size(); i++)
        {
            assertEquals(i <= name ? MenuExample.GOLD : TooltipBoxExample.GRAY, commands.getTint(i));
            assertEquals(TooltipBoxExample.LAYER + 1, commands.getLayer(i));
        }
        assertEquals(0, cache.size());
        assertFalse(backend.isAlive(commands.getTexture(0)));
    }
}
