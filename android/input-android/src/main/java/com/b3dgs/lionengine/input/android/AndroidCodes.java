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
package com.b3dgs.lionengine.input.android;

import java.util.Arrays;

import android.view.KeyEvent;

import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.Key;

/**
 * Tables from Android key codes to engine input codes (REQ-IN-002, REQ-IN-010, ADR-0096, ADR-0097, ADR-0122,
 * ADR-0351, ADR-0472).
 *
 * <p>
 * A key of a keyboard maps by its Android key code to the engine key at the same position on a US layout, unless the
 * keyboard layout chosen in the system maps the keys again (ADR-0465): the letters, the digits of the main row, {@code
 * F1} to {@code F24}, the arrows (the directional keys of a keyboard or a remote), {@code SPACE}, {@code ENTER}, {@code
 * ESCAPE}, {@code TAB}, {@code DEL} as {@code BACKSPACE}, {@code FORWARD_DEL} as {@code DELETE}, {@code INSERT}, {@code
 * MOVE_HOME}, {@code MOVE_END}, {@code PAGE_UP}, {@code PAGE_DOWN}, the left and right {@code SHIFT}, {@code CTRL} and
 * {@code ALT}, {@code MINUS} as {@link Key#MINUS}, {@code EQUALS} and {@code PLUS} as {@link Key#EQUAL}, the keys of
 * the numeric keypad ({@code NUMPAD_DOT} and {@code NUMPAD_COMMA} as {@link Key#NUMPAD_DECIMAL}), the punctuation keys,
 * {@code CAPS_LOCK}, {@code SYSRQ} as {@link Key#PRINT_SCREEN}, {@code BREAK} as {@link Key#PAUSE}, the left and right
 * {@code META} as {@link Key#SUPER_LEFT} and {@link Key#SUPER_RIGHT} (ADR-0465), and the back key as {@link Key#BACK}.
 * A button of a gamepad maps to the button at the same position of the standard layout: {@code BUTTON_A}, {@code
 * BUTTON_B}, {@code BUTTON_X}, {@code BUTTON_Y}, {@code BUTTON_L1} and {@code BUTTON_R1} as the shoulders, {@code
 * BUTTON_THUMBL} and {@code BUTTON_THUMBR} as the stick clicks, the directional keys as the D-pad, {@code BUTTON_START}
 * and {@code BUTTON_SELECT} as {@code START} and {@code BACK}. Anything else gives {@link #NONE}: the media and volume
 * keys, the lock keys but {@code CAPS_LOCK}, {@code MENU}, left to the system, {@code DPAD_CENTER}, {@code
 * BUTTON_MODE}. The trigger keys {@code BUTTON_L2} and {@code BUTTON_R2} are no buttons: {@link #trigger(int)} gives
 * their trigger axis, for the gamepads that have no axis for them (ADR-0472).
 * </p>
 *
 * <p>
 * The Android key codes are compile-time constants of {@link KeyEvent}: this class runs on the JVM. Stateless and
 * thread-safe.
 * </p>
 */
final class AndroidCodes
{
    /** No engine code: the Android key is passed on. */
    static final int NONE = -1;

    /** Size of the tables, above every mapped Android key code. */
    private static final int TABLE = 0x0160;
    /** Engine key of each Android key code of a keyboard, {@link #NONE} where none. */
    private static final int[] KEYS = new int[TABLE];
    /** Engine button of each Android key code of a gamepad, {@link #NONE} where none. */
    private static final int[] BUTTONS = new int[TABLE];
    /** Number of letters. */
    private static final int LETTERS = 26;
    /** Number of digits. */
    private static final int DIGITS = 10;
    /** Number of function keys from {@code F1}, and again from {@code F13}. */
    private static final int FUNCTIONS = 12;

    static
    {
        Arrays.fill(KEYS, NONE);
        Arrays.fill(BUTTONS, NONE);
        for (int i = 0; i < LETTERS; i++)
        {
            KEYS[KeyEvent.KEYCODE_A + i] = Key.A + i;
        }
        for (int i = 0; i < DIGITS; i++)
        {
            KEYS[KeyEvent.KEYCODE_0 + i] = Key.DIGIT_0 + i;
            KEYS[KeyEvent.KEYCODE_NUMPAD_0 + i] = Key.NUMPAD_0 + i;
        }
        for (int i = 0; i < FUNCTIONS; i++)
        {
            KEYS[KeyEvent.KEYCODE_F1 + i] = Key.F1 + i;
            KEYS[KeyEvent.KEYCODE_F13 + i] = Key.F13 + i;
        }
        others();
        punctuation();
        buttons();
    }

    /**
     * Fills the keyboard table with the keys that are not letters, digits or function keys.
     */
    private static void others()
    {
        KEYS[KeyEvent.KEYCODE_DPAD_UP] = Key.UP;
        KEYS[KeyEvent.KEYCODE_DPAD_DOWN] = Key.DOWN;
        KEYS[KeyEvent.KEYCODE_DPAD_LEFT] = Key.LEFT;
        KEYS[KeyEvent.KEYCODE_DPAD_RIGHT] = Key.RIGHT;
        KEYS[KeyEvent.KEYCODE_SPACE] = Key.SPACE;
        KEYS[KeyEvent.KEYCODE_ENTER] = Key.ENTER;
        KEYS[KeyEvent.KEYCODE_ESCAPE] = Key.ESCAPE;
        KEYS[KeyEvent.KEYCODE_TAB] = Key.TAB;
        KEYS[KeyEvent.KEYCODE_DEL] = Key.BACKSPACE;
        KEYS[KeyEvent.KEYCODE_INSERT] = Key.INSERT;
        KEYS[KeyEvent.KEYCODE_FORWARD_DEL] = Key.DELETE;
        KEYS[KeyEvent.KEYCODE_MOVE_HOME] = Key.HOME;
        KEYS[KeyEvent.KEYCODE_MOVE_END] = Key.END;
        KEYS[KeyEvent.KEYCODE_PAGE_UP] = Key.PAGE_UP;
        KEYS[KeyEvent.KEYCODE_PAGE_DOWN] = Key.PAGE_DOWN;
        KEYS[KeyEvent.KEYCODE_SHIFT_LEFT] = Key.SHIFT_LEFT;
        KEYS[KeyEvent.KEYCODE_SHIFT_RIGHT] = Key.SHIFT_RIGHT;
        KEYS[KeyEvent.KEYCODE_CTRL_LEFT] = Key.CONTROL_LEFT;
        KEYS[KeyEvent.KEYCODE_CTRL_RIGHT] = Key.CONTROL_RIGHT;
        KEYS[KeyEvent.KEYCODE_ALT_LEFT] = Key.ALT_LEFT;
        KEYS[KeyEvent.KEYCODE_ALT_RIGHT] = Key.ALT_RIGHT;
        KEYS[KeyEvent.KEYCODE_BACK] = Key.BACK;
        KEYS[KeyEvent.KEYCODE_MINUS] = Key.MINUS;
        KEYS[KeyEvent.KEYCODE_EQUALS] = Key.EQUAL;
        KEYS[KeyEvent.KEYCODE_PLUS] = Key.EQUAL;
        KEYS[KeyEvent.KEYCODE_NUMPAD_ADD] = Key.NUMPAD_ADD;
        KEYS[KeyEvent.KEYCODE_NUMPAD_SUBTRACT] = Key.NUMPAD_SUBTRACT;
    }

    /**
     * Fills the keyboard table with the punctuation, keypad and system keys (ADR-0465).
     */
    private static void punctuation()
    {
        KEYS[KeyEvent.KEYCODE_NUMPAD_DOT] = Key.NUMPAD_DECIMAL;
        KEYS[KeyEvent.KEYCODE_NUMPAD_COMMA] = Key.NUMPAD_DECIMAL;
        KEYS[KeyEvent.KEYCODE_NUMPAD_DIVIDE] = Key.NUMPAD_DIVIDE;
        KEYS[KeyEvent.KEYCODE_NUMPAD_MULTIPLY] = Key.NUMPAD_MULTIPLY;
        KEYS[KeyEvent.KEYCODE_NUMPAD_ENTER] = Key.NUMPAD_ENTER;
        KEYS[KeyEvent.KEYCODE_COMMA] = Key.COMMA;
        KEYS[KeyEvent.KEYCODE_PERIOD] = Key.PERIOD;
        KEYS[KeyEvent.KEYCODE_SLASH] = Key.SLASH;
        KEYS[KeyEvent.KEYCODE_SEMICOLON] = Key.SEMICOLON;
        KEYS[KeyEvent.KEYCODE_APOSTROPHE] = Key.APOSTROPHE;
        KEYS[KeyEvent.KEYCODE_LEFT_BRACKET] = Key.BRACKET_LEFT;
        KEYS[KeyEvent.KEYCODE_RIGHT_BRACKET] = Key.BRACKET_RIGHT;
        KEYS[KeyEvent.KEYCODE_BACKSLASH] = Key.BACKSLASH;
        KEYS[KeyEvent.KEYCODE_GRAVE] = Key.GRAVE;
        KEYS[KeyEvent.KEYCODE_CAPS_LOCK] = Key.CAPS_LOCK;
        KEYS[KeyEvent.KEYCODE_SYSRQ] = Key.PRINT_SCREEN;
        KEYS[KeyEvent.KEYCODE_BREAK] = Key.PAUSE;
        KEYS[KeyEvent.KEYCODE_META_LEFT] = Key.SUPER_LEFT;
        KEYS[KeyEvent.KEYCODE_META_RIGHT] = Key.SUPER_RIGHT;
    }

    /**
     * Fills the gamepad table.
     */
    private static void buttons()
    {
        BUTTONS[KeyEvent.KEYCODE_BUTTON_A] = GamepadButton.A;
        BUTTONS[KeyEvent.KEYCODE_BUTTON_B] = GamepadButton.B;
        BUTTONS[KeyEvent.KEYCODE_BUTTON_X] = GamepadButton.X;
        BUTTONS[KeyEvent.KEYCODE_BUTTON_Y] = GamepadButton.Y;
        BUTTONS[KeyEvent.KEYCODE_BUTTON_L1] = GamepadButton.LEFT_SHOULDER;
        BUTTONS[KeyEvent.KEYCODE_BUTTON_R1] = GamepadButton.RIGHT_SHOULDER;
        BUTTONS[KeyEvent.KEYCODE_BUTTON_THUMBL] = GamepadButton.LEFT_STICK;
        BUTTONS[KeyEvent.KEYCODE_BUTTON_THUMBR] = GamepadButton.RIGHT_STICK;
        BUTTONS[KeyEvent.KEYCODE_DPAD_UP] = GamepadButton.DPAD_UP;
        BUTTONS[KeyEvent.KEYCODE_DPAD_DOWN] = GamepadButton.DPAD_DOWN;
        BUTTONS[KeyEvent.KEYCODE_DPAD_LEFT] = GamepadButton.DPAD_LEFT;
        BUTTONS[KeyEvent.KEYCODE_DPAD_RIGHT] = GamepadButton.DPAD_RIGHT;
        BUTTONS[KeyEvent.KEYCODE_BUTTON_START] = GamepadButton.START;
        BUTTONS[KeyEvent.KEYCODE_BUTTON_SELECT] = GamepadButton.BACK;
    }

    /**
     * Returns the engine key of an Android key of a keyboard.
     *
     * @param keyCode The Android key code ({@link KeyEvent#getKeyCode()}).
     * @return The engine key, {@link #NONE} if the key has none.
     */
    static int key(int keyCode)
    {
        return lookup(KEYS, keyCode);
    }

    /**
     * Returns the engine button of an Android key of a gamepad.
     *
     * @param keyCode The Android key code ({@link KeyEvent#getKeyCode()}).
     * @return The engine gamepad button, {@link #NONE} if the key has none.
     */
    static int button(int keyCode)
    {
        return lookup(BUTTONS, keyCode);
    }

    /**
     * Returns the engine trigger of an Android key of a gamepad.
     *
     * @param keyCode The Android key code ({@link KeyEvent#getKeyCode()}).
     * @return The engine axis of the trigger, {@link #NONE} if the key is no trigger.
     */
    static int trigger(int keyCode)
    {
        return switch (keyCode)
        {
            case KeyEvent.KEYCODE_BUTTON_L2 -> GamepadAxis.LEFT_TRIGGER;
            case KeyEvent.KEYCODE_BUTTON_R2 -> GamepadAxis.RIGHT_TRIGGER;
            default -> NONE;
        };
    }

    /**
     * Returns the entry of a table, {@link #NONE} outside it.
     *
     * @param table The table.
     * @param keyCode The Android key code.
     * @return The engine code, {@link #NONE} if none.
     */
    private static int lookup(int[] table, int keyCode)
    {
        return keyCode >= 0 && keyCode < TABLE ? table[keyCode] : NONE;
    }

    /**
     * Private constructor.
     */
    private AndroidCodes()
    {
        throw new UnsupportedOperationException();
    }
}
