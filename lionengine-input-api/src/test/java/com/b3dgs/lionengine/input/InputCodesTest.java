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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link InputCodes}, {@link Key}, {@link PointerButton} and {@link GamepadButton} (REQ-IN-001, ADR-0096).
 */
final class InputCodesTest
{
    /**
     * Checks the constants of one device class: each is in the device range, unique, and named by the prefix and its
     * field name.
     *
     * @param type The constant class.
     * @param prefix The name prefix.
     * @param first The first code of the range.
     * @param codes The codes seen so far.
     * @return The number of constants.
     * @throws IllegalAccessException If a field cannot be read.
     */
    private static int check(Class<?> type, String prefix, int first, Set<Integer> codes) throws IllegalAccessException
    {
        int count = 0;
        for (final Field field : type.getDeclaredFields())
        {
            if (Modifier.isPublic(field.getModifiers()) && field.getType() == int.class)
            {
                final int code = field.getInt(null);
                assertTrue(code >= first && code < first + 0x100, field.getName());
                assertTrue(codes.add(Integer.valueOf(code)), field.getName());
                assertEquals(prefix + field.getName(), InputCodes.getName(code));
                assertEquals(code, InputCodes.getCode(prefix + field.getName()));
                assertTrue(InputCodes.isCode(code));
                assertTrue(InputCodes.isName(prefix + field.getName()));
                count++;
            }
        }
        return count;
    }

    /**
     * Every constant has its range, a unique code and its definition-file name, both ways.
     *
     * @throws IllegalAccessException If a field cannot be read.
     */
    @Test
    void testConstants() throws IllegalAccessException
    {
        final Set<Integer> codes = new HashSet<>();

        assertEquals(69, check(Key.class, InputCodes.KEY_PREFIX, 0x0100, codes));
        assertEquals(3, check(PointerButton.class, InputCodes.POINTER_PREFIX, 0x0200, codes));
        assertEquals(14, check(GamepadButton.class, InputCodes.GAMEPAD_PREFIX, 0x0300, codes));
        assertEquals(Key.NAMES.length + PointerButton.NAMES.length + GamepadButton.NAMES.length, codes.size());
    }

    /**
     * Examples of names.
     */
    @Test
    void testNames()
    {
        assertEquals("KEY_SPACE", InputCodes.getName(Key.SPACE));
        assertEquals("KEY_DIGIT_0", InputCodes.getName(Key.DIGIT_0));
        assertEquals("POINTER_LEFT", InputCodes.getName(PointerButton.LEFT));
        assertEquals("GAMEPAD_LEFT_SHOULDER", InputCodes.getName(GamepadButton.LEFT_SHOULDER));
        assertEquals(Key.A, InputCodes.getCode("KEY_A"));
        assertEquals(0x0100, Key.A);
        assertEquals(0x0200, PointerButton.LEFT);
        assertEquals(0x0300, GamepadButton.A);
    }

    /**
     * Values that are no code are refused.
     *
     * @param code The value.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        -1, 0, 0x00FF, 0x0145, 0x0203, 0x030E, 0x0400, Integer.MAX_VALUE, Integer.MIN_VALUE
    })
    void testUnknownCode(int code)
    {
        assertFalse(InputCodes.isCode(code));
        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                            () -> InputCodes.getName(code));
        assertEquals(InputCodes.ERROR_CODE + code, error.getMessage());
    }

    /**
     * Strings that name no code are refused; names are case-sensitive and need their prefix.
     *
     * @param name The string.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "", "SPACE", "key_space", "KEY_space", "KEY_SPACE ", "KEY_LEFT_SHOULDER", "GAMEPAD_SPACE", "POINTER_A"
    })
    void testUnknownName(String name)
    {
        assertFalse(InputCodes.isName(name));
        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                            () -> InputCodes.getCode(name));
        assertEquals(InputCodes.ERROR_NAME + name, error.getMessage());
    }

    /**
     * The constant holders cannot be instantiated.
     *
     * @param type The constant holder.
     * @throws ReflectiveOperationException If the constructor cannot be reached.
     */
    @ParameterizedTest
    @ValueSource(classes =
    {
        InputCodes.class, Key.class, PointerButton.class, GamepadButton.class
    })
    void testNoInstance(Class<?> type) throws ReflectiveOperationException
    {
        final Constructor<?> constructor = type.getDeclaredConstructor();
        constructor.setAccessible(true);

        final InvocationTargetException error = assertThrows(InvocationTargetException.class, constructor::newInstance);
        assertInstanceOf(UnsupportedOperationException.class, error.getCause());
    }

    /**
     * A {@code null} name is no name.
     */
    @Test
    void testNullName()
    {
        assertFalse(InputCodes.isName(null));
        assertThrows(IllegalArgumentException.class, () -> InputCodes.getCode(null));
    }
}
