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

import java.util.HashMap;
import java.util.Map;

/**
 * The flat space of engine input codes and their definition-file names (REQ-IN-001, REQ-IN-004, ADR-0035, ADR-0096,
 * ADR-0098).
 *
 * <p>
 * Every physical input is one {@code int} code, unique across the device kinds, which own disjoint ranges:
 * {@link Key} {@code [0x0100, 0x01FF]}, {@link PointerButton} {@code [0x0200, 0x02FF]}, {@link GamepadButton}
 * {@code [0x0300, 0x03FF]}, {@link GamepadAxis} {@code [0x0400, 0x04FF]}. A binding is therefore one {@code int}. The
 * axes ({@link #isAxis(int)}) carry an analog value; every other code is a button, pressed or released. A code's name
 * in a bindings file is the device prefix ({@link #KEY_PREFIX}, {@link #POINTER_PREFIX}, {@link #GAMEPAD_PREFIX},
 * {@link #GAMEPAD_AXIS_PREFIX}) followed by the constant name, for example {@code KEY_SPACE}, {@code POINTER_LEFT},
 * {@code GAMEPAD_A}, {@code GAMEPAD_AXIS_LEFT_X}; names are case-sensitive.
 * </p>
 *
 * <p>
 * Stateless and thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class InputCodes
{
    /** Prefix of the keyboard key names in definition files. */
    public static final String KEY_PREFIX = "KEY_";
    /** Prefix of the pointer button names in definition files. */
    public static final String POINTER_PREFIX = "POINTER_";
    /** Prefix of the gamepad button names in definition files. */
    public static final String GAMEPAD_PREFIX = "GAMEPAD_";
    /** Prefix of the gamepad axis names in definition files. */
    public static final String GAMEPAD_AXIS_PREFIX = "GAMEPAD_AXIS_";

    /** Exclusive upper bound of the codes: size of the tables indexed by code. */
    static final int LIMIT = 0x0500;

    /** Error start: unknown code. */
    static final String ERROR_CODE = "Unknown input code: ";
    /** Error start: unknown code name. */
    static final String ERROR_NAME = "Unknown input code name: ";
    /** Error start: an axis where a button is expected. */
    static final String ERROR_NOT_BUTTON = "Not a button code: ";
    /** Error start: a button where an axis is expected. */
    static final String ERROR_NOT_AXIS = "Not an axis code: ";

    /** Number of stick axes, at the start of the axis range in X, Y pairs. */
    private static final int STICK_AXES = 4;

    /** Name of each code, {@code null} where no code is defined. */
    private static final String[] NAMES = new String[LIMIT];
    /** Code of each name. */
    private static final Map<String, Integer> CODES = new HashMap<>();

    static
    {
        register(KEY_PREFIX, Key.FIRST, Key.NAMES);
        register(POINTER_PREFIX, PointerButton.FIRST, PointerButton.NAMES);
        register(GAMEPAD_PREFIX, GamepadButton.FIRST, GamepadButton.NAMES);
        register(GAMEPAD_AXIS_PREFIX, GamepadAxis.FIRST, GamepadAxis.NAMES);
    }

    /**
     * Registers the codes of one device range.
     *
     * @param prefix The name prefix of the device.
     * @param first The first code of the range.
     * @param names The constant names, in code order.
     */
    private static void register(String prefix, int first, String[] names)
    {
        for (int i = 0; i < names.length; i++)
        {
            final String name = prefix + names[i];
            NAMES[first + i] = name;
            CODES.put(name, Integer.valueOf(first + i));
        }
    }

    /**
     * Checks whether a value is a defined input code.
     *
     * @param code The value.
     * @return {@code true} if it is the code of a {@link Key}, {@link PointerButton}, {@link GamepadButton} or
     *         {@link GamepadAxis} constant.
     */
    public static boolean isCode(int code)
    {
        return code >= 0 && code < LIMIT && NAMES[code] != null;
    }

    /**
     * Checks whether a value is the code of an analog axis.
     *
     * @param code The value.
     * @return {@code true} if it is the code of a {@link GamepadAxis} constant.
     */
    public static boolean isAxis(int code)
    {
        return code >= GamepadAxis.FIRST && code < GamepadAxis.FIRST + GamepadAxis.NAMES.length;
    }

    /**
     * Checks whether a string is the definition-file name of an input code.
     *
     * @param name The name, may be {@code null}.
     * @return {@code true} if it names a code, such as {@code KEY_SPACE}.
     */
    public static boolean isName(String name)
    {
        return name != null && CODES.containsKey(name);
    }

    /**
     * Returns the code of a definition-file name.
     *
     * @param name The name, such as {@code KEY_SPACE}.
     * @return The code, such as {@link Key#SPACE}.
     * @throws IllegalArgumentException If the name is {@code null} or names no code.
     */
    public static int getCode(String name)
    {
        if (!isName(name))
        {
            throw new IllegalArgumentException(ERROR_NAME + name);
        }
        return CODES.get(name).intValue();
    }

    /**
     * Returns the definition-file name of a code.
     *
     * @param code The code, such as {@link Key#SPACE}.
     * @return The name, such as {@code KEY_SPACE}.
     * @throws IllegalArgumentException If the value is not a defined code.
     */
    public static String getName(int code)
    {
        checkCode(code);
        return NAMES[code];
    }

    /**
     * Checks a code.
     *
     * @param code The code.
     * @throws IllegalArgumentException If the value is not a defined code.
     */
    static void checkCode(int code)
    {
        if (!isCode(code))
        {
            throw new IllegalArgumentException(ERROR_CODE + code);
        }
    }

    /**
     * Checks a button code: a defined code that is not an axis.
     *
     * @param code The code.
     * @throws IllegalArgumentException If the value is not a defined code, or is an axis.
     */
    static void checkButton(int code)
    {
        checkCode(code);
        if (isAxis(code))
        {
            throw new IllegalArgumentException(ERROR_NOT_BUTTON + NAMES[code]);
        }
    }

    /**
     * Checks an axis code.
     *
     * @param code The code.
     * @throws IllegalArgumentException If the value is not an axis code.
     */
    static void checkAxis(int code)
    {
        if (!isAxis(code))
        {
            throw new IllegalArgumentException(ERROR_NOT_AXIS + code);
        }
    }

    /**
     * Checks whether an axis is a stick axis, paired with the other axis of its stick for the radial dead zone.
     *
     * @param axis An axis code.
     * @return {@code true} for a stick axis, {@code false} for a trigger.
     */
    static boolean isStick(int axis)
    {
        return axis - GamepadAxis.FIRST < STICK_AXES;
    }

    /**
     * Returns the other axis of the stick of an axis: Y for X and X for Y.
     *
     * @param axis A stick axis code.
     * @return The other axis code of the same stick.
     */
    static int getStickPair(int axis)
    {
        return axis ^ 1;
    }

    /**
     * Private constructor.
     */
    private InputCodes()
    {
        throw new UnsupportedOperationException();
    }
}
