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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link InputCodes}, {@link Key}, {@link PointerButton}, {@link GamepadButton} and {@link GamepadAxis}
 * (REQ-IN-001, REQ-IN-004, ADR-0096, ADR-0098).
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

        assertEquals(115, check(Key.class, InputCodes.KEY_PREFIX, 0x0100, codes));
        assertEquals(5, check(PointerButton.class, InputCodes.POINTER_PREFIX, 0x0200, codes));
        assertEquals(14, check(GamepadButton.class, InputCodes.GAMEPAD_PREFIX, 0x0300, codes));
        assertEquals(6, check(GamepadAxis.class, InputCodes.GAMEPAD_AXIS_PREFIX, 0x0400, codes));
        assertEquals(Key.NAMES.length + PointerButton.NAMES.length + GamepadButton.NAMES.length
                     + GamepadAxis.NAMES.length, codes.size());
        for (final Integer code : codes)
        {
            assertEquals(code.intValue() >= 0x0400, InputCodes.isAxis(code.intValue()));
        }
    }

    /**
     * Every code is of one kind, a key, a pointer button or a gamepad code, and its short name is its name without the
     * prefix of its device; a value that is no code is of none.
     */
    @Test
    void testKinds()
    {
        for (int code = -1; code <= InputCodes.LIMIT; code++)
        {
            final boolean defined = InputCodes.isCode(code);
            assertEquals(defined && code < PointerButton.FIRST, InputCodes.isKey(code));
            assertEquals(defined && code >= GamepadButton.FIRST, InputCodes.isGamepad(code));
            assertEquals(defined, InputCodes.isKey(code) || InputCodes.isPointer(code) || InputCodes.isGamepad(code));
            assertFalse(InputCodes.isPointer(code) && (InputCodes.isKey(code) || InputCodes.isGamepad(code)));
        }
        assertFalse(InputCodes.isKey(InputState.NO_CODE));
        assertFalse(InputCodes.isKey(Integer.MIN_VALUE));
        assertFalse(InputCodes.isGamepad(Integer.MAX_VALUE));

        assertEquals("SPACE", InputCodes.getShortName(Key.SPACE));
        assertEquals("WHEEL_UP", InputCodes.getShortName(PointerButton.WHEEL_UP));
        assertEquals("LEFT_SHOULDER", InputCodes.getShortName(GamepadButton.LEFT_SHOULDER));
        assertEquals("LEFT_X", InputCodes.getShortName(GamepadAxis.LEFT_X));
        assertThrows(IllegalArgumentException.class, () -> InputCodes.getShortName(InputState.NO_CODE));
    }

    /**
     * Every code has a label for a menu, without underscore, unique among the codes of its device; it is the short name
     * with spaces for all but ten codes.
     */
    @Test
    void testLabels()
    {
        final Set<String> labels = new HashSet<>();
        int codes = 0;
        int named = 0;
        for (int code = 0; code < InputCodes.LIMIT; code++)
        {
            if (InputCodes.isCode(code))
            {
                final String label = InputCodes.getLabel(code);
                assertFalse(label.isBlank(), InputCodes.getName(code));
                assertEquals(-1, label.indexOf('_'), label);
                assertTrue(labels.add((InputCodes.isAxis(code) ? 0x0300 : code & 0x0F00) + label), label);
                codes++;
                if (label.equals(InputCodes.getShortName(code).replace('_', ' ')))
                {
                    named++;
                }
            }
        }
        assertEquals(140, codes);
        assertEquals(130, named);
        assertThrows(IllegalArgumentException.class, () -> InputCodes.getLabel(InputState.NO_CODE));
    }

    /**
     * The label of a code.
     *
     * @param name The definition-file name of the code.
     * @param label The expected label.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "KEY_SPACE, SPACE", "KEY_PAGE_UP, PAGE UP", "KEY_CONTROL_LEFT, CONTROL LEFT", "KEY_NUMPAD_4, NUMPAD 4",
        "KEY_EQUAL, +", "KEY_MINUS, -", "KEY_NUMPAD_ADD, NUMPAD +", "KEY_NUMPAD_SUBTRACT, NUMPAD -",
        "POINTER_WHEEL_UP, WHEEL UP", "GAMEPAD_A, A", "GAMEPAD_DPAD_LEFT, DPAD LEFT", "GAMEPAD_LEFT_SHOULDER, LB",
        "GAMEPAD_RIGHT_SHOULDER, RB", "GAMEPAD_LEFT_STICK, LS", "GAMEPAD_RIGHT_STICK, RS",
        "GAMEPAD_AXIS_LEFT_TRIGGER, LT", "GAMEPAD_AXIS_RIGHT_TRIGGER, RT", "GAMEPAD_AXIS_LEFT_X, LEFT X"
    })
    void testLabel(String name, String label)
    {
        assertEquals(label, InputCodes.getLabel(InputCodes.getCode(name)));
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
        assertEquals("GAMEPAD_AXIS_LEFT_X", InputCodes.getName(GamepadAxis.LEFT_X));
        assertEquals(GamepadAxis.RIGHT_TRIGGER, InputCodes.getCode("GAMEPAD_AXIS_RIGHT_TRIGGER"));
        assertEquals(0x0400, GamepadAxis.LEFT_X);
    }

    /**
     * The keys and wheel codes of ADR-0351, then the keys of ADR-0465, come after the existing codes, which keep their
     * values, and are named in a definition file like the others.
     */
    @Test
    void testAppendedCodes()
    {
        assertEquals(0x0145, Key.BACK);
        assertEquals(0x0146, Key.MINUS);
        assertEquals(0x0147, Key.EQUAL);
        assertEquals(0x0148, Key.NUMPAD_ADD);
        assertEquals(0x0149, Key.NUMPAD_SUBTRACT);
        assertEquals(0x0202, PointerButton.MIDDLE);
        assertEquals(0x0203, PointerButton.WHEEL_UP);
        assertEquals(0x0204, PointerButton.WHEEL_DOWN);
        assertEquals("KEY_MINUS", InputCodes.getName(Key.MINUS));
        assertEquals("KEY_EQUAL", InputCodes.getName(Key.EQUAL));
        assertEquals(Key.NUMPAD_ADD, InputCodes.getCode("KEY_NUMPAD_ADD"));
        assertEquals(Key.NUMPAD_SUBTRACT, InputCodes.getCode("KEY_NUMPAD_SUBTRACT"));
        assertEquals("POINTER_WHEEL_UP", InputCodes.getName(PointerButton.WHEEL_UP));
        assertEquals(PointerButton.WHEEL_DOWN, InputCodes.getCode("POINTER_WHEEL_DOWN"));
        assertFalse(InputCodes.isAxis(PointerButton.WHEEL_DOWN));
        assertEquals(0x014A, Key.NUMPAD_0);
        assertEquals("KEY_NUMPAD_ENTER", InputCodes.getName(Key.NUMPAD_ENTER));
        assertEquals("KEY_BRACKET_RIGHT", InputCodes.getName(Key.BRACKET_RIGHT));
        assertEquals("KEY_SUPER_LEFT", InputCodes.getName(Key.SUPER_LEFT));
        assertEquals(0x0172, Key.F24);
        assertEquals(Key.F24, InputCodes.getCode("KEY_F24"));
    }

    /**
     * Axes: the sticks pair their X and Y axes, the triggers are alone; buttons and other values are no axis.
     */
    @Test
    void testAxes()
    {
        assertTrue(InputCodes.isStick(GamepadAxis.LEFT_X));
        assertTrue(InputCodes.isStick(GamepadAxis.RIGHT_Y));
        assertFalse(InputCodes.isStick(GamepadAxis.LEFT_TRIGGER));
        assertFalse(InputCodes.isStick(GamepadAxis.RIGHT_TRIGGER));
        assertEquals(GamepadAxis.LEFT_Y, InputCodes.getStickPair(GamepadAxis.LEFT_X));
        assertEquals(GamepadAxis.LEFT_X, InputCodes.getStickPair(GamepadAxis.LEFT_Y));
        assertEquals(GamepadAxis.RIGHT_Y, InputCodes.getStickPair(GamepadAxis.RIGHT_X));
        assertEquals(GamepadAxis.RIGHT_X, InputCodes.getStickPair(GamepadAxis.RIGHT_Y));
        assertFalse(InputCodes.isAxis(GamepadButton.BACK));
        assertFalse(InputCodes.isAxis(GamepadAxis.RIGHT_TRIGGER + 1));
        assertFalse(InputCodes.isAxis(-1));

        final IllegalArgumentException button = assertThrows(IllegalArgumentException.class,
                                                             () -> InputCodes.checkButton(GamepadAxis.LEFT_Y));
        assertEquals(InputCodes.ERROR_NOT_BUTTON + "GAMEPAD_AXIS_LEFT_Y", button.getMessage());
        final IllegalArgumentException axis = assertThrows(IllegalArgumentException.class,
                                                           () -> InputCodes.checkAxis(Key.A));
        assertEquals(InputCodes.ERROR_NOT_AXIS + Key.A, axis.getMessage());
    }

    /**
     * Values that are no code are refused.
     *
     * @param code The value.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        -1, 0, 0x00FF, 0x0173, 0x0205, 0x030E, 0x0406, 0x04FF, 0x0500, Integer.MAX_VALUE, Integer.MIN_VALUE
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
        "", "SPACE", "key_space", "KEY_space", "KEY_SPACE ", "KEY_LEFT_SHOULDER", "GAMEPAD_SPACE", "POINTER_A",
        "GAMEPAD_LEFT_X", "GAMEPAD_AXIS_A"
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
        InputCodes.class, Key.class, PointerButton.class, GamepadButton.class, GamepadAxis.class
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
