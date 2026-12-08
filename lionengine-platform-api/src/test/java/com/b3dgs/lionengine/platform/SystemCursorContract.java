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
package com.b3dgs.lionengine.platform;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Contract suite of {@link SystemCursor} (REQ-PLATFORM-004, ADR-0020, ADR-0045, ADR-0277).
 *
 * <p>
 * Published in the {@code platform-api} test JAR: an implementation binds it by extending this class and creating a
 * cursor that the game has not set. The value given is read back as it was given; what the window system does with it
 * is checked by the platform tests of each implementation.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class SystemCursorContract
{
    /**
     * Creates the cursor under test, not set by the game.
     *
     * @return The cursor.
     */
    protected abstract SystemCursor createCursor();

    /**
     * The system cursor is visible until the game hides it.
     */
    @Test
    void testInitial()
    {
        assertTrue(createCursor().isVisible());
    }

    /**
     * The value is read back as given, and the last one wins.
     */
    @Test
    void testVisible()
    {
        final SystemCursor cursor = createCursor();

        cursor.setVisible(false);
        assertFalse(cursor.isVisible());
        cursor.setVisible(true);
        assertTrue(cursor.isVisible());
        cursor.setVisible(false);
        assertFalse(cursor.isVisible());
    }

    /**
     * Giving the value already set keeps it.
     */
    @Test
    void testSameValue()
    {
        final SystemCursor cursor = createCursor();

        cursor.setVisible(true);
        assertTrue(cursor.isVisible());
        cursor.setVisible(false);
        cursor.setVisible(false);
        assertFalse(cursor.isVisible());
    }
}
