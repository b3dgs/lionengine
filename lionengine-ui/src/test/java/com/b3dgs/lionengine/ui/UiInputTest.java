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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link UiInput}: defaults, every value set and read, and the refusals (REQ-UI-001, ADR-0198 decision 2,
 * ADR-0201).
 */
final class UiInputTest
{
    /**
     * Nothing is pressed or held and the pointer is at {@code (0, 0)}, outside, not hovering.
     */
    @Test
    void testDefaults()
    {
        final UiInput input = new UiInput();

        assertEquals(0.0, input.getPointerX());
        assertEquals(0.0, input.getPointerY());
        assertFalse(input.isPointerInside());
        assertFalse(input.isPointerHover());
        assertFalse(input.isPrimaryPressed());
        assertFalse(input.isPrimaryHeld());
        assertFalse(input.isPrimaryReleased());
        for (final Direction direction : Direction.values())
        {
            assertFalse(input.isHeld(direction));
        }
        assertFalse(input.isConfirmPressed());
        assertFalse(input.isBackPressed());
    }

    /**
     * Every value set is read back until set again.
     */
    @Test
    void testSet()
    {
        final UiInput input = new UiInput();

        input.setPointer(12.5, -3.25, true, true);
        input.setPrimary(true, true, false);
        input.setHeld(Direction.LEFT, true);
        input.setConfirmPressed(true);
        input.setBackPressed(true);

        assertEquals(12.5, input.getPointerX());
        assertEquals(-3.25, input.getPointerY());
        assertTrue(input.isPointerInside());
        assertTrue(input.isPointerHover());
        assertTrue(input.isPrimaryPressed());
        assertTrue(input.isPrimaryHeld());
        assertFalse(input.isPrimaryReleased());
        assertTrue(input.isHeld(Direction.LEFT));
        assertFalse(input.isHeld(Direction.RIGHT));
        assertTrue(input.isConfirmPressed());
        assertTrue(input.isBackPressed());

        input.setPrimary(false, false, true);
        input.setHeld(Direction.LEFT, false);
        assertTrue(input.isPrimaryReleased());
        assertFalse(input.isHeld(Direction.LEFT));
    }

    /**
     * A cleared input holds nothing: no press, no direction, no shortcut code, the pointer outside at its last
     * position.
     */
    @Test
    void testClear()
    {
        final UiInput input = new UiInput();
        input.setPointer(12.5, -3.25, true, true);
        input.setPrimary(true, true, true);
        input.setHeld(Direction.LEFT, true);
        input.setConfirmPressed(true);
        input.setBackPressed(true);
        assertTrue(input.addShortcut('M'));
        input.setSecondaryPressed(true);
        assertTrue(input.isSecondaryPressed());

        input.clear();

        assertFalse(input.isPointerInside());
        assertEquals(12.5, input.getPointerX());
        assertFalse(input.isPrimaryPressed() || input.isPrimaryHeld() || input.isPrimaryReleased());
        assertFalse(input.isHeld(Direction.LEFT));
        assertFalse(input.isConfirmPressed() || input.isBackPressed());
        assertFalse(input.isSecondaryPressed());
        assertEquals(0, input.getShortcutCount());
    }

    /**
     * A pointer position that is not finite and a {@code null} direction are refused, and nothing changes.
     */
    @Test
    void testRefused()
    {
        final UiInput input = new UiInput();
        input.setPointer(1.0, 2.0, true, false);

        assertThrows(IllegalArgumentException.class, () -> input.setPointer(Double.NaN, 0.0, false, true));
        assertThrows(IllegalArgumentException.class, () -> input.setPointer(0.0, Double.POSITIVE_INFINITY, false, true));
        assertThrows(IllegalArgumentException.class, () -> input.setHeld(null, true));
        assertThrows(IllegalArgumentException.class, () -> input.isHeld(null));

        assertEquals(1.0, input.getPointerX());
        assertEquals(2.0, input.getPointerY());
        assertTrue(input.isPointerInside());
        assertFalse(input.isPointerHover());
    }

    /**
     * The shortcut codes: none by default, kept in the order added up to {@value UiInput#MAX_SHORTCUTS}, removed by
     * {@link UiInput#clearShortcuts()}; a code past the maximum ignored, since the number of keys pressed is up to the
     * player (KIT-14, ADR-0467); a code meaning none and an index out of range refused, nothing changed.
     */
    @Test
    void testShortcuts()
    {
        final UiInput input = new UiInput();
        assertEquals(0, input.getShortcutCount());

        input.addShortcut('M');
        input.addShortcut(-7);
        input.addShortcut('M');
        input.addShortcut(Integer.MAX_VALUE);
        for (int i = input.getShortcutCount(); i < UiInput.MAX_SHORTCUTS; i++)
        {
            assertTrue(input.addShortcut(i));
        }
        assertEquals(UiInput.MAX_SHORTCUTS, input.getShortcutCount());
        assertEquals('M', input.getShortcut(0));
        assertEquals(-7, input.getShortcut(1));
        assertEquals('M', input.getShortcut(2));
        assertEquals(Integer.MAX_VALUE, input.getShortcut(3));
        assertFalse(input.addShortcut('S'));
        assertThrows(IllegalArgumentException.class, () -> input.getShortcut(-1));
        assertThrows(IllegalArgumentException.class, () -> input.getShortcut(UiInput.MAX_SHORTCUTS));
        assertEquals(UiInput.MAX_SHORTCUTS, input.getShortcutCount());

        input.clearShortcuts();
        assertEquals(0, input.getShortcutCount());
        assertThrows(IllegalArgumentException.class, () -> input.getShortcut(0));
        assertThrows(IllegalArgumentException.class, () -> input.addShortcut(Widget.NO_SHORTCUT));
        assertEquals(0, input.getShortcutCount());
        input.addShortcut('S');
        assertEquals(1, input.getShortcutCount());
        assertEquals('S', input.getShortcut(0));
    }
}
