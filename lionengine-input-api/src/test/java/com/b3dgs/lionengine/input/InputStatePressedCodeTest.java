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
package com.b3dgs.lionengine.input;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Test the key capture of {@link InputState}: the first button pressed in a step, bound or not (REQ-IN-006, REQ-IN-009,
 * REQ-IN-010, ADR-0111, ADR-0351).
 */
final class InputStatePressedCodeTest
{
    /** Action of the tests. */
    private static final Action FIRE = new Action(0, "fire", ActionKind.DIGITAL);
    /** Bindings of the tests: only {@code SPACE} is bound. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(FIRE, Key.SPACE).build();

    /**
     * No code before any press.
     */
    @Test
    void testInitial()
    {
        final InputState state = new InputState(BINDINGS);

        assertEquals(InputState.NO_CODE, state.getPressedCode());
        state.advance();
        assertEquals(InputState.NO_CODE, state.getPressedCode());
    }

    /**
     * A press is seen by the next step only, bound to an action or not, a pointer or gamepad button too; a held key
     * gives no new code.
     */
    @Test
    void testPerStep()
    {
        final InputState state = new InputState(BINDINGS);

        state.press(Key.Q);
        assertEquals(InputState.NO_CODE, state.getPressedCode());
        state.advance();
        assertEquals(Key.Q, state.getPressedCode());
        state.advance();
        assertEquals(InputState.NO_CODE, state.getPressedCode());

        state.press(Key.Q);
        state.advance();
        assertEquals(InputState.NO_CODE, state.getPressedCode());

        state.press(Key.SPACE);
        state.advance();
        assertEquals(Key.SPACE, state.getPressedCode());

        state.press(PointerButton.RIGHT);
        state.advance();
        assertEquals(PointerButton.RIGHT, state.getPressedCode());

        state.press(GamepadButton.A);
        state.advance();
        assertEquals(GamepadButton.A, state.getPressedCode());
    }

    /**
     * Several presses before one step give the first delivered; a tap is not lost; the others are not seen later.
     */
    @Test
    void testFirstOfSeveral()
    {
        final InputState state = new InputState(BINDINGS);

        state.press(Key.W);
        state.release(Key.W);
        state.press(Key.E);
        state.advance();
        assertEquals(Key.W, state.getPressedCode());
        state.advance();
        assertEquals(InputState.NO_CODE, state.getPressedCode());
    }

    /**
     * The key that started a capture, held, gives nothing; releasing it and pressing it again gives it.
     */
    @Test
    void testCaptureAfterStart()
    {
        final InputState state = new InputState(BINDINGS);
        state.press(Key.ENTER);
        state.advance();
        assertEquals(Key.ENTER, state.getPressedCode());

        state.advance();
        assertEquals(InputState.NO_CODE, state.getPressedCode());
        state.release(Key.ENTER);
        state.advance();
        assertEquals(InputState.NO_CODE, state.getPressedCode());
        state.press(Key.ENTER);
        state.advance();
        assertEquals(Key.ENTER, state.getPressedCode());
    }

    /**
     * The keys and the wheel notches added by ADR-0351 are captured like any press, a notch pressed and released in
     * the same step (REQ-IN-009, REQ-IN-010).
     */
    @Test
    void testZoomCodes()
    {
        final InputState state = new InputState(BINDINGS);
        for (final int code : new int[]
        {
            Key.MINUS, Key.EQUALS, Key.NUMPAD_ADD, Key.NUMPAD_SUBTRACT
        })
        {
            state.press(code);
            state.advance();
            assertEquals(code, state.getPressedCode());
            state.release(code);
        }
        for (final int code : new int[]
        {
            PointerButton.WHEEL_UP, PointerButton.WHEEL_DOWN
        })
        {
            state.press(code);
            state.release(code);
            state.advance();
            assertEquals(code, state.getPressedCode());
        }
    }

    /**
     * A step advanced from a recorded frame still takes the pressed code from the devices.
     */
    @Test
    void testRecordedFrame()
    {
        final InputState state = new InputState(BINDINGS);
        final ActionFrame frame = new ActionFrame(BINDINGS.getActions());

        state.press(Key.R);
        state.advance(frame);

        assertEquals(Key.R, state.getPressedCode());
    }
}
