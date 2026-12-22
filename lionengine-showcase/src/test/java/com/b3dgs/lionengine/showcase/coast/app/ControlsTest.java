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
package com.b3dgs.lionengine.showcase.coast.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;

/**
 * Tests of {@link Controls}: each binding of the keyboard, the mouse and the gamepad drives its accessor, held or on
 * the step of its press only.
 */
final class ControlsTest
{
    /** The controls. */
    private final Controls controls = new Controls();
    /** The input state the devices write to. */
    private final InputState input = controls.getInput().getState();

    /**
     * Creates the test.
     */
    ControlsTest()
    {
        super();
    }

    /**
     * Checks that a code is read while it is held.
     *
     * @param code The code.
     * @param accessor The accessor.
     */
    private void assertHeld(int code, BooleanSupplier accessor)
    {
        assertFalse(accessor.getAsBoolean());
        input.press(code);
        controls.advance();
        assertTrue(accessor.getAsBoolean());
        controls.advance();
        assertTrue(accessor.getAsBoolean());
        input.release(code);
        controls.advance();
        assertFalse(accessor.getAsBoolean());
    }

    /**
     * Checks that a code is read at the step of its press only.
     *
     * @param code The code.
     * @param accessor The accessor.
     */
    private void assertPressed(int code, BooleanSupplier accessor)
    {
        assertFalse(accessor.getAsBoolean());
        input.press(code);
        controls.advance();
        assertTrue(accessor.getAsBoolean());
        controls.advance();
        assertFalse(accessor.getAsBoolean());
        input.release(code);
        controls.advance();
        assertFalse(accessor.getAsBoolean());
    }

    /**
     * The keys and the D-pad steer fully, to the left or to the right.
     */
    @Test
    void testSteerKeys()
    {
        final int[] left =
        {
            Key.LEFT, Key.A, GamepadButton.DPAD_LEFT
        };
        final int[] right =
        {
            Key.RIGHT, Key.D, GamepadButton.DPAD_RIGHT
        };
        for (int i = 0; i < left.length; i++)
        {
            input.press(left[i]);
            controls.advance();
            assertEquals(-1.0, controls.getSteer());
            input.release(left[i]);
            input.press(right[i]);
            controls.advance();
            assertEquals(1.0, controls.getSteer());
            input.release(right[i]);
            controls.advance();
            assertEquals(0.0, controls.getSteer());
        }
    }

    /**
     * The left stick steers as far as it is pushed.
     */
    @Test
    void testSteerStick()
    {
        input.setAxis(GamepadAxis.LEFT_X, -0.5);
        controls.advance();
        final double half = controls.getSteer();
        assertTrue(half < -0.2 && half > -0.8, String.valueOf(half));

        input.setAxis(GamepadAxis.LEFT_X, 1.0);
        controls.advance();
        assertEquals(1.0, controls.getSteer());
        input.setAxis(GamepadAxis.LEFT_X, 0.05);
        controls.advance();
        assertEquals(0.0, controls.getSteer(), "Inside the dead zone");
    }

    /**
     * The throttle is open while one of its keys or its button is held.
     *
     * @param code The code.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        Key.UP, Key.W, GamepadButton.A
    })
    void testGas(int code)
    {
        assertHeld(code, controls::isGas);
        assertFalse(controls.isBrake());
    }

    /**
     * The brake is held while one of its keys or its button is held.
     *
     * @param code The code.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        Key.DOWN, Key.S, GamepadButton.X
    })
    void testBrake(int code)
    {
        assertHeld(code, controls::isBrake);
        assertFalse(controls.isGas());
    }

    /**
     * The right trigger opens the throttle and the left one brakes, past their dead zone.
     */
    @Test
    void testTriggers()
    {
        input.setAxis(GamepadAxis.RIGHT_TRIGGER, 0.05);
        controls.advance();
        assertFalse(controls.isGas());
        input.setAxis(GamepadAxis.RIGHT_TRIGGER, 0.6);
        controls.advance();
        assertTrue(controls.isGas());
        assertFalse(controls.isBrake());

        input.setAxis(GamepadAxis.RIGHT_TRIGGER, 0.0);
        input.setAxis(GamepadAxis.LEFT_TRIGGER, 0.6);
        controls.advance();
        assertFalse(controls.isGas());
        assertTrue(controls.isBrake());
    }

    /**
     * The turbo fires on the press of its key or its buttons.
     *
     * @param code The code.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        Key.SPACE, GamepadButton.Y, GamepadButton.RIGHT_SHOULDER
    })
    void testTurbo(int code)
    {
        assertPressed(code, controls::wasTurbo);
    }

    /**
     * The pause is read on the press of its key or its button.
     *
     * @param code The code.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        Key.P, GamepadButton.START
    })
    void testPause(int code)
    {
        assertPressed(code, controls::wasPause);
    }

    /**
     * The way back is read on the press of its keys, the one of Android included, or its button.
     *
     * @param code The code.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        Key.ESCAPE, Key.BACK, GamepadButton.B
    })
    void testBack(int code)
    {
        assertPressed(code, controls::wasBack);
    }

    /**
     * The confirmation is read on the press of its key, its button or the mouse, wherever the mouse is.
     *
     * @param code The code.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        Key.ENTER, GamepadButton.A, PointerButton.LEFT
    })
    void testConfirm(int code)
    {
        input.setPointer(0, 50.0, 300.0, true);
        controls.advance();
        assertPressed(code, controls::wasConfirm);
    }

    /**
     * Without touch the place of the virtual buttons does nothing: the mouse is no finger.
     */
    @Test
    void testNoTouch()
    {
        input.setPointer(0, 50.0, 300.0, true);
        controls.advance();

        assertFalse(controls.isTouch());
        assertEquals(0.0, controls.getSteer());
        assertFalse(controls.isGas());
        assertFalse(controls.wasConfirm());
    }
}
