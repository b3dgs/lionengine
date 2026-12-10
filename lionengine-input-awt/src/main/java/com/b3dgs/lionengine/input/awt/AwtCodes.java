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
package com.b3dgs.lionengine.input.awt;

import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.Arrays;

import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;

/**
 * Tables from AWT key codes and mouse buttons to engine input codes (REQ-IN-002, REQ-IN-010, ADR-0035, ADR-0096,
 * ADR-0097, ADR-0351).
 *
 * <p>
 * Engine keys are named by their position on a US layout, so a key maps by its AWT virtual key code and its location:
 * the left and right {@code SHIFT}, {@code CONTROL} and {@code ALT} keys by {@link KeyEvent#getKeyLocation()} (an
 * unknown location gives the left key; {@link KeyEvent#VK_ALT_GRAPH} is the right {@code ALT}). Of the numeric keypad,
 * only {@link KeyEvent#VK_ADD} and {@link KeyEvent#VK_SUBTRACT} have an engine code, {@link Key#NUMPAD_ADD} and
 * {@link Key#NUMPAD_SUBTRACT}. {@link KeyEvent#VK_MINUS} is {@link Key#MINUS}; {@link KeyEvent#VK_EQUALS} is
 * {@link Key#EQUALS}, and so is {@link KeyEvent#VK_PLUS}, which some layouts send for the main-row key that carries
 * {@code +}. Mouse buttons 1, 2 and 3 are the left, middle and right pointer buttons. Anything else gives
 * {@link #NONE}.
 * </p>
 *
 * <p>
 * Stateless and thread-safe.
 * </p>
 */
final class AwtCodes
{
    /** No engine code: the AWT key or button is dropped. */
    static final int NONE = -1;

    /** Size of the key table, above every mapped AWT key code. */
    private static final int TABLE = 0x0100;
    /** Engine code of each AWT key code, {@link #NONE} where none. */
    private static final int[] KEYS = new int[TABLE];
    /** Number of letters. */
    private static final int LETTERS = 26;
    /** Number of digits. */
    private static final int DIGITS = 10;
    /** Number of function keys. */
    private static final int FUNCTIONS = 12;

    static
    {
        Arrays.fill(KEYS, NONE);
        for (int i = 0; i < LETTERS; i++)
        {
            KEYS[KeyEvent.VK_A + i] = Key.A + i;
        }
        for (int i = 0; i < DIGITS; i++)
        {
            KEYS[KeyEvent.VK_0 + i] = Key.DIGIT_0 + i;
        }
        for (int i = 0; i < FUNCTIONS; i++)
        {
            KEYS[KeyEvent.VK_F1 + i] = Key.F1 + i;
        }
        others();
    }

    /**
     * Fills the table with the keys that are not letters, digits or function keys.
     */
    private static void others()
    {
        KEYS[KeyEvent.VK_UP] = Key.UP;
        KEYS[KeyEvent.VK_DOWN] = Key.DOWN;
        KEYS[KeyEvent.VK_LEFT] = Key.LEFT;
        KEYS[KeyEvent.VK_RIGHT] = Key.RIGHT;
        KEYS[KeyEvent.VK_SPACE] = Key.SPACE;
        KEYS[KeyEvent.VK_ENTER] = Key.ENTER;
        KEYS[KeyEvent.VK_ESCAPE] = Key.ESCAPE;
        KEYS[KeyEvent.VK_TAB] = Key.TAB;
        KEYS[KeyEvent.VK_BACK_SPACE] = Key.BACKSPACE;
        KEYS[KeyEvent.VK_INSERT] = Key.INSERT;
        KEYS[KeyEvent.VK_DELETE] = Key.DELETE;
        KEYS[KeyEvent.VK_HOME] = Key.HOME;
        KEYS[KeyEvent.VK_END] = Key.END;
        KEYS[KeyEvent.VK_PAGE_UP] = Key.PAGE_UP;
        KEYS[KeyEvent.VK_PAGE_DOWN] = Key.PAGE_DOWN;
        KEYS[KeyEvent.VK_SHIFT] = Key.SHIFT_LEFT;
        KEYS[KeyEvent.VK_CONTROL] = Key.CONTROL_LEFT;
        KEYS[KeyEvent.VK_ALT] = Key.ALT_LEFT;
        KEYS[KeyEvent.VK_MINUS] = Key.MINUS;
        KEYS[KeyEvent.VK_EQUALS] = Key.EQUALS;
        KEYS[KeyEvent.VK_ADD] = Key.NUMPAD_ADD;
        KEYS[KeyEvent.VK_SUBTRACT] = Key.NUMPAD_SUBTRACT;
    }

    /**
     * Returns the engine code of an AWT key.
     *
     * @param keyCode The AWT virtual key code ({@link KeyEvent#getKeyCode()}).
     * @param location The AWT key location ({@link KeyEvent#getKeyLocation()}).
     * @return The engine code, {@link #NONE} if the key has none.
     */
    static int key(int keyCode, int location)
    {
        return switch (location)
        {
            case KeyEvent.KEY_LOCATION_NUMPAD -> numpad(lookup(keyCode));
            case KeyEvent.KEY_LOCATION_RIGHT -> right(lookup(keyCode));
            default -> lookup(keyCode);
        };
    }

    /**
     * Returns the engine code of an AWT mouse button.
     *
     * @param button The AWT button ({@link MouseEvent#getButton()}).
     * @return The engine code, {@link #NONE} if the button has none.
     */
    static int button(int button)
    {
        return switch (button)
        {
            case MouseEvent.BUTTON1 -> PointerButton.LEFT;
            case MouseEvent.BUTTON2 -> PointerButton.MIDDLE;
            case MouseEvent.BUTTON3 -> PointerButton.RIGHT;
            default -> NONE;
        };
    }

    /**
     * Returns the engine code of an AWT key code, whatever its location.
     *
     * @param keyCode The AWT virtual key code.
     * @return The engine code, the left one for a modifier, {@link #NONE} if none.
     */
    private static int lookup(int keyCode)
    {
        final int code;
        if (keyCode == KeyEvent.VK_ALT_GRAPH)
        {
            code = Key.ALT_RIGHT;
        }
        else if (keyCode == KeyEvent.VK_PLUS)
        {
            code = Key.EQUALS;
        }
        else if (keyCode >= 0 && keyCode < TABLE)
        {
            code = KEYS[keyCode];
        }
        else
        {
            code = NONE;
        }
        return code;
    }

    /**
     * Returns the engine code of a key of the numeric keypad.
     *
     * @param code The engine code of its AWT key code.
     * @return The code for the add and subtract keys of the keypad, {@link #NONE} for any other.
     */
    private static int numpad(int code)
    {
        return switch (code)
        {
            case Key.NUMPAD_ADD, Key.NUMPAD_SUBTRACT -> code;
            default -> NONE;
        };
    }

    /**
     * Returns the right key of a left modifier.
     *
     * @param code The engine code.
     * @return The right modifier for a left one, the code itself otherwise.
     */
    private static int right(int code)
    {
        return switch (code)
        {
            case Key.SHIFT_LEFT -> Key.SHIFT_RIGHT;
            case Key.CONTROL_LEFT -> Key.CONTROL_RIGHT;
            case Key.ALT_LEFT -> Key.ALT_RIGHT;
            default -> code;
        };
    }

    /**
     * Private constructor.
     */
    private AwtCodes()
    {
        throw new UnsupportedOperationException();
    }
}
