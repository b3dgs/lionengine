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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;

/**
 * Test the AWT key and mouse button tables (REQ-IN-002, REQ-IN-010, ADR-0097, ADR-0351, ADR-0465).
 */
final class AwtCodesTest
{
    /** Exclusive bound of the AWT key codes scanned. */
    private static final int SCAN = 0x1_0000;
    /** First engine key code. */
    private static final int FIRST_KEY = 0x0100;
    /** Number of letters. */
    private static final int LETTERS = 26;
    /** Number of digits. */
    private static final int DIGITS = 10;
    /** Number of function keys. */
    private static final int FUNCTIONS = 12;
    /** Number of engine keys of a desktop keyboard (ADR-0096): every key but {@link Key#BACK} (ADR-0122). */
    private static final int KEYS = 114;

    /**
     * Returns each AWT key with its engine code name, at the standard location.
     *
     * @return The AWT key code and the engine code name.
     */
    static List<Arguments> keys()
    {
        final List<Arguments> keys = new ArrayList<>();
        for (int i = 0; i < LETTERS; i++)
        {
            keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_A + i), "KEY_" + (char) ('A' + i)));
        }
        for (int i = 0; i < DIGITS; i++)
        {
            keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_0 + i), "KEY_DIGIT_" + i));
        }
        for (int i = 0; i < FUNCTIONS; i++)
        {
            keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_F1 + i), "KEY_F" + (i + 1)));
            keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_F13 + i), "KEY_F" + (i + FUNCTIONS + 1)));
        }
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_UP), "KEY_UP"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_DOWN), "KEY_DOWN"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_LEFT), "KEY_LEFT"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_RIGHT), "KEY_RIGHT"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_SPACE), "KEY_SPACE"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_ENTER), "KEY_ENTER"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_ESCAPE), "KEY_ESCAPE"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_TAB), "KEY_TAB"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_BACK_SPACE), "KEY_BACKSPACE"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_INSERT), "KEY_INSERT"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_DELETE), "KEY_DELETE"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_HOME), "KEY_HOME"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_END), "KEY_END"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_PAGE_UP), "KEY_PAGE_UP"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_PAGE_DOWN), "KEY_PAGE_DOWN"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_SHIFT), "KEY_SHIFT_LEFT"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_CONTROL), "KEY_CONTROL_LEFT"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_ALT), "KEY_ALT_LEFT"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_MINUS), "KEY_MINUS"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_EQUALS), "KEY_EQUAL"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_PLUS), "KEY_EQUAL"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_ADD), "KEY_NUMPAD_ADD"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_SUBTRACT), "KEY_NUMPAD_SUBTRACT"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_COMMA), "KEY_COMMA"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_PERIOD), "KEY_PERIOD"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_SLASH), "KEY_SLASH"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_SEMICOLON), "KEY_SEMICOLON"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_QUOTE), "KEY_APOSTROPHE"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_OPEN_BRACKET), "KEY_BRACKET_LEFT"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_CLOSE_BRACKET), "KEY_BRACKET_RIGHT"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_BACK_SLASH), "KEY_BACKSLASH"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_BACK_QUOTE), "KEY_GRAVE"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_CAPS_LOCK), "KEY_CAPS_LOCK"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_PRINTSCREEN), "KEY_PRINT_SCREEN"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_PAUSE), "KEY_PAUSE"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_CONTEXT_MENU), "KEY_MENU"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_WINDOWS), "KEY_SUPER_LEFT"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_META), "KEY_SUPER_LEFT"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_BEGIN), "KEY_NUMPAD_5"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_DECIMAL), "KEY_NUMPAD_DECIMAL"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_SEPARATOR), "KEY_NUMPAD_DECIMAL"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_DIVIDE), "KEY_NUMPAD_DIVIDE"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_MULTIPLY), "KEY_NUMPAD_MULTIPLY"));
        return keys;
    }

    /**
     * Returns each key code sent at the location of the numeric keypad, with and without the num lock, with its engine
     * code name.
     *
     * @return The AWT key code and the engine code name.
     */
    static List<Arguments> keypad()
    {
        final int[] unlocked =
        {
            KeyEvent.VK_INSERT, KeyEvent.VK_END, KeyEvent.VK_DOWN, KeyEvent.VK_PAGE_DOWN, KeyEvent.VK_LEFT,
            KeyEvent.VK_CLEAR, KeyEvent.VK_RIGHT, KeyEvent.VK_HOME, KeyEvent.VK_UP, KeyEvent.VK_PAGE_UP
        };
        final List<Arguments> keys = new ArrayList<>();
        for (int i = 0; i < DIGITS; i++)
        {
            keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_NUMPAD0 + i), "KEY_NUMPAD_" + i));
            keys.add(Arguments.of(Integer.valueOf(unlocked[i]), "KEY_NUMPAD_" + i));
        }
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_KP_DOWN), "KEY_NUMPAD_2"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_KP_LEFT), "KEY_NUMPAD_4"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_BEGIN), "KEY_NUMPAD_5"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_KP_RIGHT), "KEY_NUMPAD_6"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_KP_UP), "KEY_NUMPAD_8"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_DELETE), "KEY_NUMPAD_DECIMAL"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_DECIMAL), "KEY_NUMPAD_DECIMAL"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_DIVIDE), "KEY_NUMPAD_DIVIDE"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_MULTIPLY), "KEY_NUMPAD_MULTIPLY"));
        keys.add(Arguments.of(Integer.valueOf(KeyEvent.VK_ENTER), "KEY_NUMPAD_ENTER"));
        return keys;
    }

    /**
     * A key of the numeric keypad has its own code whatever the num lock, apart from the key that shares its key code.
     *
     * @param keyCode The AWT key code.
     * @param name The engine code name.
     */
    @ParameterizedTest
    @MethodSource("keypad")
    void testKeypad(int keyCode, String name)
    {
        assertEquals(InputCodes.getCode(name), AwtCodes.key(keyCode, KeyEvent.KEY_LOCATION_NUMPAD));
    }

    /**
     * Each AWT key maps to its engine key, at the standard and the left location.
     *
     * @param keyCode The AWT key code.
     * @param name The engine code name.
     */
    @ParameterizedTest
    @MethodSource("keys")
    void testKey(int keyCode, String name)
    {
        assertEquals(InputCodes.getCode(name), AwtCodes.key(keyCode, KeyEvent.KEY_LOCATION_STANDARD));
        assertEquals(InputCodes.getCode(name), AwtCodes.key(keyCode, KeyEvent.KEY_LOCATION_LEFT));
    }

    /**
     * The left and right modifiers follow the key location; an unknown location gives the left key; the alt graph key
     * is the right alt key.
     */
    @Test
    void testModifierLocations()
    {
        assertEquals(Key.SHIFT_LEFT, AwtCodes.key(KeyEvent.VK_SHIFT, KeyEvent.KEY_LOCATION_LEFT));
        assertEquals(Key.SHIFT_RIGHT, AwtCodes.key(KeyEvent.VK_SHIFT, KeyEvent.KEY_LOCATION_RIGHT));
        assertEquals(Key.SHIFT_LEFT, AwtCodes.key(KeyEvent.VK_SHIFT, KeyEvent.KEY_LOCATION_UNKNOWN));
        assertEquals(Key.CONTROL_LEFT, AwtCodes.key(KeyEvent.VK_CONTROL, KeyEvent.KEY_LOCATION_LEFT));
        assertEquals(Key.CONTROL_RIGHT, AwtCodes.key(KeyEvent.VK_CONTROL, KeyEvent.KEY_LOCATION_RIGHT));
        assertEquals(Key.CONTROL_LEFT, AwtCodes.key(KeyEvent.VK_CONTROL, KeyEvent.KEY_LOCATION_UNKNOWN));
        assertEquals(Key.ALT_LEFT, AwtCodes.key(KeyEvent.VK_ALT, KeyEvent.KEY_LOCATION_LEFT));
        assertEquals(Key.ALT_RIGHT, AwtCodes.key(KeyEvent.VK_ALT, KeyEvent.KEY_LOCATION_RIGHT));
        assertEquals(Key.ALT_LEFT, AwtCodes.key(KeyEvent.VK_ALT, KeyEvent.KEY_LOCATION_UNKNOWN));
        assertEquals(Key.ALT_RIGHT, AwtCodes.key(KeyEvent.VK_ALT_GRAPH, KeyEvent.KEY_LOCATION_RIGHT));
        assertEquals(Key.ALT_RIGHT, AwtCodes.key(KeyEvent.VK_ALT_GRAPH, KeyEvent.KEY_LOCATION_STANDARD));
        assertEquals(Key.SUPER_RIGHT, AwtCodes.key(KeyEvent.VK_WINDOWS, KeyEvent.KEY_LOCATION_RIGHT));
        assertEquals(Key.SUPER_RIGHT, AwtCodes.key(KeyEvent.VK_META, KeyEvent.KEY_LOCATION_RIGHT));
        assertEquals(Key.SPACE, AwtCodes.key(KeyEvent.VK_SPACE, KeyEvent.KEY_LOCATION_RIGHT));
    }

    /**
     * A main-row key code at the location of the numeric keypad has no engine code.
     *
     * @param keyCode The AWT key code.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        KeyEvent.VK_MINUS, KeyEvent.VK_EQUALS, KeyEvent.VK_PLUS, KeyEvent.VK_NUM_LOCK, KeyEvent.VK_A
    })
    void testNumpad(int keyCode)
    {
        assertEquals(AwtCodes.NONE, AwtCodes.key(keyCode, KeyEvent.KEY_LOCATION_NUMPAD));
    }

    /**
     * The add and subtract keys of the numeric keypad have their engine codes, apart from the main-row keys.
     */
    @Test
    void testNumpadAddSubtract()
    {
        assertEquals(Key.NUMPAD_ADD, AwtCodes.key(KeyEvent.VK_ADD, KeyEvent.KEY_LOCATION_NUMPAD));
        assertEquals(Key.NUMPAD_SUBTRACT, AwtCodes.key(KeyEvent.VK_SUBTRACT, KeyEvent.KEY_LOCATION_NUMPAD));
        assertEquals(Key.MINUS, AwtCodes.key(KeyEvent.VK_MINUS, KeyEvent.KEY_LOCATION_STANDARD));
        assertEquals(Key.EQUAL, AwtCodes.key(KeyEvent.VK_PLUS, KeyEvent.KEY_LOCATION_STANDARD));
    }

    /**
     * Keys without engine code give none.
     *
     * @param keyCode The AWT key code.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        KeyEvent.VK_UNDEFINED, KeyEvent.VK_NUM_LOCK, KeyEvent.VK_SCROLL_LOCK, KeyEvent.VK_NUMPAD5, KeyEvent.VK_F24 + 1,
        KeyEvent.VK_F13 - 1, -1, SCAN
    })
    void testUnmapped(int keyCode)
    {
        assertEquals(AwtCodes.NONE, AwtCodes.key(keyCode, KeyEvent.KEY_LOCATION_STANDARD));
    }

    /**
     * Every engine key is reached by an AWT key, except the Android back key.
     */
    @Test
    void testEveryKeyMapped()
    {
        final int[] locations =
        {
            KeyEvent.KEY_LOCATION_STANDARD, KeyEvent.KEY_LOCATION_LEFT, KeyEvent.KEY_LOCATION_RIGHT,
            KeyEvent.KEY_LOCATION_NUMPAD
        };
        final Set<Integer> mapped = new HashSet<>();
        for (int keyCode = 0; keyCode < SCAN; keyCode++)
        {
            for (int i = 0; i < locations.length; i++)
            {
                mapped.add(Integer.valueOf(AwtCodes.key(keyCode, locations[i])));
            }
        }
        int keys = 0;
        for (int code = FIRST_KEY; InputCodes.isCode(code); code++)
        {
            if (code != Key.BACK)
            {
                assertTrue(mapped.contains(Integer.valueOf(code)), InputCodes.getName(code));
                keys++;
            }
        }
        assertEquals(KEYS, keys);
        assertFalse(mapped.contains(Integer.valueOf(Key.BACK)));
    }

    /**
     * Mouse buttons 1, 2 and 3 are the left, middle and right pointer buttons; the others have no engine code.
     */
    @Test
    void testButtons()
    {
        assertEquals(PointerButton.LEFT, AwtCodes.button(MouseEvent.BUTTON1));
        assertEquals(PointerButton.MIDDLE, AwtCodes.button(MouseEvent.BUTTON2));
        assertEquals(PointerButton.RIGHT, AwtCodes.button(MouseEvent.BUTTON3));
        assertEquals(AwtCodes.NONE, AwtCodes.button(MouseEvent.NOBUTTON));
        assertEquals(AwtCodes.NONE, AwtCodes.button(MouseEvent.BUTTON3 + 1));
    }
}
