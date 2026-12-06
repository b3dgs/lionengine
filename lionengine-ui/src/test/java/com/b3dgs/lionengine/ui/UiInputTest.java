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
 * ADR-0200).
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
}
