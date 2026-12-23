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

/**
 * Engine codes of the keyboard keys (REQ-IN-001, REQ-IN-010, ADR-0035, ADR-0096, ADR-0351, ADR-0465).
 *
 * <p>
 * Codes are engine-defined {@code int} constants in the keyboard range {@code [0x0100, 0x01FF]} of the flat code
 * space of {@link InputCodes}; an adapter maps the platform key codes to them and no platform code leaves it. Keys
 * are named by their position on a US layout: a code names a key, not the character the layout of the player types
 * with it, which comes from {@link InputState#getTypedText()}. In a bindings file a key is named {@code KEY_}
 * followed by the constant name, for example {@code KEY_SPACE}. A key added later takes the code after the last one,
 * so the existing codes keep their values (ADR-0351). The keys of the numeric keypad have codes of their own, the same
 * whatever the num lock (ADR-0465).
 * </p>
 *
 * <p>
 * Keyboard layouts (ADR-0465): on a US layout every adapter gives the same code for the same key. On another layout the
 * GLFW adapter still gives the position ({@link #Q} is the key left of {@link #W} on a US keyboard, which types {@code
 * A} on a French one), and the Android adapter the key code of the system, which is the position unless its keyboard
 * layout maps the keys again; the AWT adapter gives the key that types the letter, since AWT tells no position. So one
 * bindings file can put a group such as W, A, S, D on different keys from one platform to another, and the keys a
 * player chose do not always carry over: a game lets its player change the keys, and prefers keys that do not depend on
 * the layout, such as the arrows, for its defaults. A key menu prints what a key types for its player with
 * {@link InputDevice#getKeyCharacter(int)}, where the adapter knows it (ADR-0472).
 * </p>
 *
 * @since 11.0.0
 */
public final class Key
{
    /** The letter key A. Definition-file name {@code KEY_A}. */
    public static final int A = 0x0100;
    /** The letter key B. Definition-file name {@code KEY_B}. */
    public static final int B = A + 1;
    /** The letter key C. Definition-file name {@code KEY_C}. */
    public static final int C = B + 1;
    /** The letter key D. Definition-file name {@code KEY_D}. */
    public static final int D = C + 1;
    /** The letter key E. Definition-file name {@code KEY_E}. */
    public static final int E = D + 1;
    /** The letter key F. Definition-file name {@code KEY_F}. */
    public static final int F = E + 1;
    /** The letter key G. Definition-file name {@code KEY_G}. */
    public static final int G = F + 1;
    /** The letter key H. Definition-file name {@code KEY_H}. */
    public static final int H = G + 1;
    /** The letter key I. Definition-file name {@code KEY_I}. */
    public static final int I = H + 1;
    /** The letter key J. Definition-file name {@code KEY_J}. */
    public static final int J = I + 1;
    /** The letter key K. Definition-file name {@code KEY_K}. */
    public static final int K = J + 1;
    /** The letter key L. Definition-file name {@code KEY_L}. */
    public static final int L = K + 1;
    /** The letter key M. Definition-file name {@code KEY_M}. */
    public static final int M = L + 1;
    /** The letter key N. Definition-file name {@code KEY_N}. */
    public static final int N = M + 1;
    /** The letter key O. Definition-file name {@code KEY_O}. */
    public static final int O = N + 1;
    /** The letter key P. Definition-file name {@code KEY_P}. */
    public static final int P = O + 1;
    /** The letter key Q. Definition-file name {@code KEY_Q}. */
    public static final int Q = P + 1;
    /** The letter key R. Definition-file name {@code KEY_R}. */
    public static final int R = Q + 1;
    /** The letter key S. Definition-file name {@code KEY_S}. */
    public static final int S = R + 1;
    /** The letter key T. Definition-file name {@code KEY_T}. */
    public static final int T = S + 1;
    /** The letter key U. Definition-file name {@code KEY_U}. */
    public static final int U = T + 1;
    /** The letter key V. Definition-file name {@code KEY_V}. */
    public static final int V = U + 1;
    /** The letter key W. Definition-file name {@code KEY_W}. */
    public static final int W = V + 1;
    /** The letter key X. Definition-file name {@code KEY_X}. */
    public static final int X = W + 1;
    /** The letter key Y. Definition-file name {@code KEY_Y}. */
    public static final int Y = X + 1;
    /** The letter key Z. Definition-file name {@code KEY_Z}. */
    public static final int Z = Y + 1;
    /** The digit key 0 of the main keyboard row. Definition-file name {@code KEY_DIGIT_0}. */
    public static final int DIGIT_0 = Z + 1;
    /** The digit key 1 of the main keyboard row. Definition-file name {@code KEY_DIGIT_1}. */
    public static final int DIGIT_1 = DIGIT_0 + 1;
    /** The digit key 2 of the main keyboard row. Definition-file name {@code KEY_DIGIT_2}. */
    public static final int DIGIT_2 = DIGIT_1 + 1;
    /** The digit key 3 of the main keyboard row. Definition-file name {@code KEY_DIGIT_3}. */
    public static final int DIGIT_3 = DIGIT_2 + 1;
    /** The digit key 4 of the main keyboard row. Definition-file name {@code KEY_DIGIT_4}. */
    public static final int DIGIT_4 = DIGIT_3 + 1;
    /** The digit key 5 of the main keyboard row. Definition-file name {@code KEY_DIGIT_5}. */
    public static final int DIGIT_5 = DIGIT_4 + 1;
    /** The digit key 6 of the main keyboard row. Definition-file name {@code KEY_DIGIT_6}. */
    public static final int DIGIT_6 = DIGIT_5 + 1;
    /** The digit key 7 of the main keyboard row. Definition-file name {@code KEY_DIGIT_7}. */
    public static final int DIGIT_7 = DIGIT_6 + 1;
    /** The digit key 8 of the main keyboard row. Definition-file name {@code KEY_DIGIT_8}. */
    public static final int DIGIT_8 = DIGIT_7 + 1;
    /** The digit key 9 of the main keyboard row. Definition-file name {@code KEY_DIGIT_9}. */
    public static final int DIGIT_9 = DIGIT_8 + 1;
    /** The function key F1. Definition-file name {@code KEY_F1}. */
    public static final int F1 = DIGIT_9 + 1;
    /** The function key F2. Definition-file name {@code KEY_F2}. */
    public static final int F2 = F1 + 1;
    /** The function key F3. Definition-file name {@code KEY_F3}. */
    public static final int F3 = F2 + 1;
    /** The function key F4. Definition-file name {@code KEY_F4}. */
    public static final int F4 = F3 + 1;
    /** The function key F5. Definition-file name {@code KEY_F5}. */
    public static final int F5 = F4 + 1;
    /** The function key F6. Definition-file name {@code KEY_F6}. */
    public static final int F6 = F5 + 1;
    /** The function key F7. Definition-file name {@code KEY_F7}. */
    public static final int F7 = F6 + 1;
    /** The function key F8. Definition-file name {@code KEY_F8}. */
    public static final int F8 = F7 + 1;
    /** The function key F9. Definition-file name {@code KEY_F9}. */
    public static final int F9 = F8 + 1;
    /** The function key F10. Definition-file name {@code KEY_F10}. */
    public static final int F10 = F9 + 1;
    /** The function key F11. Definition-file name {@code KEY_F11}. */
    public static final int F11 = F10 + 1;
    /** The function key F12. Definition-file name {@code KEY_F12}. */
    public static final int F12 = F11 + 1;
    /** The up arrow key. Definition-file name {@code KEY_UP}. */
    public static final int UP = F12 + 1;
    /** The down arrow key. Definition-file name {@code KEY_DOWN}. */
    public static final int DOWN = UP + 1;
    /** The left arrow key. Definition-file name {@code KEY_LEFT}. */
    public static final int LEFT = DOWN + 1;
    /** The right arrow key. Definition-file name {@code KEY_RIGHT}. */
    public static final int RIGHT = LEFT + 1;
    /** The space bar. Definition-file name {@code KEY_SPACE}. */
    public static final int SPACE = RIGHT + 1;
    /** The enter (return) key. Definition-file name {@code KEY_ENTER}. */
    public static final int ENTER = SPACE + 1;
    /** The escape key. Definition-file name {@code KEY_ESCAPE}. */
    public static final int ESCAPE = ENTER + 1;
    /** The tabulation key. Definition-file name {@code KEY_TAB}. */
    public static final int TAB = ESCAPE + 1;
    /** The backspace key. Definition-file name {@code KEY_BACKSPACE}. */
    public static final int BACKSPACE = TAB + 1;
    /** The insert key. Definition-file name {@code KEY_INSERT}. */
    public static final int INSERT = BACKSPACE + 1;
    /** The delete key. Definition-file name {@code KEY_DELETE}. */
    public static final int DELETE = INSERT + 1;
    /** The home key. Definition-file name {@code KEY_HOME}. */
    public static final int HOME = DELETE + 1;
    /** The end key. Definition-file name {@code KEY_END}. */
    public static final int END = HOME + 1;
    /** The page up key. Definition-file name {@code KEY_PAGE_UP}. */
    public static final int PAGE_UP = END + 1;
    /** The page down key. Definition-file name {@code KEY_PAGE_DOWN}. */
    public static final int PAGE_DOWN = PAGE_UP + 1;
    /** The left shift key. Definition-file name {@code KEY_SHIFT_LEFT}. */
    public static final int SHIFT_LEFT = PAGE_DOWN + 1;
    /** The right shift key. Definition-file name {@code KEY_SHIFT_RIGHT}. */
    public static final int SHIFT_RIGHT = SHIFT_LEFT + 1;
    /** The left control key. Definition-file name {@code KEY_CONTROL_LEFT}. */
    public static final int CONTROL_LEFT = SHIFT_RIGHT + 1;
    /** The right control key. Definition-file name {@code KEY_CONTROL_RIGHT}. */
    public static final int CONTROL_RIGHT = CONTROL_LEFT + 1;
    /** The left alt key. Definition-file name {@code KEY_ALT_LEFT}. */
    public static final int ALT_LEFT = CONTROL_RIGHT + 1;
    /** The right alt key (alt gr on some layouts). Definition-file name {@code KEY_ALT_RIGHT}. */
    public static final int ALT_RIGHT = ALT_LEFT + 1;
    /**
     * The back key of an Android device (its system back key, or the back gesture), which a desktop keyboard does not
     * have: posted by {@code input-android} only (ADR-0122). Definition-file name {@code KEY_BACK}.
     */
    public static final int BACK = ALT_RIGHT + 1;
    /**
     * The minus key of the main row, the key that carries {@code -} and {@code _} on a US layout (ADR-0351).
     * Definition-file name {@code KEY_MINUS}.
     */
    public static final int MINUS = BACK + 1;
    /**
     * The equal key of the main row, the key that carries {@code =} and {@code +} on a US layout; a platform plus key
     * of the main row is posted as this key (ADR-0351). Definition-file name {@code KEY_EQUAL}.
     */
    public static final int EQUAL = MINUS + 1;
    /** The add key ({@code +}) of the numeric keypad (ADR-0351). Definition-file name {@code KEY_NUMPAD_ADD}. */
    public static final int NUMPAD_ADD = EQUAL + 1;
    /**
     * The subtract key ({@code -}) of the numeric keypad (ADR-0351). Definition-file name {@code KEY_NUMPAD_SUBTRACT}.
     */
    public static final int NUMPAD_SUBTRACT = NUMPAD_ADD + 1;
    /** The {@code 0} key of the numeric keypad (ADR-0465). Definition-file name {@code KEY_NUMPAD_0}. */
    public static final int NUMPAD_0 = NUMPAD_SUBTRACT + 1;
    /** The {@code 1} key of the numeric keypad (ADR-0465). Definition-file name {@code KEY_NUMPAD_1}. */
    public static final int NUMPAD_1 = NUMPAD_0 + 1;
    /** The {@code 2} key of the numeric keypad (ADR-0465). Definition-file name {@code KEY_NUMPAD_2}. */
    public static final int NUMPAD_2 = NUMPAD_1 + 1;
    /** The {@code 3} key of the numeric keypad (ADR-0465). Definition-file name {@code KEY_NUMPAD_3}. */
    public static final int NUMPAD_3 = NUMPAD_2 + 1;
    /** The {@code 4} key of the numeric keypad (ADR-0465). Definition-file name {@code KEY_NUMPAD_4}. */
    public static final int NUMPAD_4 = NUMPAD_3 + 1;
    /** The {@code 5} key of the numeric keypad (ADR-0465). Definition-file name {@code KEY_NUMPAD_5}. */
    public static final int NUMPAD_5 = NUMPAD_4 + 1;
    /** The {@code 6} key of the numeric keypad (ADR-0465). Definition-file name {@code KEY_NUMPAD_6}. */
    public static final int NUMPAD_6 = NUMPAD_5 + 1;
    /** The {@code 7} key of the numeric keypad (ADR-0465). Definition-file name {@code KEY_NUMPAD_7}. */
    public static final int NUMPAD_7 = NUMPAD_6 + 1;
    /** The {@code 8} key of the numeric keypad (ADR-0465). Definition-file name {@code KEY_NUMPAD_8}. */
    public static final int NUMPAD_8 = NUMPAD_7 + 1;
    /** The {@code 9} key of the numeric keypad (ADR-0465). Definition-file name {@code KEY_NUMPAD_9}. */
    public static final int NUMPAD_9 = NUMPAD_8 + 1;
    /**
     * The decimal separator key of the numeric keypad, whatever the num lock (ADR-0465). Definition-file name {@code
     * KEY_NUMPAD_DECIMAL}.
     */
    public static final int NUMPAD_DECIMAL = NUMPAD_9 + 1;
    /** The divide key ({@code /}) of the numeric keypad (ADR-0465). Definition-file name {@code KEY_NUMPAD_DIVIDE}. */
    public static final int NUMPAD_DIVIDE = NUMPAD_DECIMAL + 1;
    /**
     * The multiply key ({@code *}) of the numeric keypad (ADR-0465). Definition-file name {@code KEY_NUMPAD_MULTIPLY}.
     */
    public static final int NUMPAD_MULTIPLY = NUMPAD_DIVIDE + 1;
    /**
     * The enter key of the numeric keypad, apart from {@link #ENTER}: a menu binds both (ADR-0465). Definition-file
     * name {@code KEY_NUMPAD_ENTER}.
     */
    public static final int NUMPAD_ENTER = NUMPAD_MULTIPLY + 1;
    /** The key that carries {@code ,} on a US layout (ADR-0465). Definition-file name {@code KEY_COMMA}. */
    public static final int COMMA = NUMPAD_ENTER + 1;
    /** The key that carries {@code .} on a US layout (ADR-0465). Definition-file name {@code KEY_PERIOD}. */
    public static final int PERIOD = COMMA + 1;
    /** The key that carries {@code /} on a US layout (ADR-0465). Definition-file name {@code KEY_SLASH}. */
    public static final int SLASH = PERIOD + 1;
    /** The key that carries {@code ;} on a US layout (ADR-0465). Definition-file name {@code KEY_SEMICOLON}. */
    public static final int SEMICOLON = SLASH + 1;
    /** The key that carries {@code '} on a US layout (ADR-0465). Definition-file name {@code KEY_APOSTROPHE}. */
    public static final int APOSTROPHE = SEMICOLON + 1;
    /** The key that carries {@code [} on a US layout (ADR-0465). Definition-file name {@code KEY_BRACKET_LEFT}. */
    public static final int BRACKET_LEFT = APOSTROPHE + 1;
    /** The key that carries {@code ]} on a US layout (ADR-0465). Definition-file name {@code KEY_BRACKET_RIGHT}. */
    public static final int BRACKET_RIGHT = BRACKET_LEFT + 1;
    /** The key that carries {@code \} on a US layout (ADR-0465). Definition-file name {@code KEY_BACKSLASH}. */
    public static final int BACKSLASH = BRACKET_RIGHT + 1;
    /**
     * The key that carries {@code `} on a US layout, left of the digit {@code 1} (ADR-0465). Definition-file name
     * {@code KEY_GRAVE}.
     */
    public static final int GRAVE = BACKSLASH + 1;
    /** The caps lock key (ADR-0465). Definition-file name {@code KEY_CAPS_LOCK}. */
    public static final int CAPS_LOCK = GRAVE + 1;
    /**
     * The print screen key; some systems keep it, or tell its release only (ADR-0465). Definition-file name {@code
     * KEY_PRINT_SCREEN}.
     */
    public static final int PRINT_SCREEN = CAPS_LOCK + 1;
    /** The pause key (ADR-0465). Definition-file name {@code KEY_PAUSE}. */
    public static final int PAUSE = PRINT_SCREEN + 1;
    /**
     * The menu key, which opens a context menu on a desktop; the Android adapter leaves it to the system (ADR-0465).
     * Definition-file name {@code KEY_MENU}.
     */
    public static final int MENU = PAUSE + 1;
    /**
     * The left system key (Windows, Command or Super); most systems keep some of its presses (ADR-0465).
     * Definition-file name {@code KEY_SUPER_LEFT}.
     */
    public static final int SUPER_LEFT = MENU + 1;
    /**
     * The right system key (Windows, Command or Super); most systems keep some of its presses (ADR-0465).
     * Definition-file name {@code KEY_SUPER_RIGHT}.
     */
    public static final int SUPER_RIGHT = SUPER_LEFT + 1;
    /** The function key F13 (ADR-0465). Definition-file name {@code KEY_F13}. */
    public static final int F13 = SUPER_RIGHT + 1;
    /** The function key F14 (ADR-0465). Definition-file name {@code KEY_F14}. */
    public static final int F14 = F13 + 1;
    /** The function key F15 (ADR-0465). Definition-file name {@code KEY_F15}. */
    public static final int F15 = F14 + 1;
    /** The function key F16 (ADR-0465). Definition-file name {@code KEY_F16}. */
    public static final int F16 = F15 + 1;
    /** The function key F17 (ADR-0465). Definition-file name {@code KEY_F17}. */
    public static final int F17 = F16 + 1;
    /** The function key F18 (ADR-0465). Definition-file name {@code KEY_F18}. */
    public static final int F18 = F17 + 1;
    /** The function key F19 (ADR-0465). Definition-file name {@code KEY_F19}. */
    public static final int F19 = F18 + 1;
    /** The function key F20 (ADR-0465). Definition-file name {@code KEY_F20}. */
    public static final int F20 = F19 + 1;
    /** The function key F21 (ADR-0465). Definition-file name {@code KEY_F21}. */
    public static final int F21 = F20 + 1;
    /** The function key F22 (ADR-0465). Definition-file name {@code KEY_F22}. */
    public static final int F22 = F21 + 1;
    /** The function key F23 (ADR-0465). Definition-file name {@code KEY_F23}. */
    public static final int F23 = F22 + 1;
    /** The function key F24 (ADR-0465). Definition-file name {@code KEY_F24}. */
    public static final int F24 = F23 + 1;

    /** First code of the range, 0x0100. */
    static final int FIRST = A;
    /** Names of the constants in code order, without the definition-file prefix {@code KEY_}. */
    static final String[] NAMES =
    {
        "A", "B", "C", "D", "E", "F", "G", "H", "I", "J", "K", "L", "M", "N", "O", "P", "Q", "R", "S", "T", "U", "V",
        "W", "X", "Y", "Z", "DIGIT_0", "DIGIT_1", "DIGIT_2", "DIGIT_3", "DIGIT_4", "DIGIT_5", "DIGIT_6", "DIGIT_7",
        "DIGIT_8", "DIGIT_9", "F1", "F2", "F3", "F4", "F5", "F6", "F7", "F8", "F9", "F10", "F11", "F12", "UP", "DOWN",
        "LEFT", "RIGHT", "SPACE", "ENTER", "ESCAPE", "TAB", "BACKSPACE", "INSERT", "DELETE", "HOME", "END", "PAGE_UP",
        "PAGE_DOWN", "SHIFT_LEFT", "SHIFT_RIGHT", "CONTROL_LEFT", "CONTROL_RIGHT", "ALT_LEFT", "ALT_RIGHT", "BACK",
        "MINUS", "EQUAL", "NUMPAD_ADD", "NUMPAD_SUBTRACT", "NUMPAD_0", "NUMPAD_1", "NUMPAD_2", "NUMPAD_3", "NUMPAD_4",
        "NUMPAD_5", "NUMPAD_6", "NUMPAD_7", "NUMPAD_8", "NUMPAD_9", "NUMPAD_DECIMAL", "NUMPAD_DIVIDE",
        "NUMPAD_MULTIPLY", "NUMPAD_ENTER", "COMMA", "PERIOD", "SLASH", "SEMICOLON", "APOSTROPHE", "BRACKET_LEFT",
        "BRACKET_RIGHT", "BACKSLASH", "GRAVE", "CAPS_LOCK", "PRINT_SCREEN", "PAUSE", "MENU", "SUPER_LEFT",
        "SUPER_RIGHT", "F13", "F14", "F15", "F16", "F17", "F18", "F19", "F20", "F21", "F22", "F23", "F24"
    };

    /**
     * Private constructor.
     */
    private Key()
    {
        throw new UnsupportedOperationException();
    }
}
