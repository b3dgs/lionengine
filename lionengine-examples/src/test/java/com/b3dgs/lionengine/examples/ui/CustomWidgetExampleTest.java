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
 * Runs {@link CustomWidgetExample} on a font image built in memory (REQ-DOC-001, REQ-UI-005, ADR-0467).
 */
final class CustomWidgetExampleTest
{
    /** Top edge of the squares. */
    private static final float SQUARES_TOP = CustomWidgetExample.TOP + CustomWidgetExample.HEIGHT
                                             + CustomWidgetExample.GAP;
    /** Left edge of the squares: the middle of the widget. */
    private static final float SQUARES_LEFT = CustomWidgetExample.LEFT + CustomWidgetExample.WIDTH / 2;

    /**
     * The game hears each color and each palette chosen once, a press at the last color telling nothing; the frame has
     * the three squares of the second palette, the last one larger, on the layer of the fills, and the texts above;
     * every image and texture is released.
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

        final List<String> events = CustomWidgetExample.run(cache, backend, commands);

        assertEquals(List.of("color 1", "color 2", "palette SEA", "palette 1", "color 1", "color 2"), events);
        assertEquals(0, cache.size());
        final int texts = "PALETTE".length() + "SEA".length() + "COLOR".length();
        assertEquals(3 + texts, commands.size());
        final float inset = ColorSwatches.INSET;
        final float size = CustomWidgetExample.HEIGHT;
        assertSquare(commands, 0, SQUARES_LEFT + inset, SQUARES_TOP + inset, size - 2 * inset, 0xFF104060);
        assertSquare(commands, 1, SQUARES_LEFT + size + inset, SQUARES_TOP + inset, size - 2 * inset, 0xFF2080A0);
        assertSquare(commands, 2, SQUARES_LEFT + 2 * size, SQUARES_TOP, size, 0xFF80D0C0);
        final RenderCommand command = new RenderCommand();
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            assertFalse(backend.isAlive(command.getTexture()));
        }
    }

    /**
     * Checks a color square.
     *
     * @param commands The command buffer of the frame.
     * @param rank The presentation rank of the square.
     * @param left The left edge.
     * @param top The top edge.
     * @param side The size.
     * @param color The color.
     */
    private static void assertSquare(CommandBuffer commands, int rank, float left, float top, float side, int color)
    {
        final RenderCommand command = new RenderCommand();
        commands.read(rank, command);
        assertEquals(left, command.getX());
        assertEquals(top, command.getY());
        assertEquals(side, command.getScaleX());
        assertEquals(side, command.getScaleY());
        assertEquals(color, command.getTint());
        assertEquals(CustomWidgetExample.LAYER, command.getLayer());
    }
}
