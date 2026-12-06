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
        assertEquals(93.0F, commands.getX(0));
        assertEquals(42.0F, commands.getY(0));
        assertEquals(5, commands.getSourceWidth(0));
        assertEquals(7, commands.getSourceHeight(0));
        assertEquals(2.0F, commands.getScaleX(0));
        assertEquals(0xFFFFD34D, commands.getTint(0));
        assertEquals(ProportionalFontExample.LAYER, commands.getLayer(0));
        assertEquals(103.0F, commands.getX(1));
        assertEquals(4.0F, commands.getX(11));
        assertEquals(81.0F, commands.getY(11));
        assertEquals(10.0F, commands.getX(12));
        // g of glyph, below the base line
        assertEquals(9, commands.getSourceHeight(15));
        assertEquals(4.0F, commands.getX(43));
        assertEquals(5.0F, commands.getY(43));
        // 1250: advances 4, 6, 6 and 6, the last digit ending at the margin
        assertEquals(ProportionalFontExample.WIDTH - 4.0F - 22, commands.getX(48));
        assertEquals(3, commands.getSourceWidth(48));
    }
}
