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
package com.b3dgs.lionengine.input.web;

import java.util.HashMap;
import java.util.Map;

import com.b3dgs.lionengine.input.Key;

/**
 * Engine codes of the keys the browser names by their place ({@code KeyboardEvent.code}, REQ-IN-002, ADR-0545). Plain
 * Java.
 */
final class WebKeys
{
    /** Code of a key the engine does not name. */
    static final int NONE = -1;
    /** Start of the name of a letter. */
    private static final String LETTER = "Key";
    /** Start of the name of a digit. */
    private static final String DIGIT = "Digit";
    /** Start of the name of a key of the numeric keypad. */
    private static final String KEYPAD = "Numpad";
    /** Number of digits. */
    private static final int DIGITS = 10;
    /** Number of function keys with following codes, at each of the two starts. */
    private static final int FUNCTIONS = 12;
    /** Codes by name. */
    private static final Map<String, Integer> CODES = new HashMap<>();

    static
    {
        for (char letter = 'A'; letter <= 'Z'; letter++)
        {
            put(LETTER + letter, Key.A + letter - 'A');
        }
        for (int digit = 0; digit < DIGITS; digit++)
        {
            put(DIGIT + digit, Key.DIGIT_0 + digit);
            put(KEYPAD + digit, Key.NUMPAD_0 + digit);
        }
        for (int function = 0; function < FUNCTIONS; function++)
        {
            put("F" + (function + 1), Key.F1 + function);
            put("F" + (function + 1 + FUNCTIONS), Key.F13 + function);
        }
        putCommands();
        putModifiers();
        putSigns();
        putKeypad();
    }

    /**
     * Names the keys that move or edit.
     */
    private static void putCommands()
    {
        put("ArrowUp", Key.UP);
        put("ArrowDown", Key.DOWN);
        put("ArrowLeft", Key.LEFT);
        put("ArrowRight", Key.RIGHT);
        put("Space", Key.SPACE);
        put("Enter", Key.ENTER);
        put("Escape", Key.ESCAPE);
        put("Tab", Key.TAB);
        put("Backspace", Key.BACKSPACE);
        put("Insert", Key.INSERT);
        put("Delete", Key.DELETE);
        put("Home", Key.HOME);
        put("End", Key.END);
        put("PageUp", Key.PAGE_UP);
        put("PageDown", Key.PAGE_DOWN);
        put("PrintScreen", Key.PRINT_SCREEN);
        put("Pause", Key.PAUSE);
        put("ContextMenu", Key.MENU);
        put("BrowserBack", Key.BACK);
    }

    /**
     * Names the modifiers.
     */
    private static void putModifiers()
    {
        put("ShiftLeft", Key.SHIFT_LEFT);
        put("ShiftRight", Key.SHIFT_RIGHT);
        put("ControlLeft", Key.CONTROL_LEFT);
        put("ControlRight", Key.CONTROL_RIGHT);
        put("AltLeft", Key.ALT_LEFT);
        put("AltRight", Key.ALT_RIGHT);
        put("MetaLeft", Key.SUPER_LEFT);
        put("MetaRight", Key.SUPER_RIGHT);
        put("CapsLock", Key.CAPS_LOCK);
    }

    /**
     * Names the keys of the signs.
     */
    private static void putSigns()
    {
        put("Minus", Key.MINUS);
        put("Equal", Key.EQUAL);
        put("Comma", Key.COMMA);
        put("Period", Key.PERIOD);
        put("Slash", Key.SLASH);
        put("Semicolon", Key.SEMICOLON);
        put("Quote", Key.APOSTROPHE);
        put("BracketLeft", Key.BRACKET_LEFT);
        put("BracketRight", Key.BRACKET_RIGHT);
        put("Backslash", Key.BACKSLASH);
        put("Backquote", Key.GRAVE);
    }

    /**
     * Names the keys of the numeric keypad that are no digit.
     */
    private static void putKeypad()
    {
        put("NumpadAdd", Key.NUMPAD_ADD);
        put("NumpadSubtract", Key.NUMPAD_SUBTRACT);
        put("NumpadDecimal", Key.NUMPAD_DECIMAL);
        put("NumpadDivide", Key.NUMPAD_DIVIDE);
        put("NumpadMultiply", Key.NUMPAD_MULTIPLY);
        put("NumpadEnter", Key.NUMPAD_ENTER);
    }

    /**
     * Names a key.
     *
     * @param name The name.
     * @param code The engine code.
     */
    private static void put(String name, int code)
    {
        CODES.put(name, Integer.valueOf(code));
    }

    /**
     * Returns the engine code of a key.
     *
     * @param name The name the browser gives its place.
     * @return The code, {@link #NONE} for a key the engine does not name.
     */
    static int code(String name)
    {
        final Integer code = CODES.get(name);
        return code == null ? NONE : code.intValue();
    }

    /**
     * Tells whether a key is on the numeric keypad.
     *
     * @param name The name the browser gives its place.
     * @return {@code true} if it is.
     */
    static boolean isKeypad(String name)
    {
        return name.startsWith(KEYPAD);
    }

    /**
     * Private constructor.
     */
    private WebKeys()
    {
        throw new UnsupportedOperationException();
    }
}
