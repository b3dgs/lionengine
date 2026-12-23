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
 * Runs {@link ListExample} on a font image built in memory (REQ-DOC-001, REQ-UI-005).
 */
final class ListExampleTest
{
    /** Index of the first command of the list: after the glyphs of the title. */
    private static final int LIST = "LOADGAME".length();
    /** Text color of the focused row. */
    private static final int GOLD = MenuExample.GOLD;

    /**
     * The keys move the selection to the fifth slot, the list scrolling by one row, and load it; the drag of a finger
     * scrolls by two rows and activates nothing; the taps select and load the fourth slot, then select the sixth,
     * empty; the keys run to the last slot, stop there, then leave the list for the return button; two notches of the
     * wheel, whose mouse focuses the list, bring the first slot back under the pointer, whose tap loads it. The frame
     * has the focused fill of the list, the selection fill over its fourth visible row, its scroll bar, the rows of the
     * slots 2 to 5, the fifth in the focused color; every image and texture is released.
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

        final List<String> events = ListExample.run(cache, backend, commands);

        assertEquals(List.of("select 1",
                             "select 2",
                             "select 3",
                             "select 4",
                             "load slot 5 level 12",
                             "select 3",
                             "load slot 4 level 1",
                             "select 5",
                             "empty slot 6",
                             "select 6",
                             "select 7",
                             "move return",
                             "activate return",
                             "move slots",
                             "select 0",
                             "load slot 1 level 3",
                             "back"),
                     events);
        assertEquals(0, cache.size());

        final int rows = "SLOT2EMPTY".length() + "SLOT3LEVEL7".length() + "SLOT4LEVEL1".length();
        final int texts = LIST + rows + "SLOT5LEVEL12".length() + "RETURN".length();
        assertEquals(2 + 2 + texts, commands.size());
        final RenderCommand command = new RenderCommand();
        // The background of the list, added after its first texts, is drawn first.
        commands.read(0, command);
        assertEquals(58.0F, command.getY());
        assertEquals(56.0F, command.getScaleY());
        commands.readEntry(LIST, command);
        assertEquals(0x40FFFFFF, command.getTint());
        assertEquals(58.0F, command.getY());
        assertEquals(56.0F, command.getScaleY());
        assertEquals(ListExample.LAYER, command.getLayer());
        final int selection = LIST + 1 + rows;
        commands.readEntry(selection, command);
        assertEquals(0x40FFFFFF, command.getTint());
        assertEquals(100.0F, command.getY());
        assertEquals(14.0F, command.getScaleY());
        assertEquals(ListExample.LAYER, command.getLayer());

        final int second = LIST + 1 + "SLOT2EMPTY".length();
        commands.readEntry(second, command);
        assertEquals(0xFFFFFFFF, command.getTint());
        assertEquals(62.0F, command.getX());
        assertEquals(75.0F, command.getY());
        final int selected = LIST + 2 + rows;
        commands.readEntry(selected, command);
        assertEquals(GOLD, command.getTint());
        assertEquals(103.0F, command.getY());
        assertEquals(ListExample.LAYER + 1, command.getLayer());
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            assertFalse(backend.isAlive(command.getTexture()));
        }
    }
}
