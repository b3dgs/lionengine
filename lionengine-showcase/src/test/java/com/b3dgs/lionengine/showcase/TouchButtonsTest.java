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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;

/**
 * Test {@link TouchButtons}: the actions held by a finger on a button, the disabled state, one button hidden and the
 * places on a button (ADR-0145, ADR-0472). What the areas do of several fingers is tested by {@code input-api}.
 */
final class TouchButtonsTest
{
    /** Side of the buttons. */
    private static final double SIDE = 64.0;
    /** Middle of a button from its edges. */
    private static final double MIDDLE = SIDE / 2.0;
    /** Left edge of the jump button. */
    private static final double JUMP_X = 200.0;
    /** Walk. */
    private static final Action MOVE = Action.analog(0, "move");
    /** Jump. */
    private static final Action JUMP = Action.digital(1, "jump");

    /** The touches. */
    private final InputState state = new InputState(new BindingsBuilder().declare(MOVE).declare(JUMP).build());
    /** The buttons. */
    private final TouchButtons buttons = new TouchButtons(state);
    /** A button on the left. */
    private final int left = buttons.addNegative("<", MOVE, 0.0, 0.0, SIDE, SIDE);
    /** A button on its right. */
    private final int right = buttons.add(">", MOVE, SIDE, 0.0, SIDE, SIDE);
    /** The jump button. */
    private final int jump = buttons.add("JUMP", JUMP, JUMP_X, 0.0, SIDE, SIDE);

    /**
     * Creates the test.
     */
    TouchButtonsTest()
    {
        super();
    }

    /**
     * Puts a finger on the row of the buttons and runs one step.
     *
     * @param pointer The pointer.
     * @param x The horizontal position.
     */
    private void touch(int pointer, double x)
    {
        state.setPointer(pointer, x, MIDDLE, true);
        state.advance();
    }

    /**
     * The buttons are numbered in the order of addition; disabled, a finger on one does nothing, as the desktop mouse.
     */
    @Test
    void testDisabled()
    {
        assertEquals(0, left);
        assertEquals(1, right);
        assertFalse(buttons.isEnabled());

        touch(0, JUMP_X + MIDDLE);

        assertFalse(state.isDown(JUMP));
        assertFalse(buttons.isOnButton(JUMP_X, 0.0));
    }

    /**
     * A finger holds the action of its button, pressed in the first step only.
     */
    @Test
    void testHold()
    {
        buttons.setEnabled(true);
        assertTrue(buttons.isEnabled());

        touch(0, JUMP_X + MIDDLE);
        assertTrue(state.wasPressed(JUMP));
        touch(1, MIDDLE);
        assertFalse(state.wasPressed(JUMP));
        assertTrue(state.isDown(JUMP));
        assertEquals(-1.0, state.getValue(MOVE));
        touch(1, SIDE + MIDDLE);
        assertEquals(1.0, state.getValue(MOVE));
        assertTrue(buttons.isOnButton(MIDDLE, MIDDLE));
        assertFalse(buttons.isOnButton(MIDDLE, SIDE + 1.0));
    }

    /**
     * A button hidden holds nothing and is no place of a button.
     */
    @Test
    void testShown()
    {
        buttons.setEnabled(true);
        buttons.setShown(jump, false);
        touch(0, JUMP_X + MIDDLE);
        assertFalse(state.isDown(JUMP));
        assertFalse(buttons.isOnButton(JUMP_X + MIDDLE, MIDDLE));

        buttons.setShown(jump, true);
        touch(0, JUMP_X + MIDDLE);
        assertTrue(state.wasPressed(JUMP));
    }
}
