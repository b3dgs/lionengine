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
package com.b3dgs.lionengine.showcase.hollow;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

/**
 * Tests of the options of the menu: the list with and without the CRT, and the labels (REQ-DOC-001, ADR-0183).
 */
final class MenuEntryTest
{
    /**
     * Creates the test.
     */
    MenuEntryTest()
    {
        super();
    }

    /**
     * A platform with the CRT lists every option in order; one without it lists the same ones but the CRT; the arrays
     * are shared.
     */
    @Test
    void testList()
    {
        assertArrayEquals(MenuEntry.values(), MenuEntry.list(true));
        assertArrayEquals(new MenuEntry[]
        {
            MenuEntry.PLAY, MenuEntry.FOES, MenuEntry.DISPLAY, MenuEntry.RESOLUTION, MenuEntry.MUSIC,
            MenuEntry.EFFECTS, MenuEntry.QUIT
        }, MenuEntry.list(false));
        assertSame(MenuEntry.list(true), MenuEntry.list(true));
        assertSame(MenuEntry.list(false), MenuEntry.list(false));
        assertEquals(MenuEntry.PLAY, MenuEntry.list(false)[0]);
        assertEquals(MenuEntry.QUIT, MenuEntry.list(true)[MenuEntry.list(true).length - 1]);
    }

    /**
     * Each option has its own label, which is not empty.
     */
    @Test
    void testLabels()
    {
        final Set<String> labels = new HashSet<>();
        for (final MenuEntry entry : MenuEntry.values())
        {
            assertFalse(entry.getLabel().isEmpty());
            labels.add(entry.getLabel());
        }
        assertEquals(MenuEntry.values().length, labels.size());
        assertEquals("PLAY", MenuEntry.PLAY.getLabel());
        assertEquals("QUIT", MenuEntry.QUIT.getLabel());
    }
}
