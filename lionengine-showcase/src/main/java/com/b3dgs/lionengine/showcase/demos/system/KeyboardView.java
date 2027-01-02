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
package com.b3dgs.lionengine.showcase.demos.system;

import java.util.Locale;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.demos.DemoKit;

/**
 * The keyboard of the demo of the devices: a key has the place it has on most keyboards, and the character that it
 * prints on the one of the player where the platform knows it.
 *
 * @since 11.0.0
 */
final class KeyboardView
{
    /** The codes of the keys, by row. */
    static final int[][] CODES =
    {
        {
            Key.GRAVE, Key.DIGIT_1, Key.DIGIT_2, Key.DIGIT_3, Key.DIGIT_4, Key.DIGIT_5, Key.DIGIT_6, Key.DIGIT_7,
            Key.DIGIT_8, Key.DIGIT_9, Key.DIGIT_0, Key.MINUS, Key.EQUAL, Key.BACKSPACE
        },
        {
            Key.TAB, Key.Q, Key.W, Key.E, Key.R, Key.T, Key.Y, Key.U, Key.I, Key.O, Key.P, Key.BRACKET_LEFT,
            Key.BRACKET_RIGHT, Key.BACKSLASH
        },
        {
            Key.CAPS_LOCK, Key.A, Key.S, Key.D, Key.F, Key.G, Key.H, Key.J, Key.K, Key.L, Key.SEMICOLON,
            Key.APOSTROPHE, Key.ENTER
        },
        {
            Key.SHIFT_LEFT, Key.Z, Key.X, Key.C, Key.V, Key.B, Key.N, Key.M, Key.COMMA, Key.PERIOD, Key.SLASH,
            Key.SHIFT_RIGHT
        },
        {
            Key.CONTROL_LEFT, Key.ALT_LEFT, Key.SPACE, Key.ALT_RIGHT, Key.LEFT, Key.UP, Key.DOWN, Key.RIGHT
        }
    };
    /** What is written on the keys, one line by row. */
    private static final String LABEL_LINES = """
        ` 1 2 3 4 5 6 7 8 9 0 - = BACK
        TAB Q W E R T Y U I O P [ ] \\
        CAPS A S D F G H J K L ; ' ENTER
        SHIFT Z X C V B N M , . / SHIFT
        CTRL ALT SPACE ALT < ^ V >
        """;
    /** The widths of the keys, by row, in quarters of a letter: the last one repeats to the end of the row. */
    private static final int[][] WIDTHS =
    {
        {
            4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 8
        },
        {
            6, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 6
        },
        {
            7, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 9
        },
        {
            9, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 11
        },
        {
            6, 6, 26, 6, 4, 4, 4, 4
        }
    };
    /** The left of the keyboard, in pixels. */
    private static final int LEFT = 20;
    /** The top of the keyboard, in pixels. */
    private static final int TOP = 62;
    /** The width of a quarter of a letter, in pixels. */
    private static final int QUARTER = 6;
    /** The height of a row, in pixels. */
    private static final int ROW = 26;
    /** The space between two keys, in pixels. */
    private static final int GAP = 2;
    /** The top of a label in its key, in pixels. */
    private static final int LABEL = 9;
    /** The color of a key. */
    private static final int UP = 0xFF2C3860;
    /** The color of a key down. */
    private static final int DOWN = 0xFFFFC83C;
    /** The color of a label. */
    private static final int TEXT = 0xFFC8D4F0;
    /** The color of the label of a key down. */
    private static final int DARK = 0xFF141A30;

    /** What the demo is given. */
    private final DemoKit kit;
    /** The actions of the keys, by row. */
    private final Action[][] actions = new Action[CODES.length][];
    /** The labels, by row. */
    private final String[][] labels = new String[CODES.length][];

    /**
     * Creates the keyboard.
     *
     * @param kit What the demo is given.
     * @param keys The actions of every key.
     */
    KeyboardView(DemoKit kit, KeyActions keys)
    {
        super();

        this.kit = kit;
        final String[] rows = LABEL_LINES.split("\n", -1);
        for (int row = 0; row < CODES.length; row++)
        {
            actions[row] = keys.getAll(CODES[row]);
            labels[row] = rows[row].split(" ", -1);
            for (int i = 0; i < labels[row].length; i++)
            {
                final String printed = kit.getControls().getKeyCharacter(CODES[row][i]);
                if (labels[row][i].length() == 1 && printed != null && isDrawn(printed.toUpperCase(Locale.ROOT)))
                {
                    labels[row][i] = printed.toUpperCase(Locale.ROOT);
                }
            }
        }
    }

    /**
     * Tells whether a label can replace the one of a letter.
     *
     * @param label The label.
     * @return {@code true} if it is one character of the font, not a space.
     */
    private static boolean isDrawn(String label)
    {
        return label.length() == 1 && !label.isBlank() && GameText.CHARACTERS.contains(label);
    }

    /**
     * Draws the keyboard.
     *
     * @param commands The commands of the frame.
     * @param state The state of the devices.
     */
    void render(CommandBuffer commands, InputState state)
    {
        final GameText text = kit.getGame().getText();
        for (int row = 0; row < CODES.length; row++)
        {
            int x = LEFT;
            final int y = TOP + row * ROW;
            for (int i = 0; i < CODES[row].length; i++)
            {
                final int width = WIDTHS[row][i] * QUARTER;
                final boolean down = state.isDown(actions[row][i]);
                kit.fill(commands, 1, down ? DOWN : UP, x, y, (double) width - GAP, (double) ROW - GAP);
                text.drawCentered(labels[row][i], x + (width - GAP) / 2.0, (double) y + LABEL, 1, down ? DARK : TEXT);
                x += width;
            }
        }
    }
}
