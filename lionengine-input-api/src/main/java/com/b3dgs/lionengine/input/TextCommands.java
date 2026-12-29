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
 * The commands of a text asked with a letter: control or a system key, without alt since both of them type characters
 * on many layouts, and the key that types {@code A}, {@code C}, {@code X} or {@code V} (REQ-IN-021, ADR-0593).
 * Platform thread.
 */
final class TextCommands
{
    /** Layout of the keyboard and clipboard of the system, {@code null} if the device knows neither. */
    private TextSource source;

    /**
     * Creates the commands without a source.
     */
    TextCommands()
    {
        super();
    }

    /**
     * Sets where the layout and the clipboard are read.
     *
     * @param source The source.
     */
    void setSource(TextSource source)
    {
        this.source = source;
    }

    /**
     * Tells the command a key just pressed asks.
     *
     * @param code The input code of a button.
     * @param held Whether each code is held, by code.
     * @return The command, {@code null} if none.
     */
    TextEdit get(int code, boolean[] held)
    {
        TextEdit command = null;
        if (isAsked(held))
        {
            command = switch (TextKeys.getLetter(code, getKeyCharacter(code)))
            {
                case Key.A -> TextEdit.SELECT_ALL;
                case Key.C -> TextEdit.COPY;
                case Key.X -> TextEdit.CUT;
                case Key.V -> TextEdit.PASTE;
                default -> null;
            };
        }
        return command;
    }

    /**
     * Tells whether the keys held ask a command with a letter.
     *
     * @param held Whether each code is held, by code.
     * @return {@code true} if so.
     */
    private static boolean isAsked(boolean[] held)
    {
        final boolean control = held[Key.CONTROL_LEFT] || held[Key.CONTROL_RIGHT];
        final boolean system = held[Key.SUPER_LEFT] || held[Key.SUPER_RIGHT];
        return (control || system) && !held[Key.ALT_LEFT] && !held[Key.ALT_RIGHT];
    }

    /**
     * Returns the text to paste.
     *
     * @return The text, empty if there is none.
     */
    String getPasted()
    {
        final String text = source == null ? null : source.getClipboardText();
        return text == null ? "" : text;
    }

    /**
     * Returns what a key types.
     *
     * @param code The input code of the key.
     * @return The character, {@code null} if not known.
     */
    private String getKeyCharacter(int code)
    {
        return source == null || !InputCodes.isKey(code) ? null : source.getKeyCharacter(code);
    }
}
