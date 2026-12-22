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
package com.b3dgs.lionengine.showcase.bog.app;

import com.b3dgs.lionengine.input.TypedText;

/**
 * A line typed with the typed text stream (ADR-0205, ADR-0288): the name of the player, the address of a host, a line
 * of the chat. Each character typed is taken in capitals and kept when the line allows it and has room; the erase key
 * removes the last one. The line is opened, then confirmed or dropped by its owner (the menu, the lobby, the match).
 */
final class Typist
{
    /** The characters of an address: an IPv4 or IPv6 literal and a port. */
    static final String ADDRESS = "0123456789.:[]ABCDEF";

    /** The line. */
    private final StringBuilder line = new StringBuilder();
    /** The characters allowed. */
    private String allowed = "";
    /** The most characters of the line. */
    private int length;
    /** {@code true} while the line is open. */
    private boolean open;

    /**
     * Creates a typist, closed.
     */
    Typist()
    {
        super();
    }

    /**
     * Opens a line.
     *
     * @param initial The text it starts with.
     * @param characters The characters allowed.
     * @param most The most characters.
     */
    void open(String initial, String characters, int most)
    {
        allowed = characters;
        length = most;
        line.setLength(0);
        for (int i = 0; i < initial.length() && line.length() < most; i++)
        {
            accept(initial.charAt(i));
        }
        open = true;
    }

    /**
     * Takes the characters typed at the step, then the erase key.
     *
     * @param typed The characters typed.
     * @param erase {@code true} if the erase key was pressed.
     */
    void type(TypedText typed, boolean erase)
    {
        if (open)
        {
            for (int i = 0; i < typed.getCount(); i++)
            {
                accept(typed.get(i));
            }
            if (erase)
            {
                line.setLength(Math.max(0, line.length() - 1));
            }
        }
    }

    /**
     * Keeps a character, in capitals, if the line allows it and has room.
     *
     * @param codePoint The character.
     */
    private void accept(int codePoint)
    {
        final int upper = Character.toUpperCase(codePoint);
        if (line.length() < length && upper < Character.MIN_SUPPLEMENTARY_CODE_POINT && allowed.indexOf(upper) >= 0)
        {
            line.append((char) upper);
        }
    }

    /**
     * Closes the line.
     */
    void close()
    {
        open = false;
    }

    /**
     * Tells whether the line is open.
     *
     * @return {@code true} while open.
     */
    boolean isOpen()
    {
        return open;
    }

    /**
     * Returns the line.
     *
     * @return The text typed, without the spaces at its ends.
     */
    String getText()
    {
        return line.toString().trim();
    }

    /**
     * Returns the line as shown while open.
     *
     * @return The text typed.
     */
    CharSequence getLine()
    {
        return line;
    }
}
