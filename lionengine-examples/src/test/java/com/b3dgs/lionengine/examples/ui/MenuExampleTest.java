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
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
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
        assertEquals(LEFT + 2.0F, commands.getX(0));
        assertEquals(53.0F, commands.getY(0));
        assertEquals(0xFFFFFFFF, commands.getTint(0));
        assertEquals(MenuExample.LAYER + 1, commands.getLayer(0));
        assertEquals(LEFT + 100.0F - 2.0F - 2 * ADVANCE, commands.getX(5));

        final int fill = 5 + 2 + 5 + 3;
        assertEquals(fill, commands.getEntry(0));
        assertEquals(LEFT, commands.getX(fill));
        assertEquals(86.0F, commands.getY(fill));
        assertEquals(100.0F, commands.getScaleX(fill));
        assertEquals(14.0F, commands.getScaleY(fill));
        assertEquals(0x40FFFFFF, commands.getTint(fill));
        assertEquals(1.0F, commands.getAlpha(fill));
        assertEquals(MenuExample.LAYER, commands.getLayer(fill));
        assertEquals(MenuExample.GOLD, commands.getTint(fill + 1));
        assertEquals(89.0F, commands.getY(fill + 1));
        assertEquals(MenuExample.LAYER + 1, commands.getLayer(fill + 1));
        for (int i = 0; i < commands.size(); i++)
        {
            assertFalse(backend.isAlive(commands.getTexture(i)));
        }
    }
}
