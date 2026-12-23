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
 * Runs {@link MenuExample} on a font image built in memory (REQ-DOC-001, REQ-UI-001 to REQ-UI-004).
 */
final class MenuExampleTest
{
    /** Left edge of the buttons. */
    private static final float LEFT = 110.0F;
    /** Width of a character. */
    private static final float ADVANCE = 6.0F;

    /**
     * The script moves, opens the options page, repeats down to its last button without wrapping, goes back, tells
     * {@code back} on the title page, then the mouse enters quit and clicks it, every step of the click taken by the
     * menu. The frame drawn on the options page has the labels and the value texts on the layer above the fills, and
     * one fill drawn by the shapes of the screen: the focused return button, presented first, its label in gold; every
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
        final CommandBuffer commands = new CommandBuffer(320, 180, 32);

        final List<String> events = MenuExample.run(cache, backend, commands);

        assertEquals(List.of("move options",
                             "activate options",
                             "move sound",
                             "move return",
                             "activate return",
                             "back",
                             "move quit",
                             "activate quit",
                             "click taken"),
                     events);
        assertEquals(0, cache.size());

        assertEquals(5 + 2 + 5 + 3 + 1 + 6, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(LEFT + 2.0F, command.getX());
        assertEquals(53.0F, command.getY());
        assertEquals(0xFFFFFFFF, command.getTint());
        assertEquals(MenuExample.LAYER + 1, command.getLayer());
        commands.readEntry(5, command);
        assertEquals(LEFT + 100.0F - 2.0F - 2 * ADVANCE, command.getX());

        final int fill = 5 + 2 + 5 + 3;
        // The fill, added after the texts, is drawn first.
        commands.read(0, command);
        assertEquals(86.0F, command.getY());
        assertEquals(14.0F, command.getScaleY());
        commands.readEntry(fill, command);
        assertEquals(LEFT, command.getX());
        assertEquals(86.0F, command.getY());
        assertEquals(100.0F, command.getScaleX());
        assertEquals(14.0F, command.getScaleY());
        assertEquals(0x40FFFFFF, command.getTint());
        assertEquals(1.0F, command.getAlpha());
        assertEquals(MenuExample.LAYER, command.getLayer());
        commands.readEntry(fill + 1, command);
        assertEquals(MenuExample.GOLD, command.getTint());
        assertEquals(89.0F, command.getY());
        assertEquals(MenuExample.LAYER + 1, command.getLayer());
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            assertFalse(backend.isAlive(command.getTexture()));
        }
    }
}
