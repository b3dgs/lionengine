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
package com.b3dgs.lionengine.showcase.colonnade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;

/**
 * Tests the keys of the demo: each direction has its keys and its buttons, and two opposite ones cancel each other
 * (ADR-0304).
 */
final class KeysTest
{
    /** Tolerance of the comparisons. */
    private static final double DELTA = 1.0e-9;

    /** The input state, with the bindings of the demo. */
    private final InputState input = new InputState(Keys.createBindings());

    /**
     * Creates the test.
     */
    KeysTest()
    {
        super();
    }

    /**
     * Holds a key for a step and tells whether an action is down.
     *
     * @param key The key.
     * @return The direction read across the walk, then the key is released.
     */
    private double steer(int key)
    {
        input.press(key);
        input.advance();
        final double direction = Keys.axis(input, Keys.LEFT, Keys.RIGHT);
        input.release(key);
        input.advance();
        return direction;
    }

    /**
     * Holds a key for a step and reads the change of speed.
     *
     * @param key The key.
     * @return The direction read for the speed, then the key is released.
     */
    private double throttle(int key)
    {
        input.press(key);
        input.advance();
        final double direction = Keys.axis(input, Keys.SLOWER, Keys.FASTER);
        input.release(key);
        input.advance();
        return direction;
    }

    /**
     * The arrows, the letters and the directional pad steer and change the speed.
     */
    @Test
    void testBindings()
    {
        assertEquals(-1.0, steer(Key.LEFT), DELTA);
        assertEquals(-1.0, steer(Key.A), DELTA);
        assertEquals(1.0, steer(Key.RIGHT), DELTA);
        assertEquals(1.0, steer(Key.D), DELTA);
        assertEquals(1.0, throttle(Key.UP), DELTA);
        assertEquals(1.0, throttle(Key.W), DELTA);
        assertEquals(-1.0, throttle(Key.DOWN), DELTA);
        assertEquals(-1.0, throttle(Key.S), DELTA);
        assertEquals(0.0, steer(Key.UP), DELTA);
        assertEquals(-1.0, steer(GamepadButton.DPAD_LEFT), DELTA);
        assertEquals(1.0, steer(GamepadButton.DPAD_RIGHT), DELTA);
        assertEquals(1.0, throttle(GamepadButton.DPAD_UP), DELTA);
        assertEquals(-1.0, throttle(GamepadButton.DPAD_DOWN), DELTA);
    }

    /**
     * Two opposite keys held together give no direction.
     */
    @Test
    void testOppositeKeys()
    {
        input.press(Key.LEFT);
        input.press(Key.RIGHT);
        input.advance();

        assertEquals(0.0, Keys.axis(input, Keys.LEFT, Keys.RIGHT), DELTA);
    }

    /**
     * The left stick steers, and pushed away it makes the walk faster.
     */
    @Test
    void testStick()
    {
        input.setAxis(GamepadAxis.LEFT_X, 1.0);
        input.advance();
        assertEquals(1.0, input.getValue(Keys.STICK_X), DELTA);

        input.setAxis(GamepadAxis.LEFT_X, 0.0);
        input.setAxis(GamepadAxis.LEFT_Y, -1.0);
        input.advance();
        assertEquals(1.0, input.getValue(Keys.STICK_Y), DELTA);
    }

    /**
     * The escape key, the back key of a device and the button {@code B} are the quit action, pressed once.
     *
     * @param key The key or the button.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        Key.ESCAPE, Key.BACK, GamepadButton.B
    })
    void testQuit(int key)
    {
        assertFalse(input.wasPressed(Keys.QUIT));

        input.press(key);
        input.advance();

        assertTrue(input.wasPressed(Keys.QUIT));
    }

    /**
     * The class holds constants only.
     *
     * @throws NoSuchMethodException If the constructor is missing.
     */
    @Test
    void testNoInstance() throws NoSuchMethodException
    {
        final Constructor<Keys> constructor = Keys.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final InvocationTargetException exception = assertThrows(InvocationTargetException.class,
                                                                 constructor::newInstance);
        assertInstanceOf(UnsupportedOperationException.class, exception.getCause());
    }
}
