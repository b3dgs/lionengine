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
package com.b3dgs.lionengine.input.ios;

import java.util.Arrays;

import com.b3dgs.lionengine.input.Key;

/**
 * Table of the keys: the usages of the keyboard page of the USB HID tables, which iOS gives, to the codes of
 * {@link Key} (REQ-IN-002, ADR-0543). Plain Java.
 */
final class IosKeys
{
    /** Code of a usage without key. */
    static final int NONE = -1;
    /** Number of usages of the page the table covers. */
    private static final int USAGES = 232;
    /** Usage and code of each key. */
    private static final int[][] KEYS =
    {
        {4, Key.A}, {5, Key.B}, {6, Key.C}, {7, Key.D},
        {8, Key.E}, {9, Key.F}, {10, Key.G}, {11, Key.H},
        {12, Key.I}, {13, Key.J}, {14, Key.K}, {15, Key.L},
        {16, Key.M}, {17, Key.N}, {18, Key.O}, {19, Key.P},
        {20, Key.Q}, {21, Key.R}, {22, Key.S}, {23, Key.T},
        {24, Key.U}, {25, Key.V}, {26, Key.W}, {27, Key.X},
        {28, Key.Y}, {29, Key.Z}, {30, Key.DIGIT_1}, {31, Key.DIGIT_2},
        {32, Key.DIGIT_3}, {33, Key.DIGIT_4}, {34, Key.DIGIT_5}, {35, Key.DIGIT_6},
        {36, Key.DIGIT_7}, {37, Key.DIGIT_8}, {38, Key.DIGIT_9}, {39, Key.DIGIT_0},
        {40, Key.ENTER}, {41, Key.ESCAPE}, {42, Key.BACKSPACE}, {43, Key.TAB},
        {44, Key.SPACE}, {45, Key.MINUS}, {46, Key.EQUAL}, {47, Key.BRACKET_LEFT},
        {48, Key.BRACKET_RIGHT}, {49, Key.BACKSLASH}, {50, Key.BACKSLASH}, {51, Key.SEMICOLON},
        {52, Key.APOSTROPHE}, {53, Key.GRAVE}, {54, Key.COMMA}, {55, Key.PERIOD},
        {56, Key.SLASH}, {57, Key.CAPS_LOCK}, {58, Key.F1}, {59, Key.F2},
        {60, Key.F3}, {61, Key.F4}, {62, Key.F5}, {63, Key.F6},
        {64, Key.F7}, {65, Key.F8}, {66, Key.F9}, {67, Key.F10},
        {68, Key.F11}, {69, Key.F12}, {70, Key.PRINT_SCREEN}, {72, Key.PAUSE},
        {73, Key.INSERT}, {74, Key.HOME}, {75, Key.PAGE_UP}, {76, Key.DELETE},
        {77, Key.END}, {78, Key.PAGE_DOWN}, {79, Key.RIGHT}, {80, Key.LEFT},
        {81, Key.DOWN}, {82, Key.UP}, {84, Key.NUMPAD_DIVIDE}, {85, Key.NUMPAD_MULTIPLY},
        {86, Key.NUMPAD_SUBTRACT}, {87, Key.NUMPAD_ADD}, {88, Key.NUMPAD_ENTER}, {89, Key.NUMPAD_1},
        {90, Key.NUMPAD_2}, {91, Key.NUMPAD_3}, {92, Key.NUMPAD_4}, {93, Key.NUMPAD_5},
        {94, Key.NUMPAD_6}, {95, Key.NUMPAD_7}, {96, Key.NUMPAD_8}, {97, Key.NUMPAD_9},
        {98, Key.NUMPAD_0}, {99, Key.NUMPAD_DECIMAL}, {101, Key.MENU}, {104, Key.F13},
        {105, Key.F14}, {106, Key.F15}, {107, Key.F16}, {108, Key.F17},
        {109, Key.F18}, {110, Key.F19}, {111, Key.F20}, {112, Key.F21},
        {113, Key.F22}, {114, Key.F23}, {115, Key.F24}, {224, Key.CONTROL_LEFT},
        {225, Key.SHIFT_LEFT}, {226, Key.ALT_LEFT}, {227, Key.SUPER_LEFT}, {228, Key.CONTROL_RIGHT},
        {229, Key.SHIFT_RIGHT}, {230, Key.ALT_RIGHT}, {231, Key.SUPER_RIGHT}
    };
    /** Code of each usage. */
    private static final int[] CODES = createCodes();

    /**
     * Creates the table of the codes.
     *
     * @return The code of each usage, {@link #NONE} without key.
     */
    private static int[] createCodes()
    {
        final int[] codes = new int[USAGES];
        Arrays.fill(codes, NONE);
        for (final int[] key : KEYS)
        {
            codes[key[0]] = key[1];
        }
        return codes;
    }

    /**
     * Returns the code of a usage.
     *
     * @param usage The usage, any number.
     * @return The code, {@link #NONE} if the engine has no such key.
     */
    static int code(int usage)
    {
        return usage >= 0 && usage < USAGES ? CODES[usage] : NONE;
    }

    /**
     * Private constructor.
     */
    private IosKeys()
    {
        throw new UnsupportedOperationException();
    }
}
