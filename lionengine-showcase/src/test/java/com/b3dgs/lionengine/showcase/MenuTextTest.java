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
package com.b3dgs.lionengine.showcase;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Test the text read from its source at each use (ADR-0223).
 */
final class MenuTextTest
{
    /** The current text of the source. */
    private String current = "ONE";

    /**
     * Creates the test.
     */
    MenuTextTest()
    {
        super();
    }

    /**
     * The characters follow the source.
     */
    @Test
    void testLive()
    {
        final MenuText text = new MenuText(() -> current);

        assertEquals(3, text.length());
        assertEquals('N', text.charAt(1));
        assertEquals("NE", text.subSequence(1, 3).toString());
        assertEquals("ONE", text.toString());

        current = "THREE";
        assertEquals(5, text.length());
        assertEquals('H', text.charAt(1));
        assertEquals("THREE", text.toString());
    }
}
