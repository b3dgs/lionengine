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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link ConfirmDialogExample} on a font image built in memory (REQ-DOC-001, REQ-UI-003, ADR-0467).
 */
final class ConfirmDialogExampleTest
{
    /**
     * Creates the test.
     */
    ConfirmDialogExampleTest()
    {
        super();
    }

    /**
     * The dialog opens over the title page, whose button stays drawn under it without the color of the focus; no
     * closes it, yes is reached by a move. Every image and texture is released.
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

        final List<String> events = ConfirmDialogExample.run(cache, backend, commands);

        assertEquals(List.of("activate quit",
                             "activate no",
                             "activate quit",
                             "move yes",
                             "activate yes"),
                     events);
        assertEquals(0, cache.size());
        int under = 0;
        int over = 0;
        final RenderCommand command = new RenderCommand();
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            if (command.getLayer() <= ConfirmDialogExample.LAYER + 1)
            {
                under++;
                assertTrue(command.getY() < ConfirmDialogExample.DIALOG_Y);
                assertNotEquals(MenuExample.GOLD, command.getTint());
            }
            else
            {
                over++;
                assertTrue(command.getY() >= ConfirmDialogExample.DIALOG_Y);
            }
            assertFalse(backend.isAlive(command.getTexture()));
        }
        assertEquals("QUIT".length(), under);
        assertTrue(over > "QUITTHEGAME".length() + "NO".length() + "YES".length());
    }
}
