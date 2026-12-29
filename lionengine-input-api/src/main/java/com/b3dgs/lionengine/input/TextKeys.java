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
 * The keys that edit a text, with their modifiers (REQ-IN-021, ADR-0593). The conventions of every system are read at
 * once, since each system keeps to itself the combinations of the others: control or alt with an arrow moves by a word,
 * a system key with an arrow goes to an end, control or a system key with a letter is a command.
 */
final class TextKeys
{
    /** Command keys and the shortcut letter of each. */
    private static final int[] LETTERS =
    {
        Key.A, Key.C, Key.V, Key.X
    };

    /**
     * Tells what a key does to a text.
     *
     * @param code The input code pressed or repeated.
     * @param word {@code true} if a key that moves by a word is held.
     * @param line {@code true} if a system key is held.
     * @return The edit, {@code null} if the key does nothing to a text by itself.
     */
    static TextEdit get(int code, boolean word, boolean line)
    {
        return switch (code)
        {
            case Key.LEFT -> move(line, word, TextEdit.START, TextEdit.WORD_LEFT, TextEdit.LEFT);
            case Key.RIGHT -> move(line, word, TextEdit.END, TextEdit.WORD_RIGHT, TextEdit.RIGHT);
            case Key.HOME -> TextEdit.START;
            case Key.END -> TextEdit.END;
            case Key.DELETE -> TextEdit.DELETE;
            case Key.ENTER, Key.NUMPAD_ENTER -> TextEdit.ACCEPT;
            case Key.ESCAPE, Key.BACK -> TextEdit.CANCEL;
            default -> null;
        };
    }

    /**
     * Tells whether the repeats of a held key edit the text again.
     *
     * @param code The input code.
     * @return {@code true} for the arrows to the sides and the delete key.
     */
    static boolean isRepeated(int code)
    {
        return code == Key.LEFT || code == Key.RIGHT || code == Key.DELETE;
    }

    /**
     * Finds the letter of a command typed by a key.
     *
     * @param code The input code pressed.
     * @param character What the key types under the layout of the player, {@code null} if not known: the code is then
     *            taken as the letter.
     * @return The code named after the letter: {@link Key#A}, {@link Key#C}, {@link Key#V}, {@link Key#X}, or
     *         {@link InputState#NO_CODE} for another key.
     */
    static int getLetter(int code, String character)
    {
        int letter = InputState.NO_CODE;
        for (int i = 0; i < LETTERS.length; i++)
        {
            final boolean typed = character == null ? code == LETTERS[i]
                                                    : InputCodes.getShortName(LETTERS[i]).equalsIgnoreCase(character);
            if (typed)
            {
                letter = LETTERS[i];
            }
        }
        return letter;
    }

    /**
     * Chooses the move of an arrow.
     *
     * @param line {@code true} to go to the end of the text.
     * @param word {@code true} to go over a word.
     * @param toEnd The move to the end.
     * @param overWord The move over a word.
     * @param single The move of one character.
     * @return The move.
     */
    private static TextEdit move(boolean line, boolean word, TextEdit toEnd, TextEdit overWord, TextEdit single)
    {
        final TextEdit narrow = word ? overWord : single;
        return line ? toEnd : narrow;
    }

    /**
     * Private constructor.
     */
    private TextKeys()
    {
        throw new UnsupportedOperationException();
    }
}
