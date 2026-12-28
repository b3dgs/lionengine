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
package com.b3dgs.lionengine.platform.android;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Tests on the JVM the plain Java parts of the text entry: the height the keyboard covers and the caret of the input
 * method (REQ-PLATFORM-010, ADR-0550).
 */
final class AndroidTextEntryTest
{
    /**
     * Creates the test.
     */
    AndroidTextEntryTest()
    {
        super();
    }

    /**
     * The height is what the visible part of the window leaves of the surface, while the entry is started.
     */
    @Test
    void testCovered()
    {
        assertEquals(400, AndroidTextEntry.getCovered(true, 1080, 680));
        assertEquals(0, AndroidTextEntry.getCovered(true, 1000, 1080));
        assertEquals(0, AndroidTextEntry.getCovered(false, 1080, 680));
    }

    /**
     * A positive position counts from the end of the text, any other from its start, and the caret stays in the text.
     */
    @Test
    void testCaret()
    {
        assertEquals(4, AndroidConnection.getCaret(4, 1));
        assertEquals(4, AndroidConnection.getCaret(4, 3));
        assertEquals(0, AndroidConnection.getCaret(4, 0));
        assertEquals(0, AndroidConnection.getCaret(4, -2));
    }
}
