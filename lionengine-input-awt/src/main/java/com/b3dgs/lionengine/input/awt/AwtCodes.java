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
 * ADR-0097, ADR-0351, ADR-0465).
 *
 * <p>
 * A key maps by its AWT virtual key code and its location. The virtual key code follows the layout of the player: the
 * key that types {@code A} is {@link KeyEvent#VK_A}, then {@link Key#A}, wherever it is on the keyboard, which is the
 * position the engine names its keys by on a US layout only; AWT gives a listener no position (ADR-0465). The location,
 * {@link KeyEvent#getKeyLocation()}, tells the left and right {@code SHIFT}, {@code CONTROL} and {@code ALT} apart (an
 * unknown location gives the left key; {@link KeyEvent#VK_ALT_GRAPH} is the right {@code ALT}). The location tells the
 * numeric keypad too: its keys have the codes of the keypad whatever the num lock, so {@link KeyEvent#VK_NUMPAD8} and
 * {@link KeyEvent#VK_UP} at this location are both {@link Key#NUMPAD_8}. {@link KeyEvent#VK_MINUS} is {@link
 * Key#MINUS}; {@link KeyEvent#VK_EQUALS} is {@link Key#EQUAL}, and so is {@link KeyEvent#VK_PLUS}, which some layouts
 * send for the main-row key that carries {@code +}. {@link KeyEvent#VK_WINDOWS} and {@link KeyEvent#VK_META} are the
 * super keys. Mouse buttons 1, 2 and 3 are the left, middle and right pointer buttons. Anything else gives {@link
 * #NONE}.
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

    /** Size of the key tables, above every mapped AWT key code but {@code F13} and up and the right {@code ALT}. */
    private static final int TABLE = 0x0210;
    /** Engine code of each AWT key code out of the numeric keypad, {@link #NONE} where none. */
    private static final int[] KEYS = new int[TABLE];
    /** Engine code of each AWT key code at the location of the numeric keypad, {@link #NONE} where none. */
    private static final int[] KEYPAD = new int[TABLE];
    /** Number of letters. */
    private static final int LETTERS = 26;
    /** Number of digits. */
    private static final int DIGITS = 10;
    /** Number of function keys from {@code F1}, and again from {@code F13}. */
    private static final int FUNCTIONS = 12;

    static
    {
        Arrays.fill(KEYS, NONE);
        Arrays.fill(KEYPAD, NONE);
        for (int i = 0; i < LETTERS; i++)
        {
            KEYS[KeyEvent.VK_A + i] = Key.A + i;
        }
        for (int i = 0; i < DIGITS; i++)
        {
            KEYS[KeyEvent.VK_0 + i] = Key.DIGIT_0 + i;
            KEYPAD[KeyEvent.VK_NUMPAD0 + i] = Key.NUMPAD_0 + i;
        }
        for (int i = 0; i < FUNCTIONS; i++)
        {
            KEYS[KeyEvent.VK_F1 + i] = Key.F1 + i;
        }
        others();
        punctuation();
        keypad();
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
        KEYS[KeyEvent.VK_EQUALS] = Key.EQUAL;
        KEYS[KeyEvent.VK_PLUS] = Key.EQUAL;
    }

    /**
     * Fills the table with the punctuation and system keys (ADR-0465).
     */
    private static void punctuation()
    {
        KEYS[KeyEvent.VK_COMMA] = Key.COMMA;
        KEYS[KeyEvent.VK_PERIOD] = Key.PERIOD;
        KEYS[KeyEvent.VK_SLASH] = Key.SLASH;
        KEYS[KeyEvent.VK_SEMICOLON] = Key.SEMICOLON;
        KEYS[KeyEvent.VK_QUOTE] = Key.APOSTROPHE;
        KEYS[KeyEvent.VK_OPEN_BRACKET] = Key.BRACKET_LEFT;
        KEYS[KeyEvent.VK_CLOSE_BRACKET] = Key.BRACKET_RIGHT;
        KEYS[KeyEvent.VK_BACK_SLASH] = Key.BACKSLASH;
        KEYS[KeyEvent.VK_BACK_QUOTE] = Key.GRAVE;
        KEYS[KeyEvent.VK_CAPS_LOCK] = Key.CAPS_LOCK;
        KEYS[KeyEvent.VK_PRINTSCREEN] = Key.PRINT_SCREEN;
        KEYS[KeyEvent.VK_PAUSE] = Key.PAUSE;
        KEYS[KeyEvent.VK_CONTEXT_MENU] = Key.MENU;
        KEYS[KeyEvent.VK_WINDOWS] = Key.SUPER_LEFT;
        KEYS[KeyEvent.VK_META] = Key.SUPER_LEFT;
    }

    /**
     * Fills the table of the numeric keypad: its keys, and the key codes the same keys send without the num lock. The
     * add, subtract, multiply, divide and decimal keys have key codes of their own, at any location.
     */
    private static void keypad()
    {
        KEYPAD[KeyEvent.VK_ENTER] = Key.NUMPAD_ENTER;
        KEYPAD[KeyEvent.VK_INSERT] = Key.NUMPAD_0;
        KEYPAD[KeyEvent.VK_END] = Key.NUMPAD_1;
        KEYPAD[KeyEvent.VK_DOWN] = Key.NUMPAD_2;
        KEYPAD[KeyEvent.VK_KP_DOWN] = Key.NUMPAD_2;
        KEYPAD[KeyEvent.VK_PAGE_DOWN] = Key.NUMPAD_3;
        KEYPAD[KeyEvent.VK_LEFT] = Key.NUMPAD_4;
        KEYPAD[KeyEvent.VK_KP_LEFT] = Key.NUMPAD_4;
        KEYPAD[KeyEvent.VK_CLEAR] = Key.NUMPAD_5;
        KEYPAD[KeyEvent.VK_RIGHT] = Key.NUMPAD_6;
        KEYPAD[KeyEvent.VK_KP_RIGHT] = Key.NUMPAD_6;
        KEYPAD[KeyEvent.VK_HOME] = Key.NUMPAD_7;
        KEYPAD[KeyEvent.VK_UP] = Key.NUMPAD_8;
        KEYPAD[KeyEvent.VK_KP_UP] = Key.NUMPAD_8;
        KEYPAD[KeyEvent.VK_PAGE_UP] = Key.NUMPAD_9;
        KEYPAD[KeyEvent.VK_DELETE] = Key.NUMPAD_DECIMAL;
        both(KeyEvent.VK_DECIMAL, Key.NUMPAD_DECIMAL);
        both(KeyEvent.VK_SEPARATOR, Key.NUMPAD_DECIMAL);
        both(KeyEvent.VK_DIVIDE, Key.NUMPAD_DIVIDE);
        both(KeyEvent.VK_MULTIPLY, Key.NUMPAD_MULTIPLY);
        both(KeyEvent.VK_ADD, Key.NUMPAD_ADD);
        both(KeyEvent.VK_SUBTRACT, Key.NUMPAD_SUBTRACT);
    }

    /**
     * Gives a key code its engine code in both tables.
     *
     * @param keyCode The AWT key code of a key of the numeric keypad.
     * @param code The engine code.
     */
    private static void both(int keyCode, int code)
    {
        KEYS[keyCode] = code;
        KEYPAD[keyCode] = code;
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
            case KeyEvent.KEY_LOCATION_NUMPAD -> lookup(KEYPAD, keyCode);
            case KeyEvent.KEY_LOCATION_RIGHT -> right(lookup(KEYS, keyCode));
            default -> lookup(KEYS, keyCode);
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
     * Returns the engine code of an AWT key code in a table.
     *
     * @param table The table of the location of the key.
     * @param keyCode The AWT virtual key code.
     * @return The engine code, the left one for a modifier, {@link #NONE} if none.
     */
    private static int lookup(int[] table, int keyCode)
    {
        final int code;
        if (keyCode == KeyEvent.VK_ALT_GRAPH)
        {
            code = Key.ALT_RIGHT;
        }
        else if (keyCode == KeyEvent.VK_BEGIN)
        {
            // The 5 of the numeric keypad without the num lock, on Linux.
            code = Key.NUMPAD_5;
        }
        else if (keyCode >= KeyEvent.VK_F13 && keyCode < KeyEvent.VK_F13 + FUNCTIONS)
        {
            code = Key.F13 + keyCode - KeyEvent.VK_F13;
        }
        else if (keyCode >= 0 && keyCode < TABLE)
        {
            code = table[keyCode];
        }
        else
        {
            code = NONE;
        }
        return code;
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
            case Key.SUPER_LEFT -> Key.SUPER_RIGHT;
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
