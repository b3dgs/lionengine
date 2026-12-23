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

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link TextBoxExample} on the packaged font file and its page image, page after page (REQ-DOC-001,
 * REQ-TEXT-003).
 */
final class TextBoxExampleTest
{
    /** Top edge of the first glyph of a dialogue line, its offset of 1 pixel included. */
    private static final float FIRST_LINE_Y = TextBoxExample.BOX_Y + 1.0F;
    /** Pitch of the dialogue lines: a line of 10 pixels and the spacing. */
    private static final float PITCH = 11.0F;

    /**
     * Runs the example on one page.
     *
     * @param resources The resources.
     * @param commands The command buffer, cleared first.
     * @param start The start of the page.
     * @return The start of the next page.
     */
    private static int page(Resources resources, CommandBuffer commands, int start)
    {
        commands.clear();
        return TextBoxExample.run(resources, new RecordingBackend(), commands, start);
    }

    /**
     * The dialogue pages through the text in three pages: four lines wrapped at spaces, then three lines and the empty
     * line of the two {@code \n}, then the question; the title is centered at scale 2 on every page, and the label ends
     * at the right edge of the box, {@code More...} until the last page, {@code End} on it.
     */
    @Test
    void testRun()
    {
        final Resources resources = ProportionalFontExample.createResources();
        final CommandBuffer commands = new CommandBuffer(TextBoxExample.WIDTH, 180, 4);

        final int second = page(resources, commands, 0);

        assertEquals(143, second);
        // title 13, dialogue 30 + 15 + 35 + 36 glyphs, label 7
        assertEquals(136, commands.size());
        // The Lighthouse: 134 pixels at scale 2, centered in 320; 20 pixels high, centered in 30
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(93.0F, command.getX());
        assertEquals(23.0F, command.getY());
        assertEquals(2.0F, command.getScaleX());
        assertEquals(0xFFFFD34D, command.getTint());
        assertEquals(TextBoxExample.LAYER, command.getLayer());
        commands.readEntry(13, command);
        assertEquals(TextBoxExample.BOX_X, command.getX());
        assertEquals(FIRST_LINE_Y, command.getY());
        assertEquals(1.0F, command.getScaleX());
        // Every: the second line starts after the line feed
        commands.readEntry(43, command);
        assertEquals(TextBoxExample.BOX_X, command.getX());
        assertEquals(FIRST_LINE_Y + PITCH, command.getY());
        commands.readEntry(93, command);
        assertEquals(FIRST_LINE_Y + 3 * PITCH, command.getY());
        // More...: its last dot, 1 pixel wide and advancing by 2, ends 1 pixel before the right edge of the box
        commands.readEntry(135, command);
        assertEquals(TextBoxExample.BOX_X + TextBoxExample.BOX_WIDTH - 2.0F, command.getX());
        assertEquals(TextBoxExample.LABEL_Y + 1.0F, command.getY());
        assertEquals(0xFF9AD0FF, command.getTint());

        final int third = page(resources, commands, second);

        assertEquals(246, third);
        assertEquals(13 + 35 + 33 + 14 + 7, commands.size());
        commands.readEntry(13, command);
        assertEquals(FIRST_LINE_Y, command.getY());
        commands.readEntry(94, command);
        assertEquals(FIRST_LINE_Y + 2 * PITCH, command.getY());
        commands.readEntry(95, command);
        assertEquals(TextBoxExample.LABEL_Y + 1.0F, command.getY());

        final int end = page(resources, commands, third);

        assertEquals(TextBoxExample.DIALOGUE.length(), end);
        // title 13, question 22, End 3
        assertEquals(38, commands.size());
        commands.readEntry(13, command);
        assertEquals(TextBoxExample.BOX_X, command.getX());
        commands.readEntry(37, command);
        assertEquals(TextBoxExample.BOX_X + TextBoxExample.BOX_WIDTH - 5.0F, command.getX());
    }
}
