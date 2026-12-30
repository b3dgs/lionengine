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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.examples.graphics.ScriptTextExample;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.ui.Direction;

/**
 * Runs {@link MirroredMenuExample} on the packaged fonts (REQ-DOC-001, REQ-UI-011).
 */
final class MirroredMenuExampleTest
{
    /** The commands of a frame. */
    private final CommandBuffer commands = new CommandBuffer(MirroredMenuExample.FRAME_WIDTH,
                                                             MirroredMenuExample.FRAME_HEIGHT,
                                                             16);

    /**
     * Runs the example.
     *
     * @param rightToLeft {@code true} for Hebrew.
     * @param held The direction pressed.
     * @return The rank of the difficulty.
     */
    private int run(boolean rightToLeft, Direction held)
    {
        final RecordingBackend backend = new RecordingBackend();
        final Resources resources = new Resources(new ClassPathProvider(MirroredMenuExample.class.getClassLoader(),
                                                                        ScriptTextExample.ROOT));
        final ImageCache cache = new ImageCache(resources, backend);
        commands.clear();
        final int chosen = MirroredMenuExample.run(resources, cache, backend, commands, rightToLeft, held);
        assertEquals(0, cache.size());
        return chosen;
    }

    /**
     * Checks that every command of the frame drawn is between two edges.
     *
     * @param left The left edge.
     * @param right The right edge.
     */
    private void assertInside(double left, double right)
    {
        assertTrue(commands.size() > 0);
        final RenderCommand command = new RenderCommand();
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            assertTrue(command.getX() >= left);
            assertTrue(command.getX() + command.getSourceWidth() * command.getScaleX() <= right);
        }
    }

    /**
     * The page is at the left in English and at the right in Hebrew, where left goes to the next value.
     */
    @Test
    void testRun()
    {
        final double end = (double) MirroredMenuPage.LEFT + MirroredMenuPage.WIDTH;
        assertEquals(1, run(false, Direction.RIGHT));
        assertInside(MirroredMenuPage.LEFT, end);
        assertEquals(1, run(true, Direction.LEFT));
        assertInside(MirroredMenuExample.FRAME_WIDTH - end,
                     (double) MirroredMenuExample.FRAME_WIDTH - MirroredMenuPage.LEFT);
    }

    /**
     * The font of each language holds every character of the page.
     *
     * @param rightToLeft {@code true} for Hebrew.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        false, true
    })
    void testCharacters(boolean rightToLeft)
    {
        final Resources resources = new Resources(new ClassPathProvider(MirroredMenuExample.class.getClassLoader(),
                                                                        ScriptTextExample.ROOT));
        final SheetGroup sheets = new SheetGroup(new ImageCache(resources, new RecordingBackend()));
        final BitmapFont font = MirroredMenuExample.loadFont(resources, sheets, rightToLeft);
        final String characters = MirroredMenuExample.getCharacters(rightToLeft);
        for (int i = 0; i < characters.length(); i++)
        {
            assertTrue(font.has(characters.charAt(i)));
        }
        sheets.release();
    }
}
