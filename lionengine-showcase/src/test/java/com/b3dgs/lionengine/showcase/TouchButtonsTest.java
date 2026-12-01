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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;

/**
 * Test {@link TouchButtons}: the buttons held by any finger, the press edge, several fingers, the edges of a button
 * and the disabled state (ADR-0145).
 */
final class TouchButtonsTest
{
    /** Side of the buttons. */
    private static final double SIDE = 64.0;

    /** The touches. */
    private final InputState state = new InputState(new BindingsBuilder().build());
    /** The buttons. */
    private final TouchButtons buttons = new TouchButtons(2);
    /** A button on the left. */
    private final int left = buttons.add("<", 0.0, 0.0, SIDE, SIDE);
    /** A button on the right. */
    private final int right = buttons.add(">", 100.0, 0.0, SIDE, SIDE);

    /**
     * Creates the test.
     */
    TouchButtonsTest()
    {
        super();
    }

    /**
     * Sets a pointer and runs one step.
     *
     * @param pointer The pointer.
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param inside {@code true} while the finger touches.
     */
    private void touch(int pointer, double x, double y, boolean inside)
    {
        state.setPointer(pointer, x, y, inside);
        state.advance();
        buttons.update(state);
    }

    /**
     * The buttons are numbered in the order of addition and refuse one beyond the capacity.
     */
    @Test
    void testAdd()
    {
        assertEquals(0, left);
        assertEquals(1, right);
        assertThrows(IllegalStateException.class, () -> buttons.add("X", 0.0, 0.0, 1.0, 1.0));
    }

    /**
     * Disabled, a finger on a button does nothing, as the desktop mouse.
     */
    @Test
    void testDisabled()
    {
        assertFalse(buttons.isEnabled());

        touch(0, SIDE / 2.0, SIDE / 2.0, true);

        assertFalse(buttons.isDown(left));
        assertFalse(buttons.wasPressed(left));
    }

    /**
     * A finger holds a button while it touches it, pressed in the first step only; a finger outside the frame or off
     * every button holds nothing.
     */
    @Test
    void testHold()
    {
        buttons.enable();
        assertTrue(buttons.isEnabled());

        touch(0, SIDE / 2.0, SIDE / 2.0, true);
        assertTrue(buttons.isDown(left));
        assertTrue(buttons.wasPressed(left));
        assertFalse(buttons.isDown(right));

        touch(0, SIDE, SIDE, true);
        assertTrue(buttons.isDown(left));
        assertFalse(buttons.wasPressed(left));

        touch(0, SIDE + 1.0, SIDE / 2.0, true);
        assertFalse(buttons.isDown(left));

        touch(0, SIDE / 2.0, SIDE / 2.0, false);
        assertFalse(buttons.isDown(left));
        assertFalse(buttons.wasPressed(left));
    }

    /**
     * Two fingers hold two buttons at once; the second finger alone keeps its button held.
     */
    @Test
    void testFingers()
    {
        buttons.enable();
        state.setPointer(0, SIDE / 2.0, SIDE / 2.0, true);
        touch(InputState.POINTERS - 1, 100.0 + SIDE / 2.0, SIDE / 2.0, true);

        assertTrue(buttons.isDown(left));
        assertTrue(buttons.isDown(right));
        assertTrue(buttons.wasPressed(right));

        touch(0, SIDE / 2.0, SIDE / 2.0, false);

        assertFalse(buttons.isDown(left));
        assertTrue(buttons.isDown(right));
        assertFalse(buttons.wasPressed(right));
    }
}
