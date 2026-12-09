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

import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;

/**
 * Tests the keys of the demo: each action has its two keys, and two opposite actions read as a direction (ADR-0304).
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
     * The arrows and the letters steer and change the speed.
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
     * The escape key is the quit action, pressed once.
     */
    @Test
    void testQuit()
    {
        assertFalse(input.wasPressed(Keys.QUIT));

        input.press(Key.ESCAPE);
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
