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
package com.b3dgs.lionengine.examples.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.io.OutputStream;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link InventoryPanelExample} on images built in memory, each icon of the size of its cells (REQ-DOC-001,
 * REQ-INV-011, REQ-INV-012).
 */
final class InventoryPanelExampleTest
{
    /** Size of a cell of the backpack. */
    private static final int CELL = 16;

    /**
     * Writes a transparent image in memory.
     *
     * @param memory The provider.
     * @param key The key of the image.
     * @param width The width.
     * @param height The height.
     * @throws IOException If the image cannot be written.
     */
    private static void write(MemoryProvider memory, String key, int width, int height) throws IOException
    {
        try (OutputStream output = memory.openWrite(new ResourceKey(key)))
        {
            output.write(PngWriter.rgba(width, height, new int[width * height]).write());
        }
    }

    /**
     * The background over the panel, the 40 cells, the nine items left in the backpack, the nine digits of the six
     * counts, then the sword centered in the weapon slot, all on the layer of the example; every image is released
     * once the panel is closed.
     *
     * @throws IOException If an image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        write(memory, "inventory/backpack_panel.png", 176, 152);
        write(memory, "inventory/cell.png", CELL, CELL);
        write(memory, "inventory/short_sword.png", CELL, 3 * CELL);
        write(memory, "inventory/round_shield.png", 2 * CELL, 2 * CELL);
        write(memory, "inventory/leather_armor.png", 2 * CELL, 3 * CELL);
        write(memory, "inventory/health_potion.png", CELL, CELL);
        write(memory, "inventory/arrow.png", CELL, CELL);
        write(memory, "inventory/scroll.png", CELL, 2 * CELL);
        write(memory, "inventory/belt_pouch.png", 2 * CELL, 2 * CELL);
        write(memory, InventoryPanelExample.FONT_IMAGE.path(), 80, 8);
        final Resources resources = new Resources(memory,
                                                  new ClassPathProvider(InventoryPanelExample.class.getClassLoader(),
                                                                        "com/b3dgs/lionengine/examples"));
        final RecordingBackend backend = new RecordingBackend();
        final ImageCache cache = new ImageCache(resources, backend);
        final CommandBuffer commands = new CommandBuffer(320, 180, 16);

        final int count = InventoryPanelExample.run(resources, cache, commands);

        assertEquals(1 + 40 + 9 + 9 + 1, count);
        assertEquals(count, commands.size());
        assertEquals(0, cache.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(72.0F, command.getX());
        assertEquals(14.0F, command.getY());
        assertEquals(1.0F, command.getScaleX());
        commands.readEntry(40, command);
        assertEquals(80.0F + 9 * CELL, command.getX());
        assertEquals(78.0F + 3 * CELL, command.getY());
        final int digit = 1 + 40 + 9;
        commands.readEntry(digit, command);
        assertEquals(2 * 8, command.getSourceX());
        assertEquals(176.0F - 2 * 6, command.getX());
        assertEquals(86.0F, command.getY());
        commands.readEntry(count - 1, command);
        assertEquals(88.0F, command.getX());
        assertEquals(22.0F, command.getY());
        assertEquals(3 * CELL, command.getSourceHeight());
        for (int i = 0; i < count; i++)
        {
            commands.readEntry(i, command);
            assertEquals(InventoryPanelExample.LAYER, command.getLayer());
            assertFalse(backend.isAlive(command.getTexture()));
        }
    }
}
