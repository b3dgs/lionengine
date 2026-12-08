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
package com.b3dgs.lionengine.platform.lwjgl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.platform.SystemCursor;
import com.b3dgs.lionengine.platform.SystemCursorContract;

/**
 * Binds {@link SystemCursorContract} to {@link LwjglCursor}, and tests what it applies to a window: a change, once
 * (REQ-PLATFORM-004, ADR-0277).
 */
final class LwjglCursorTest extends SystemCursorContract
{
    /** Window handle of the tests. */
    private static final long WINDOW = 7L;

    @Override
    protected SystemCursor createCursor()
    {
        return new LwjglCursor();
    }

    /**
     * Nothing is applied until the cursor is hidden; a change is applied once; a change undone before the next frame
     * applies nothing.
     */
    @Test
    void testApply()
    {
        final LwjglCursor cursor = new LwjglCursor();
        final FakeGlfw glfw = new FakeGlfw();

        cursor.apply(glfw, WINDOW);
        cursor.setVisible(true);
        cursor.apply(glfw, WINDOW);
        assertEquals(0, glfw.getCursorCalls());

        cursor.setVisible(false);
        cursor.apply(glfw, WINDOW);
        cursor.apply(glfw, WINDOW);
        assertFalse(glfw.isCursorVisible());
        assertEquals(1, glfw.getCursorCalls());

        cursor.setVisible(true);
        cursor.setVisible(false);
        cursor.apply(glfw, WINDOW);
        assertEquals(1, glfw.getCursorCalls());

        cursor.setVisible(true);
        cursor.apply(glfw, WINDOW);
        assertTrue(glfw.isCursorVisible());
        assertEquals(2, glfw.getCursorCalls());
    }
}
