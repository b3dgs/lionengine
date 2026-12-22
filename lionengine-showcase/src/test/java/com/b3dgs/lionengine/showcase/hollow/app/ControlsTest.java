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
package com.b3dgs.lionengine.showcase.hollow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;

/**
 * Tests of the controls of the game: the keys that walk, run and swing, the belt keys, the keys and buttons of the
 * menu and of the backpack, and the pointer (REQ-DOC-001, ADR-0183).
 */
final class ControlsTest
{
    /** Tolerance of the values. */
    private static final double DELTA = 1.0e-9;
    /** Horizontal position of the pointer, in pixels. */
    private static final double POINTER_X = 123.0;
    /** Vertical position of the pointer, in pixels. */
    private static final double POINTER_Y = 45.0;

    /** The controls. */
    private final Controls controls = new Controls(new Settings());
    /** The state of the input, which a test presses. */
    private final InputState state = controls.getInput().getState();

    /**
     * Creates the test.
     */
    ControlsTest()
    {
        super();
    }

    /**
     * Presses a key or a button and plays one step of the input.
     *
     * @param code The code.
     */
    private void press(int code)
    {
        state.press(code);
        controls.advance();
    }

    /**
     * Releases a key or a button and plays one step of the input.
     *
     * @param code The code.
     */
    private void release(int code)
    {
        state.release(code);
        controls.advance();
    }

    /**
     * The arrows and the keys W, A, S and D walk, and the key still held walks when the opposite one is released.
     */
    @Test
    void testMove()
    {
        controls.advance();
        assertEquals(0.0, controls.getMoveX(), DELTA);
        assertEquals(0.0, controls.getMoveY(), DELTA);

        press(Key.RIGHT);
        assertEquals(1.0, controls.getMoveX(), DELTA);
        press(Key.LEFT);
        release(Key.RIGHT);
        assertEquals(-1.0, controls.getMoveX(), DELTA);
        release(Key.LEFT);
        press(Key.D);
        assertEquals(1.0, controls.getMoveX(), DELTA);
        release(Key.D);
        press(Key.A);
        assertEquals(-1.0, controls.getMoveX(), DELTA);
        release(Key.A);

        press(Key.UP);
        assertEquals(1.0, controls.getMoveY(), DELTA);
        release(Key.UP);
        press(Key.DOWN);
        assertEquals(-1.0, controls.getMoveY(), DELTA);
        release(Key.DOWN);
        press(Key.W);
        assertEquals(1.0, controls.getMoveY(), DELTA);
        release(Key.W);
        press(Key.S);
        assertEquals(-1.0, controls.getMoveY(), DELTA);
        release(Key.S);
        assertEquals(0.0, controls.getMoveY(), DELTA);
    }

    /**
     * Either shift key runs, for as long as it is held.
     */
    @Test
    void testRun()
    {
        controls.advance();
        assertFalse(controls.isRun());

        press(Key.SHIFT_LEFT);
        assertTrue(controls.isRun());
        release(Key.SHIFT_LEFT);
        assertFalse(controls.isRun());
        press(Key.SHIFT_RIGHT);
        assertTrue(controls.isRun());
    }

    /**
     * The space bar swings, and so does the left button when the screen of the backpack leaves it to the hunt.
     */
    @Test
    void testSwing()
    {
        controls.advance();
        assertFalse(controls.isSwing(true));

        press(PointerButton.LEFT);
        assertTrue(controls.isSwing(true));
        assertFalse(controls.isSwing(false));
        release(PointerButton.LEFT);
        press(Key.SPACE);
        assertTrue(controls.isSwing(false));
        assertTrue(controls.isSwing(true));
        release(Key.SPACE);
        assertFalse(controls.isSwing(true));
    }

    /**
     * The right button raises the shield while held, when the screen of the backpack leaves the pointer to the hunt.
     */
    @Test
    void testGuard()
    {
        controls.advance();
        assertFalse(controls.isGuard(true));

        press(PointerButton.RIGHT);
        assertTrue(controls.isGuard(true));
        assertFalse(controls.isGuard(false));
        assertFalse(controls.isSwing(true));
        release(PointerButton.RIGHT);
        assertFalse(controls.isGuard(true));
    }

    /**
     * Each key from 1 to 4 asks the flask of its cell for the step it was pressed in.
     */
    @Test
    void testBelt()
    {
        controls.advance();
        assertEquals(-1, controls.getBelt());

        final int[] keys =
        {
            Key.DIGIT_1, Key.DIGIT_2, Key.DIGIT_3, Key.DIGIT_4
        };
        for (int cell = 0; cell < keys.length; cell++)
        {
            press(keys[cell]);
            assertEquals(cell, controls.getBelt());
            controls.advance();
            assertEquals(-1, controls.getBelt());
            release(keys[cell]);
        }
    }

    /**
     * Enter and the left button confirm, in the step of the press only.
     */
    @Test
    void testConfirm()
    {
        controls.advance();
        assertFalse(controls.wasConfirm());

        press(Key.ENTER);
        assertTrue(controls.wasConfirm());
        controls.advance();
        assertFalse(controls.wasConfirm());
        release(Key.ENTER);

        press(PointerButton.LEFT);
        assertTrue(controls.wasConfirm());
        release(PointerButton.LEFT);
        assertFalse(controls.wasConfirm());
    }

    /**
     * The keys of the backpack, of the pause and of the way back, and the right button and the control keys.
     */
    @Test
    void testKeys()
    {
        final Object[][] bindings =
        {
            {
                Key.I, Controls.BAG
            },
            {
                Key.TAB, Controls.BAG
            },
            {
                Key.P, Controls.PAUSE
            },
            {
                Key.ESCAPE, Controls.BACK
            },
            {
                PointerButton.RIGHT, Controls.USE
            },
            {
                Key.UP, Controls.UP
            },
            {
                Key.DOWN, Controls.DOWN
            },
            {
                Key.LEFT, Controls.LEFT
            },
            {
                Key.RIGHT, Controls.RIGHT
            },
            {
                Key.ENTER, Controls.CONFIRM
            },
            {
                PointerButton.LEFT, Controls.CLICK
            }
        };
        controls.advance();
        for (final Object[] binding : bindings)
        {
            final int code = (Integer) binding[0];
            final Action action = (Action) binding[1];
            assertFalse(controls.getInput().wasPressed(action));
            press(code);
            assertTrue(controls.getInput().wasPressed(action), action.name());
            release(code);
        }
        press(Key.CONTROL_LEFT);
        assertTrue(state.isDown(Controls.SPLIT));
        release(Key.CONTROL_LEFT);
        press(Key.CONTROL_RIGHT);
        assertTrue(state.isDown(Controls.SPLIT));
    }

    /**
     * The pointer position is in pixels of the frame, and tells whether it is inside.
     */
    @Test
    void testPointer()
    {
        state.setPointer(0, POINTER_X, POINTER_Y, true);
        controls.advance();

        assertEquals(POINTER_X, controls.getPointerX(), DELTA);
        assertEquals(POINTER_Y, controls.getPointerY(), DELTA);
        assertTrue(controls.isPointerInside());

        state.setPointer(0, POINTER_X, POINTER_Y, false);
        controls.advance();
        assertFalse(controls.isPointerInside());
        assertSame(state, controls.getInput().getState());
    }

    /**
     * Every action has its own identifier.
     */
    @Test
    void testActions()
    {
        final Action[] actions =
        {
            Controls.MOVE_X, Controls.MOVE_Y, Controls.RUN, Controls.SWING, Controls.BAG, Controls.SPLIT,
            Controls.USE, Controls.UP, Controls.DOWN, Controls.LEFT, Controls.RIGHT, Controls.CONFIRM, Controls.BACK,
            Controls.PAUSE, Controls.CLICK, Controls.BELT_1, Controls.BELT_2, Controls.BELT_3, Controls.BELT_4,
            Controls.ZOOM_IN, Controls.ZOOM_OUT
        };
        final Set<Integer> ids = new HashSet<>();
        for (final Action action : actions)
        {
            assertTrue(ids.add(action.id()), action.name());
        }
        assertEquals(actions.length, ids.size());
    }
}
