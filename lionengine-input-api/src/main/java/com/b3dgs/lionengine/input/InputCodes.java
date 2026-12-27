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
 * ADR-0098, ADR-0465).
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
    /** Label of each code that is not shown by its name. */
    private static final Map<Integer, String> LABELS = Map.of(Integer.valueOf(Key.EQUAL),
                                                              "+",
                                                              Integer.valueOf(Key.MINUS),
                                                              "-",
                                                              Integer.valueOf(Key.NUMPAD_ADD),
                                                              "NUMPAD +",
                                                              Integer.valueOf(Key.NUMPAD_SUBTRACT),
                                                              "NUMPAD -",
                                                              Integer.valueOf(GamepadButton.LEFT_SHOULDER),
                                                              "LB",
                                                              Integer.valueOf(GamepadButton.RIGHT_SHOULDER),
                                                              "RB",
                                                              Integer.valueOf(GamepadButton.LEFT_STICK),
                                                              "LS",
                                                              Integer.valueOf(GamepadButton.RIGHT_STICK),
                                                              "RS",
                                                              Integer.valueOf(GamepadAxis.LEFT_TRIGGER),
                                                              "LT",
                                                              Integer.valueOf(GamepadAxis.RIGHT_TRIGGER),
                                                              "RT");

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
     * Checks whether a value is the code of a keyboard key.
     *
     * @param code The value, any, such as the {@link InputState#NO_CODE} of a capture.
     * @return {@code true} if it is the code of a {@link Key} constant.
     */
    public static boolean isKey(int code)
    {
        return isIn(code, Key.FIRST, Key.NAMES);
    }

    /**
     * Checks whether a value is the code of a pointer button, the notches of the mouse wheel included.
     *
     * @param code The value, any, such as the {@link InputState#NO_CODE} of a capture.
     * @return {@code true} if it is the code of a {@link PointerButton} constant.
     */
    public static boolean isPointer(int code)
    {
        return isIn(code, PointerButton.FIRST, PointerButton.NAMES);
    }

    /**
     * Checks whether a value is the code of a gamepad, a button or an axis; {@link #isAxis(int)} tells them apart.
     *
     * @param code The value, any, such as the {@link InputState#NO_CODE} of a capture.
     * @return {@code true} if it is the code of a {@link GamepadButton} or {@link GamepadAxis} constant.
     */
    public static boolean isGamepad(int code)
    {
        return isIn(code, GamepadButton.FIRST, GamepadButton.NAMES) || isAxis(code);
    }

    /**
     * Checks whether a value is in the range of a device kind.
     *
     * @param code The value.
     * @param first The first code of the range.
     * @param names The constant names of the range.
     * @return {@code true} if it is one of its codes.
     */
    private static boolean isIn(int code, int first, String[] names)
    {
        return code >= first && code < first + names.length;
    }

    /**
     * Checks whether a value is the code of an analog axis.
     *
     * @param code The value.
     * @return {@code true} if it is the code of a {@link GamepadAxis} constant.
     */
    public static boolean isAxis(int code)
    {
        return isIn(code, GamepadAxis.FIRST, GamepadAxis.NAMES);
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
     * Returns the name of a code without the prefix of its device, the name of its constant: {@code SPACE} for
     * {@code KEY_SPACE}, {@code LEFT_X} for {@code GAMEPAD_AXIS_LEFT_X}. Names of two devices may be the same, such as
     * the key and the pointer button {@code LEFT}.
     *
     * @param code The code, such as {@link Key#SPACE}.
     * @return The name of the constant.
     * @throws IllegalArgumentException If the value is not a defined code.
     */
    public static String getShortName(int code)
    {
        checkCode(code);
        final String[] names;
        final int first;
        if (isKey(code))
        {
            names = Key.NAMES;
            first = Key.FIRST;
        }
        else if (isPointer(code))
        {
            names = PointerButton.NAMES;
            first = PointerButton.FIRST;
        }
        else if (isAxis(code))
        {
            names = GamepadAxis.NAMES;
            first = GamepadAxis.FIRST;
        }
        else
        {
            names = GamepadButton.NAMES;
            first = GamepadButton.FIRST;
        }
        return names[code - first];
    }

    /**
     * Returns the label of a code in a menu of the keys. It is its short name ({@link #getShortName(int)}) with spaces,
     * such as {@code SPACE}, {@code PAGE UP}, {@code WHEEL UP} or {@code LEFT X}, but for the codes known by a shorter
     * one.
     *
     * <ul>
     * <li>{@code +} for {@link Key#EQUAL}, the main-row key that carries it, {@code -} for {@link Key#MINUS},
     * {@code NUMPAD +} and {@code NUMPAD -} for {@link Key#NUMPAD_ADD} and {@link Key#NUMPAD_SUBTRACT};</li>
     * <li>the two letters most gamepads have written on them: {@code LB} and {@code RB} for the shoulders, {@code LT}
     * and {@code RT} for the triggers, {@code LS} and {@code RS} for the sticks pressed.</li>
     * </ul>
     *
     * <p>
     * The labels are in English, in capitals, the same in every language of a game. Those of two devices may be the
     * same, such as the key and the pointer button {@code LEFT}. What a key prints on the keyboard of the player is
     * {@link InputDevice#getKeyCharacter(int)}. A label may be a new text at each call: ask it when a menu opens or a
     * key changes, not at each frame.
     * </p>
     *
     * @param code The code, such as {@link Key#SPACE}.
     * @return The label, never empty.
     * @throws IllegalArgumentException If the value is not a defined code.
     */
    public static String getLabel(int code)
    {
        final String label = LABELS.get(Integer.valueOf(code));
        return label != null ? label : getShortName(code).replace('_', ' ');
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
