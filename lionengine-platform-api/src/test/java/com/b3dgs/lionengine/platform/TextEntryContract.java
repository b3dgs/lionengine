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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Contract suite of {@link TextEntry} (REQ-PLATFORM-010, ADR-0020, ADR-0045, ADR-0550).
 *
 * <p>
 * Published in the {@code platform-api} test JAR: an implementation binds it by extending this class and creating an
 * entry that the game has not started, on a surface no keyboard covers.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class TextEntryContract
{
    /**
     * Creates the entry under test, not started.
     *
     * @return The entry.
     */
    protected abstract TextEntry createEntry();

    /**
     * An entry is not started until the game asks, and covers nothing.
     */
    @Test
    void testInitial()
    {
        final TextEntry entry = createEntry();

        assertFalse(entry.isStarted());
        assertEquals(0, entry.getCoveredHeight());
    }

    /**
     * An entry starts, starts again without an effect on its state, and stops once.
     */
    @Test
    void testStartStop()
    {
        final TextEntry entry = createEntry();

        entry.stop();
        assertFalse(entry.isStarted());
        entry.start();
        assertTrue(entry.isStarted());
        entry.start();
        assertTrue(entry.isStarted());
        entry.stop();
        assertFalse(entry.isStarted());
        entry.start();
        assertTrue(entry.isStarted());
    }

    /**
     * The caret moves whether the entry is started or not, and changes nothing else.
     */
    @Test
    void testCaret()
    {
        final TextEntry entry = createEntry();

        entry.setCaret(1.0, 2.0, 0.0);
        assertFalse(entry.isStarted());
        entry.start();
        entry.setCaret(3.0, 4.0, 8.0);
        entry.setCaret(3.0, 4.0, 8.0);
        assertTrue(entry.isStarted());
    }

    /**
     * A caret that is no place is refused.
     */
    @Test
    void testCaretInvalid()
    {
        final TextEntry entry = createEntry();

        assertThrows(IllegalArgumentException.class, () -> entry.setCaret(Double.NaN, 0.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> entry.setCaret(0.0, Double.POSITIVE_INFINITY, 1.0));
        assertThrows(IllegalArgumentException.class, () -> entry.setCaret(0.0, 0.0, -1.0));
    }
}
