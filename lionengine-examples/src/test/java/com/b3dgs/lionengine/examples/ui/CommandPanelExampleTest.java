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
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.ui.UiTheme;

/**
 * Runs {@link CommandPanelExample} on a font image and a sheet of icons built in memory (REQ-DOC-001, REQ-UI-007,
 * REQ-UI-008).
 */
final class CommandPanelExampleTest
{
    /** Width of the sheet of the icons. */
    private static final int SHEET_WIDTH = 64;
    /** Height of the sheet of the icons. */
    private static final int SHEET_HEIGHT = 64;

    /**
     * Counts the commands of a layer.
     *
     * @param commands The commands.
     * @param layer The layer.
     * @return The number of commands of that layer.
     */
    private static int count(CommandBuffer commands, int layer)
    {
        int count = 0;
        final RenderCommand command = new RenderCommand();
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            if (command.getLayer() == layer)
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Returns the first command of a layer.
     *
     * @param commands The commands.
     * @param layer The layer.
     * @return The submission index of the first command of that layer.
     */
    private static int first(CommandBuffer commands, int layer)
    {
        int index = -1;
        final RenderCommand command = new RenderCommand();
        for (int i = 0; i < commands.size() && index < 0; i++)
        {
            commands.readEntry(i, command);
            if (command.getLayer() == layer)
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Returns the first command of a tint.
     *
     * @param commands The commands.
     * @param tint The tint.
     * @return The submission index of the first command of that tint.
     */
    private static int tinted(CommandBuffer commands, int tint)
    {
        int index = -1;
        final RenderCommand command = new RenderCommand();
        for (int i = 0; i < commands.size() && index < 0; i++)
        {
            commands.readEntry(i, command);
            if (command.getTint() == tint)
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Checks the bar of the health gauge, at 45 of 60: its back over the bar inside the padding, 104 by 8 pixels above
     * the grid, then three quarters of it filled from its left, on the layer of the fills.
     *
     * @param commands The commands of the frame.
     */
    private static void assertGauge(CommandBuffer commands)
    {
        final int back = tinted(commands, UiTheme.DEFAULT_GAUGE_BACK_COLOR);
        final RenderCommand command = new RenderCommand();
        commands.readEntry(back, command);
        assertEquals(202.0F, command.getX());
        assertEquals(46.0F, command.getY());
        assertEquals(104.0F, command.getScaleX());
        assertEquals(8.0F, command.getScaleY());
        commands.readEntry(back + 1, command);
        assertEquals(UiTheme.DEFAULT_GAUGE_COLOR, command.getTint());
        assertEquals(202.0F, command.getX());
        assertEquals(78.0F, command.getScaleX());
        assertEquals(CommandPanelExample.LAYER, command.getLayer());
    }

    /**
     * The keys attack and refuse the disabled return; the mouse enters stop, the arrows move the focus down its column
     * past the disabled return to patrol and right to hold; the mouse rests on return, then clicks gather; the long
     * press of a finger on patrol gives no order and its tap on build opens the build page, where the keys build a
     * farm, refuse the disabled barracks and go back; the key of hold acts on the commands page. The frame has the nine
     * icons placed by the grid, the focused fill of hold and the bar of the health gauge on the layer of the fills, the
     * icon of return dimmed, the nine key hints and the text of the gauge above them, and the tooltip of return: its box
     * moved left to stay in the frame, above the button, and its two lines; every image and texture is released.
     *
     * @throws IOException If an image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(MenuExample.FONT_IMAGE))
        {
            output.write(PngWriter.rgba(128, 24, new int[128 * 24]).write());
        }
        try (OutputStream output = memory.openWrite(CommandPanelExample.ICONS))
        {
            final int[] pixels = new int[SHEET_WIDTH * SHEET_HEIGHT];
            Arrays.fill(pixels, 0xFFFFFFFF);
            output.write(PngWriter.rgba(SHEET_WIDTH, SHEET_HEIGHT, pixels).write());
        }
        final RecordingBackend backend = new RecordingBackend();
        final ImageCache cache = new ImageCache(new Resources(memory), backend);
        final CommandBuffer commands = new CommandBuffer(CommandPanelExample.WIDTH, CommandPanelExample.HEIGHT, 64);

        final List<String> events = CommandPanelExample.run(cache, backend, commands);

        assertEquals(List.of("command attack",
                             "focus stop",
                             "focus patrol",
                             "focus hold",
                             "focus gather",
                             "command gather",
                             "command build",
                             "command farm",
                             "command back",
                             "command hold"),
                     events);
        assertEquals(0, cache.size());

        final int layer = CommandPanelExample.LAYER;
        assertEquals(12, count(commands, layer));
        assertEquals(9 + "45OF60".length(), count(commands, layer + 1));
        assertEquals(1, count(commands, layer + 2));
        assertEquals("RETURNNOTHINGTOCARRY".length(), count(commands, layer + 3));

        final int returnIcon = 8;
        final RenderCommand command = new RenderCommand();
        commands.readEntry(returnIcon, command);
        assertEquals(238.0F + 8.0F, command.getX());
        assertEquals(98.0F + 8.0F, command.getY());
        assertEquals(UiTheme.DEFAULT_DISABLED_ICON_TINT, command.getTint());
        assertEquals(0, command.getSourceX());
        assertEquals(32, command.getSourceY());

        assertGauge(commands);

        final int box = first(commands, layer + 2);
        commands.readEntry(box, command);
        assertEquals(CommandPanelExample.WIDTH - 100.0F, command.getX());
        assertEquals(98.0F - 20.0F, command.getY());
        assertEquals(100.0F, command.getScaleX());
        assertEquals(20.0F, command.getScaleY());
        assertEquals(UiTheme.DEFAULT_TOOLTIP_COLOR, command.getTint());
        final int text = first(commands, layer + 3);
        commands.readEntry(text, command);
        assertEquals(CommandPanelExample.WIDTH - 98.0F, command.getX());
        assertEquals(80.0F, command.getY());
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            assertFalse(backend.isAlive(command.getTexture()));
        }
    }
}
