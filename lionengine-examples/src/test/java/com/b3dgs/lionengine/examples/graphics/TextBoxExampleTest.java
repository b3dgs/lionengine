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
        assertEquals(93.0F, commands.getX(0));
        assertEquals(23.0F, commands.getY(0));
        assertEquals(2.0F, commands.getScaleX(0));
        assertEquals(0xFFFFD34D, commands.getTint(0));
        assertEquals(TextBoxExample.LAYER, commands.getLayer(0));
        assertEquals(TextBoxExample.BOX_X, commands.getX(13));
        assertEquals(FIRST_LINE_Y, commands.getY(13));
        assertEquals(1.0F, commands.getScaleX(13));
        // Every: the second line starts after the line feed
        assertEquals(TextBoxExample.BOX_X, commands.getX(43));
        assertEquals(FIRST_LINE_Y + PITCH, commands.getY(43));
        assertEquals(FIRST_LINE_Y + 3 * PITCH, commands.getY(93));
        // More...: its last dot, 1 pixel wide and advancing by 2, ends 1 pixel before the right edge of the box
        assertEquals(TextBoxExample.BOX_X + TextBoxExample.BOX_WIDTH - 2.0F, commands.getX(135));
        assertEquals(TextBoxExample.LABEL_Y + 1.0F, commands.getY(135));
        assertEquals(0xFF9AD0FF, commands.getTint(135));

        final int third = page(resources, commands, second);

        assertEquals(246, third);
        assertEquals(13 + 35 + 33 + 14 + 7, commands.size());
        assertEquals(FIRST_LINE_Y, commands.getY(13));
        assertEquals(FIRST_LINE_Y + 2 * PITCH, commands.getY(94));
        assertEquals(TextBoxExample.LABEL_Y + 1.0F, commands.getY(95));

        final int end = page(resources, commands, third);

        assertEquals(TextBoxExample.DIALOGUE.length(), end);
        // title 13, question 22, End 3
        assertEquals(38, commands.size());
        assertEquals(TextBoxExample.BOX_X, commands.getX(13));
        assertEquals(TextBoxExample.BOX_X + TextBoxExample.BOX_WIDTH - 5.0F, commands.getX(37));
    }
}
