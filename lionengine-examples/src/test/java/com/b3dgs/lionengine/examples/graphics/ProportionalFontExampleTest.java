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
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link ProportionalFontExample} on the packaged font file and its page image (REQ-DOC-001, REQ-TEXT-002).
 */
final class ProportionalFontExampleTest
{
    /**
     * The font read from its file draws each glyph at its own advance, kerning applied: the title centered at scale 2,
     * the line of text from the margin with a descender, the score ending at the margin; every character but the
     * spaces is one command on the layer of the example.
     */
    @Test
    void testRun()
    {
        final CommandBuffer commands = new CommandBuffer(ProportionalFontExample.WIDTH, 180, 4);

        final int titleWidth = ProportionalFontExample.run(ProportionalFontExample.createResources(),
                                                           new RecordingBackend(),
                                                           commands);

        // Tomb of VALOR: advances 6 5 6 5 4 5 4 4 6 6 6 6 6, kerning To and VA -1, at scale 2
        assertEquals(134, titleWidth);
        assertEquals(11 + 32 + 5 + 4, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(93.0F, command.getX());
        assertEquals(42.0F, command.getY());
        assertEquals(5, command.getSourceWidth());
        assertEquals(7, command.getSourceHeight());
        assertEquals(2.0F, command.getScaleX());
        assertEquals(0xFFFFD34D, command.getTint());
        assertEquals(ProportionalFontExample.LAYER, command.getLayer());
        commands.readEntry(1, command);
        assertEquals(103.0F, command.getX());
        commands.readEntry(11, command);
        assertEquals(4.0F, command.getX());
        assertEquals(81.0F, command.getY());
        commands.readEntry(12, command);
        assertEquals(10.0F, command.getX());
        // g of glyph, below the base line
        commands.readEntry(15, command);
        assertEquals(9, command.getSourceHeight());
        commands.readEntry(43, command);
        assertEquals(4.0F, command.getX());
        assertEquals(5.0F, command.getY());
        // 1250: advances 4, 6, 6 and 6, the last digit ending at the margin
        commands.readEntry(48, command);
        assertEquals(ProportionalFontExample.WIDTH - 4.0F - 22, command.getX());
        assertEquals(3, command.getSourceWidth());
    }
}
