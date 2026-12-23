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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.lwjgl.glfw.GLFW;

import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;

/**
 * Test the GLFW key and mouse button tables (REQ-IN-002, REQ-IN-010, ADR-0129, ADR-0351, ADR-0465).
 */
final class GlfwCodesTest
{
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
     * Returns each GLFW key token with its engine code name.
     *
     * @return The GLFW key token and the engine code name.
     */
    static List<Arguments> keys()
    {
        final List<Arguments> keys = new ArrayList<>();
        for (int i = 0; i < LETTERS; i++)
        {
            keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_A + i), "KEY_" + (char) ('A' + i)));
        }
        for (int i = 0; i < DIGITS; i++)
        {
            keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_0 + i), "KEY_DIGIT_" + i));
            keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_KP_0 + i), "KEY_NUMPAD_" + i));
        }
        for (int i = 0; i < FUNCTIONS; i++)
        {
            keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_F1 + i), "KEY_F" + (i + 1)));
            keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_F13 + i), "KEY_F" + (i + FUNCTIONS + 1)));
        }
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_UP), "KEY_UP"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_DOWN), "KEY_DOWN"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_LEFT), "KEY_LEFT"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_RIGHT), "KEY_RIGHT"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_SPACE), "KEY_SPACE"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_ENTER), "KEY_ENTER"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_ESCAPE), "KEY_ESCAPE"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_TAB), "KEY_TAB"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_BACKSPACE), "KEY_BACKSPACE"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_INSERT), "KEY_INSERT"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_DELETE), "KEY_DELETE"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_HOME), "KEY_HOME"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_END), "KEY_END"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_PAGE_UP), "KEY_PAGE_UP"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_PAGE_DOWN), "KEY_PAGE_DOWN"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_LEFT_SHIFT), "KEY_SHIFT_LEFT"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_RIGHT_SHIFT), "KEY_SHIFT_RIGHT"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_LEFT_CONTROL), "KEY_CONTROL_LEFT"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_RIGHT_CONTROL), "KEY_CONTROL_RIGHT"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_LEFT_ALT), "KEY_ALT_LEFT"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_RIGHT_ALT), "KEY_ALT_RIGHT"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_MINUS), "KEY_MINUS"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_EQUAL), "KEY_EQUAL"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_KP_ADD), "KEY_NUMPAD_ADD"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_KP_SUBTRACT), "KEY_NUMPAD_SUBTRACT"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_KP_DECIMAL), "KEY_NUMPAD_DECIMAL"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_KP_DIVIDE), "KEY_NUMPAD_DIVIDE"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_KP_MULTIPLY), "KEY_NUMPAD_MULTIPLY"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_KP_ENTER), "KEY_NUMPAD_ENTER"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_COMMA), "KEY_COMMA"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_PERIOD), "KEY_PERIOD"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_SLASH), "KEY_SLASH"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_SEMICOLON), "KEY_SEMICOLON"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_APOSTROPHE), "KEY_APOSTROPHE"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_LEFT_BRACKET), "KEY_BRACKET_LEFT"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_RIGHT_BRACKET), "KEY_BRACKET_RIGHT"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_BACKSLASH), "KEY_BACKSLASH"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_GRAVE_ACCENT), "KEY_GRAVE"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_CAPS_LOCK), "KEY_CAPS_LOCK"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_PRINT_SCREEN), "KEY_PRINT_SCREEN"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_PAUSE), "KEY_PAUSE"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_MENU), "KEY_MENU"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_LEFT_SUPER), "KEY_SUPER_LEFT"));
        keys.add(Arguments.of(Integer.valueOf(GLFW.GLFW_KEY_RIGHT_SUPER), "KEY_SUPER_RIGHT"));
        return keys;
    }

    /**
     * Each GLFW key token maps to the engine key at its position and back, the left and right modifiers apart.
     *
     * @param key The GLFW key token.
     * @param name The engine code name.
     */
    @ParameterizedTest
    @MethodSource("keys")
    void testKey(int key, String name)
    {
        assertEquals(InputCodes.getCode(name), GlfwCodes.key(key));
        assertEquals(key, GlfwCodes.token(InputCodes.getCode(name)));
    }

    /**
     * A code that GLFW has no key for gives no token.
     */
    @Test
    void testNoToken()
    {
        assertEquals(GlfwCodes.NONE, GlfwCodes.token(Key.BACK));
        assertEquals(GlfwCodes.NONE, GlfwCodes.token(PointerButton.LEFT));
        assertEquals(GlfwCodes.NONE, GlfwCodes.token(GlfwCodes.NONE));
    }

    /**
     * Keys without engine code give none: the equal key of the numeric keypad, the num lock and scroll lock keys, the
     * extra keys of a non-US keyboard, {@code F25}, a key without token and values beyond the tokens.
     *
     * @param key The GLFW key token.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        GLFW.GLFW_KEY_KP_EQUAL, GLFW.GLFW_KEY_NUM_LOCK, GLFW.GLFW_KEY_SCROLL_LOCK, GLFW.GLFW_KEY_WORLD_1,
        GLFW.GLFW_KEY_WORLD_2, GLFW.GLFW_KEY_F25, GLFW.GLFW_KEY_UNKNOWN, GLFW.GLFW_KEY_LAST + 1, Integer.MIN_VALUE,
        Integer.MAX_VALUE
    })
    void testUnmapped(int key)
    {
        assertEquals(GlfwCodes.NONE, GlfwCodes.key(key));
    }

    /**
     * Every engine key is reached by exactly one GLFW key token, except the Android back key.
     */
    @Test
    void testEveryKeyMapped()
    {
        final Set<Integer> mapped = new HashSet<>();
        int tokens = 0;
        for (int key = GLFW.GLFW_KEY_UNKNOWN; key <= GLFW.GLFW_KEY_LAST; key++)
        {
            final int code = GlfwCodes.key(key);
            if (code != GlfwCodes.NONE)
            {
                assertTrue(mapped.add(Integer.valueOf(code)), InputCodes.getName(code));
                tokens++;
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
        assertEquals(KEYS, tokens);
        assertFalse(mapped.contains(Integer.valueOf(Key.BACK)));
    }

    /**
     * Mouse buttons 1, 2 and 3 of GLFW are the left, right and middle pointer buttons; the others have no engine code.
     */
    @Test
    void testButtons()
    {
        assertEquals(PointerButton.LEFT, GlfwCodes.button(GLFW.GLFW_MOUSE_BUTTON_1));
        assertEquals(PointerButton.RIGHT, GlfwCodes.button(GLFW.GLFW_MOUSE_BUTTON_2));
        assertEquals(PointerButton.MIDDLE, GlfwCodes.button(GLFW.GLFW_MOUSE_BUTTON_3));
        assertEquals(GlfwCodes.NONE, GlfwCodes.button(GLFW.GLFW_MOUSE_BUTTON_4));
        assertEquals(GlfwCodes.NONE, GlfwCodes.button(GLFW.GLFW_MOUSE_BUTTON_LAST));
        assertEquals(GlfwCodes.NONE, GlfwCodes.button(-1));
    }
}
