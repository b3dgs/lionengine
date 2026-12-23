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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import android.view.KeyEvent;

import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.input.Key;

/**
 * Test the Android key and gamepad button tables, on the JVM (REQ-IN-002, REQ-IN-010, ADR-0097, ADR-0122, ADR-0351).
 */
final class AndroidCodesTest
{
    /** Exclusive bound of the Android key codes scanned, above every key code of the platform. */
    private static final int SCAN = 0x0400;
    /** Number of engine keys, {@link Key#BACK} included. */
    private static final int KEYS = 115;
    /** Number of engine gamepad buttons. */
    private static final int BUTTONS = 14;

    /**
     * Returns the engine codes reached by a table over every Android key code.
     *
     * @param gamepad {@code true} for the gamepad table.
     * @return The codes.
     */
    private static Set<Integer> reached(boolean gamepad)
    {
        final Set<Integer> codes = new HashSet<>();
        for (int keyCode = -1; keyCode < SCAN; keyCode++)
        {
            codes.add(Integer.valueOf(gamepad ? AndroidCodes.button(keyCode) : AndroidCodes.key(keyCode)));
        }
        codes.remove(Integer.valueOf(AndroidCodes.NONE));
        return codes;
    }

    /**
     * Keys of a keyboard map to the engine key at the same position.
     */
    @Test
    void testKeys()
    {
        assertEquals(Key.A, AndroidCodes.key(KeyEvent.KEYCODE_A));
        assertEquals(Key.Z, AndroidCodes.key(KeyEvent.KEYCODE_Z));
        assertEquals(Key.DIGIT_0, AndroidCodes.key(KeyEvent.KEYCODE_0));
        assertEquals(Key.DIGIT_9, AndroidCodes.key(KeyEvent.KEYCODE_9));
        assertEquals(Key.F1, AndroidCodes.key(KeyEvent.KEYCODE_F1));
        assertEquals(Key.F12, AndroidCodes.key(KeyEvent.KEYCODE_F12));
        assertEquals(Key.UP, AndroidCodes.key(KeyEvent.KEYCODE_DPAD_UP));
        assertEquals(Key.DOWN, AndroidCodes.key(KeyEvent.KEYCODE_DPAD_DOWN));
        assertEquals(Key.LEFT, AndroidCodes.key(KeyEvent.KEYCODE_DPAD_LEFT));
        assertEquals(Key.RIGHT, AndroidCodes.key(KeyEvent.KEYCODE_DPAD_RIGHT));
        assertEquals(Key.SPACE, AndroidCodes.key(KeyEvent.KEYCODE_SPACE));
        assertEquals(Key.ENTER, AndroidCodes.key(KeyEvent.KEYCODE_ENTER));
        assertEquals(Key.ESCAPE, AndroidCodes.key(KeyEvent.KEYCODE_ESCAPE));
        assertEquals(Key.TAB, AndroidCodes.key(KeyEvent.KEYCODE_TAB));
        assertEquals(Key.BACKSPACE, AndroidCodes.key(KeyEvent.KEYCODE_DEL));
        assertEquals(Key.DELETE, AndroidCodes.key(KeyEvent.KEYCODE_FORWARD_DEL));
        assertEquals(Key.INSERT, AndroidCodes.key(KeyEvent.KEYCODE_INSERT));
        assertEquals(Key.HOME, AndroidCodes.key(KeyEvent.KEYCODE_MOVE_HOME));
        assertEquals(Key.END, AndroidCodes.key(KeyEvent.KEYCODE_MOVE_END));
        assertEquals(Key.PAGE_UP, AndroidCodes.key(KeyEvent.KEYCODE_PAGE_UP));
        assertEquals(Key.PAGE_DOWN, AndroidCodes.key(KeyEvent.KEYCODE_PAGE_DOWN));
        assertEquals(Key.SHIFT_LEFT, AndroidCodes.key(KeyEvent.KEYCODE_SHIFT_LEFT));
        assertEquals(Key.SHIFT_RIGHT, AndroidCodes.key(KeyEvent.KEYCODE_SHIFT_RIGHT));
        assertEquals(Key.CONTROL_LEFT, AndroidCodes.key(KeyEvent.KEYCODE_CTRL_LEFT));
        assertEquals(Key.CONTROL_RIGHT, AndroidCodes.key(KeyEvent.KEYCODE_CTRL_RIGHT));
        assertEquals(Key.ALT_LEFT, AndroidCodes.key(KeyEvent.KEYCODE_ALT_LEFT));
        assertEquals(Key.ALT_RIGHT, AndroidCodes.key(KeyEvent.KEYCODE_ALT_RIGHT));
        assertEquals(Key.BACK, AndroidCodes.key(KeyEvent.KEYCODE_BACK));
    }

    /**
     * The minus and equals keys of the main row, the plus key as the equals key, and the add and subtract keys of the
     * numeric keypad map to their engine keys (ADR-0351).
     */
    @Test
    void testMinusEqualsKeypad()
    {
        assertEquals(Key.MINUS, AndroidCodes.key(KeyEvent.KEYCODE_MINUS));
        assertEquals(Key.EQUAL, AndroidCodes.key(KeyEvent.KEYCODE_EQUALS));
        assertEquals(Key.EQUAL, AndroidCodes.key(KeyEvent.KEYCODE_PLUS));
        assertEquals(Key.NUMPAD_ADD, AndroidCodes.key(KeyEvent.KEYCODE_NUMPAD_ADD));
        assertEquals(Key.NUMPAD_SUBTRACT, AndroidCodes.key(KeyEvent.KEYCODE_NUMPAD_SUBTRACT));
        assertEquals(AndroidCodes.NONE, AndroidCodes.button(KeyEvent.KEYCODE_MINUS));
    }

    /**
     * The keys of the numeric keypad, the punctuation, the system keys and the function keys beyond {@code F12} map to
     * their engine keys; the menu key stays with the system (ADR-0122, ADR-0465).
     */
    @Test
    void testKeypadPunctuationSystem()
    {
        assertEquals(Key.NUMPAD_0, AndroidCodes.key(KeyEvent.KEYCODE_NUMPAD_0));
        assertEquals(Key.NUMPAD_9, AndroidCodes.key(KeyEvent.KEYCODE_NUMPAD_9));
        assertEquals(Key.NUMPAD_DECIMAL, AndroidCodes.key(KeyEvent.KEYCODE_NUMPAD_DOT));
        assertEquals(Key.NUMPAD_DECIMAL, AndroidCodes.key(KeyEvent.KEYCODE_NUMPAD_COMMA));
        assertEquals(Key.NUMPAD_DIVIDE, AndroidCodes.key(KeyEvent.KEYCODE_NUMPAD_DIVIDE));
        assertEquals(Key.NUMPAD_MULTIPLY, AndroidCodes.key(KeyEvent.KEYCODE_NUMPAD_MULTIPLY));
        assertEquals(Key.NUMPAD_ENTER, AndroidCodes.key(KeyEvent.KEYCODE_NUMPAD_ENTER));
        assertEquals(Key.COMMA, AndroidCodes.key(KeyEvent.KEYCODE_COMMA));
        assertEquals(Key.PERIOD, AndroidCodes.key(KeyEvent.KEYCODE_PERIOD));
        assertEquals(Key.SLASH, AndroidCodes.key(KeyEvent.KEYCODE_SLASH));
        assertEquals(Key.SEMICOLON, AndroidCodes.key(KeyEvent.KEYCODE_SEMICOLON));
        assertEquals(Key.APOSTROPHE, AndroidCodes.key(KeyEvent.KEYCODE_APOSTROPHE));
        assertEquals(Key.BRACKET_LEFT, AndroidCodes.key(KeyEvent.KEYCODE_LEFT_BRACKET));
        assertEquals(Key.BRACKET_RIGHT, AndroidCodes.key(KeyEvent.KEYCODE_RIGHT_BRACKET));
        assertEquals(Key.BACKSLASH, AndroidCodes.key(KeyEvent.KEYCODE_BACKSLASH));
        assertEquals(Key.GRAVE, AndroidCodes.key(KeyEvent.KEYCODE_GRAVE));
        assertEquals(Key.CAPS_LOCK, AndroidCodes.key(KeyEvent.KEYCODE_CAPS_LOCK));
        assertEquals(Key.PRINT_SCREEN, AndroidCodes.key(KeyEvent.KEYCODE_SYSRQ));
        assertEquals(Key.PAUSE, AndroidCodes.key(KeyEvent.KEYCODE_BREAK));
        assertEquals(Key.SUPER_LEFT, AndroidCodes.key(KeyEvent.KEYCODE_META_LEFT));
        assertEquals(Key.SUPER_RIGHT, AndroidCodes.key(KeyEvent.KEYCODE_META_RIGHT));
        assertEquals(Key.F13, AndroidCodes.key(KeyEvent.KEYCODE_F13));
        assertEquals(Key.F24, AndroidCodes.key(KeyEvent.KEYCODE_F24));
        assertEquals(AndroidCodes.NONE, AndroidCodes.key(KeyEvent.KEYCODE_MENU));
    }

    /**
     * Buttons of a gamepad map to the engine button at the same position of the standard layout.
     */
    @Test
    void testButtons()
    {
        assertEquals(GamepadButton.A, AndroidCodes.button(KeyEvent.KEYCODE_BUTTON_A));
        assertEquals(GamepadButton.B, AndroidCodes.button(KeyEvent.KEYCODE_BUTTON_B));
        assertEquals(GamepadButton.X, AndroidCodes.button(KeyEvent.KEYCODE_BUTTON_X));
        assertEquals(GamepadButton.Y, AndroidCodes.button(KeyEvent.KEYCODE_BUTTON_Y));
        assertEquals(GamepadButton.LEFT_SHOULDER, AndroidCodes.button(KeyEvent.KEYCODE_BUTTON_L1));
        assertEquals(GamepadButton.RIGHT_SHOULDER, AndroidCodes.button(KeyEvent.KEYCODE_BUTTON_R1));
        assertEquals(GamepadButton.LEFT_STICK, AndroidCodes.button(KeyEvent.KEYCODE_BUTTON_THUMBL));
        assertEquals(GamepadButton.RIGHT_STICK, AndroidCodes.button(KeyEvent.KEYCODE_BUTTON_THUMBR));
        assertEquals(GamepadButton.DPAD_UP, AndroidCodes.button(KeyEvent.KEYCODE_DPAD_UP));
        assertEquals(GamepadButton.DPAD_DOWN, AndroidCodes.button(KeyEvent.KEYCODE_DPAD_DOWN));
        assertEquals(GamepadButton.DPAD_LEFT, AndroidCodes.button(KeyEvent.KEYCODE_DPAD_LEFT));
        assertEquals(GamepadButton.DPAD_RIGHT, AndroidCodes.button(KeyEvent.KEYCODE_DPAD_RIGHT));
        assertEquals(GamepadButton.START, AndroidCodes.button(KeyEvent.KEYCODE_BUTTON_START));
        assertEquals(GamepadButton.BACK, AndroidCodes.button(KeyEvent.KEYCODE_BUTTON_SELECT));
    }

    /**
     * Keys without engine code give none in both tables.
     *
     * @param keyCode The Android key code.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        KeyEvent.KEYCODE_UNKNOWN, KeyEvent.KEYCODE_NUM_LOCK, KeyEvent.KEYCODE_NUMPAD_EQUALS, KeyEvent.KEYCODE_VOLUME_UP,
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_SCROLL_LOCK, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2,
        KeyEvent.KEYCODE_BUTTON_MODE, -1, SCAN, Integer.MAX_VALUE
    })
    void testUnmapped(int keyCode)
    {
        assertEquals(AndroidCodes.NONE, AndroidCodes.key(keyCode));
        assertEquals(AndroidCodes.NONE, AndroidCodes.button(keyCode));
    }

    /**
     * The trigger keys give the trigger axes, and are no buttons.
     */
    @Test
    void testTriggers()
    {
        assertEquals(GamepadAxis.LEFT_TRIGGER, AndroidCodes.trigger(KeyEvent.KEYCODE_BUTTON_L2));
        assertEquals(GamepadAxis.RIGHT_TRIGGER, AndroidCodes.trigger(KeyEvent.KEYCODE_BUTTON_R2));
        assertEquals(AndroidCodes.NONE, AndroidCodes.trigger(KeyEvent.KEYCODE_BUTTON_L1));
        assertEquals(AndroidCodes.NONE, AndroidCodes.button(KeyEvent.KEYCODE_BUTTON_L2));
    }

    /**
     * A gamepad button is no key of a keyboard, and a letter no gamepad button.
     */
    @Test
    void testSeparateTables()
    {
        assertEquals(AndroidCodes.NONE, AndroidCodes.key(KeyEvent.KEYCODE_BUTTON_A));
        assertEquals(AndroidCodes.NONE, AndroidCodes.button(KeyEvent.KEYCODE_A));
        assertEquals(AndroidCodes.NONE, AndroidCodes.button(KeyEvent.KEYCODE_BACK));
    }

    /**
     * Every engine key, the back key included, is reached by an Android key, except the menu key left to the system,
     * and every gamepad button by a gamepad key.
     */
    @Test
    void testEveryCodeMapped()
    {
        final Set<Integer> keys = reached(false);
        final Set<Integer> buttons = reached(true);

        assertEquals(KEYS - 1, keys.size());
        for (int code = Key.A; code < Key.A + KEYS; code++)
        {
            assertEquals(code != Key.MENU, keys.contains(Integer.valueOf(code)), InputCodes.getName(code));
        }
        assertFalse(InputCodes.isCode(Key.A + KEYS));
        assertEquals(BUTTONS, buttons.size());
        for (int code = GamepadButton.A; code < GamepadButton.A + BUTTONS; code++)
        {
            assertTrue(buttons.contains(Integer.valueOf(code)), InputCodes.getName(code));
        }
        assertFalse(InputCodes.isCode(GamepadButton.A + BUTTONS));
    }
}
