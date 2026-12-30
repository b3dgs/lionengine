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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import android.view.KeyEvent;

import org.junit.jupiter.api.Test;

/**
 * Test on the JVM what asks for the menu to cut, copy, paste and select by touch, and the keys of its actions
 * (REQ-PLATFORM-011, REQ-UI-009).
 */
final class AndroidEditMenuTest
{
    /** Time of a long press, in milliseconds. */
    private static final long LONG_PRESS = 400L;

    /**
     * Creates the test.
     */
    AndroidEditMenuTest()
    {
        super();
    }

    /**
     * Each action is the key of a keyboard with the control key; another action is none.
     */
    @Test
    void testKeys()
    {
        assertEquals(KeyEvent.KEYCODE_X, AndroidEditMenu.getKey(android.R.id.cut));
        assertEquals(KeyEvent.KEYCODE_C, AndroidEditMenu.getKey(android.R.id.copy));
        assertEquals(KeyEvent.KEYCODE_V, AndroidEditMenu.getKey(android.R.id.paste));
        assertEquals(KeyEvent.KEYCODE_V, AndroidEditMenu.getKey(android.R.id.pasteAsPlainText));
        assertEquals(KeyEvent.KEYCODE_A, AndroidEditMenu.getKey(android.R.id.selectAll));
        assertEquals(KeyEvent.KEYCODE_UNKNOWN, AndroidEditMenu.getKey(android.R.id.undo));
    }

    /**
     * A drag, which selects, or a long press asks for the menu; a tap, which moves the caret, does not.
     */
    @Test
    void testAsked()
    {
        assertFalse(AndroidEditMenu.isAsked(false, LONG_PRESS - 1L, LONG_PRESS));
        assertTrue(AndroidEditMenu.isAsked(false, LONG_PRESS, LONG_PRESS));
        assertTrue(AndroidEditMenu.isAsked(true, 0L, LONG_PRESS));
    }
}
