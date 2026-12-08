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
package com.b3dgs.lionengine.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link TextLine}: the view of one line of a text read by the font (REQ-UI-007, ADR-0276).
 */
final class TextLineTest
{
    /**
     * A view is empty until set, then reads the characters of its line only, follows the text it views, and copies
     * them only when asked for a string or a sub-sequence.
     */
    @Test
    void testView()
    {
        final TextLine line = new TextLine();
        assertEquals(0, line.length());
        assertEquals("", line.toString());

        final StringBuilder text = new StringBuilder("MOVE\nGO THERE");
        line.set(text, 5, text.length());
        assertEquals(8, line.length());
        assertEquals('G', line.charAt(0));
        assertEquals('E', line.charAt(7));
        assertEquals("GO THERE", line.toString());
        assertEquals("THE", line.subSequence(3, 6).toString());

        text.setCharAt(5, 'T');
        assertEquals('T', line.charAt(0));
        line.set(text, 0, 4);
        assertEquals("MOVE", line.toString());
    }
}
