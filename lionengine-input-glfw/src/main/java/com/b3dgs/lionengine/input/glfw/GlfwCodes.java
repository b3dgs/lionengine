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
package com.b3dgs.lionengine.input.glfw;

import java.util.Arrays;

import org.lwjgl.glfw.GLFW;

import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;

/**
 * Tables from GLFW key tokens and mouse buttons to engine input codes (REQ-IN-002, REQ-IN-010, ADR-0035, ADR-0096,
 * ADR-0129, ADR-0351, ADR-0465), and back for the keys (ADR-0472).
 *
 * <p>
 * A GLFW key token names a key by its position on a US keyboard, as the engine keys do, so each engine key has one
 * token: the left and right {@code SHIFT}, {@code CONTROL} and {@code ALT} have tokens of their own; {@code
 * GLFW_KEY_MINUS} and {@code GLFW_KEY_EQUAL} are {@link Key#MINUS} and {@link Key#EQUAL}, {@code GLFW_KEY_KP_ADD} and
 * {@code GLFW_KEY_KP_SUBTRACT} are {@link Key#NUMPAD_ADD} and {@link Key#NUMPAD_SUBTRACT}; the other keys of the
 * numeric keypad keep their position whatever the num lock. The equal key of the keypad, the num lock and scroll lock
 * keys, the two extra keys of a non-US keyboard ({@code GLFW_KEY_WORLD_1} and {@code GLFW_KEY_WORLD_2}) and {@code F25}
 * have no engine code (ADR-0465). Mouse buttons 1, 2 and 3 of GLFW ({@code 0}, {@code 1} and {@code 2}) are the left,
 * right and middle pointer buttons. Anything else gives {@link #NONE}. The tokens are compile-time constants of GLFW:
 * no LWJGL class is loaded.
 * </p>
 *
 * <p>
 * Stateless and thread-safe.
 * </p>
 */
final class GlfwCodes
{
    /** No engine code: the GLFW key or button is dropped. */
    static final int NONE = -1;

    /** Engine code of each GLFW key token, {@link #NONE} where none. */
    private static final int[] KEYS = new int[GLFW.GLFW_KEY_LAST + 1];
    /** Number of letters. */
    private static final int LETTERS = 26;
    /** Number of digits. */
    private static final int DIGITS = 10;
    /** Number of function keys from {@code F1}, and again from {@code F13}. */
    private static final int FUNCTIONS = 12;

    static
    {
        Arrays.fill(KEYS, NONE);
        for (int i = 0; i < LETTERS; i++)
        {
            KEYS[GLFW.GLFW_KEY_A + i] = Key.A + i;
        }
        for (int i = 0; i < DIGITS; i++)
        {
            KEYS[GLFW.GLFW_KEY_0 + i] = Key.DIGIT_0 + i;
            KEYS[GLFW.GLFW_KEY_KP_0 + i] = Key.NUMPAD_0 + i;
        }
        for (int i = 0; i < FUNCTIONS; i++)
        {
            KEYS[GLFW.GLFW_KEY_F1 + i] = Key.F1 + i;
            KEYS[GLFW.GLFW_KEY_F13 + i] = Key.F13 + i;
        }
        others();
        punctuation();
    }

    /**
     * Fills the table with the keys that are not letters, digits or function keys.
     */
    private static void others()
    {
        KEYS[GLFW.GLFW_KEY_UP] = Key.UP;
        KEYS[GLFW.GLFW_KEY_DOWN] = Key.DOWN;
        KEYS[GLFW.GLFW_KEY_LEFT] = Key.LEFT;
        KEYS[GLFW.GLFW_KEY_RIGHT] = Key.RIGHT;
        KEYS[GLFW.GLFW_KEY_SPACE] = Key.SPACE;
        KEYS[GLFW.GLFW_KEY_ENTER] = Key.ENTER;
        KEYS[GLFW.GLFW_KEY_ESCAPE] = Key.ESCAPE;
        KEYS[GLFW.GLFW_KEY_TAB] = Key.TAB;
        KEYS[GLFW.GLFW_KEY_BACKSPACE] = Key.BACKSPACE;
        KEYS[GLFW.GLFW_KEY_INSERT] = Key.INSERT;
        KEYS[GLFW.GLFW_KEY_DELETE] = Key.DELETE;
        KEYS[GLFW.GLFW_KEY_HOME] = Key.HOME;
        KEYS[GLFW.GLFW_KEY_END] = Key.END;
        KEYS[GLFW.GLFW_KEY_PAGE_UP] = Key.PAGE_UP;
        KEYS[GLFW.GLFW_KEY_PAGE_DOWN] = Key.PAGE_DOWN;
        KEYS[GLFW.GLFW_KEY_LEFT_SHIFT] = Key.SHIFT_LEFT;
        KEYS[GLFW.GLFW_KEY_RIGHT_SHIFT] = Key.SHIFT_RIGHT;
        KEYS[GLFW.GLFW_KEY_LEFT_CONTROL] = Key.CONTROL_LEFT;
        KEYS[GLFW.GLFW_KEY_RIGHT_CONTROL] = Key.CONTROL_RIGHT;
        KEYS[GLFW.GLFW_KEY_LEFT_ALT] = Key.ALT_LEFT;
        KEYS[GLFW.GLFW_KEY_RIGHT_ALT] = Key.ALT_RIGHT;
        KEYS[GLFW.GLFW_KEY_MINUS] = Key.MINUS;
        KEYS[GLFW.GLFW_KEY_EQUAL] = Key.EQUAL;
        KEYS[GLFW.GLFW_KEY_KP_ADD] = Key.NUMPAD_ADD;
        KEYS[GLFW.GLFW_KEY_KP_SUBTRACT] = Key.NUMPAD_SUBTRACT;
    }

    /**
     * Fills the table with the punctuation, keypad and system keys (ADR-0465).
     */
    private static void punctuation()
    {
        KEYS[GLFW.GLFW_KEY_KP_DECIMAL] = Key.NUMPAD_DECIMAL;
        KEYS[GLFW.GLFW_KEY_KP_DIVIDE] = Key.NUMPAD_DIVIDE;
        KEYS[GLFW.GLFW_KEY_KP_MULTIPLY] = Key.NUMPAD_MULTIPLY;
        KEYS[GLFW.GLFW_KEY_KP_ENTER] = Key.NUMPAD_ENTER;
        KEYS[GLFW.GLFW_KEY_COMMA] = Key.COMMA;
        KEYS[GLFW.GLFW_KEY_PERIOD] = Key.PERIOD;
        KEYS[GLFW.GLFW_KEY_SLASH] = Key.SLASH;
        KEYS[GLFW.GLFW_KEY_SEMICOLON] = Key.SEMICOLON;
        KEYS[GLFW.GLFW_KEY_APOSTROPHE] = Key.APOSTROPHE;
        KEYS[GLFW.GLFW_KEY_LEFT_BRACKET] = Key.BRACKET_LEFT;
        KEYS[GLFW.GLFW_KEY_RIGHT_BRACKET] = Key.BRACKET_RIGHT;
        KEYS[GLFW.GLFW_KEY_BACKSLASH] = Key.BACKSLASH;
        KEYS[GLFW.GLFW_KEY_GRAVE_ACCENT] = Key.GRAVE;
        KEYS[GLFW.GLFW_KEY_CAPS_LOCK] = Key.CAPS_LOCK;
        KEYS[GLFW.GLFW_KEY_PRINT_SCREEN] = Key.PRINT_SCREEN;
        KEYS[GLFW.GLFW_KEY_PAUSE] = Key.PAUSE;
        KEYS[GLFW.GLFW_KEY_MENU] = Key.MENU;
        KEYS[GLFW.GLFW_KEY_LEFT_SUPER] = Key.SUPER_LEFT;
        KEYS[GLFW.GLFW_KEY_RIGHT_SUPER] = Key.SUPER_RIGHT;
    }

    /**
     * Returns the engine code of a GLFW key.
     *
     * @param key The GLFW key token.
     * @return The engine code, {@link #NONE} if the key has none.
     */
    static int key(int key)
    {
        if (key >= 0 && key < KEYS.length)
        {
            return KEYS[key];
        }
        return NONE;
    }

    /**
     * Returns the GLFW key of an engine code.
     *
     * @param code The engine code.
     * @return The GLFW key token, {@link #NONE} if the code is no key or no GLFW key has it.
     */
    static int token(int code)
    {
        int token = NONE;
        for (int key = 0; key < KEYS.length && token == NONE; key++)
        {
            if (code != NONE && KEYS[key] == code)
            {
                token = key;
            }
        }
        return token;
    }

    /**
     * Returns the engine code of a GLFW mouse button.
     *
     * @param button The GLFW mouse button number, from {@code 0}.
     * @return The engine code, {@link #NONE} if the button has none.
     */
    static int button(int button)
    {
        return switch (button)
        {
            case GLFW.GLFW_MOUSE_BUTTON_LEFT -> PointerButton.LEFT;
            case GLFW.GLFW_MOUSE_BUTTON_RIGHT -> PointerButton.RIGHT;
            case GLFW.GLFW_MOUSE_BUTTON_MIDDLE -> PointerButton.MIDDLE;
            default -> NONE;
        };
    }

    /**
     * Private constructor.
     */
    private GlfwCodes()
    {
        throw new UnsupportedOperationException();
    }
}
