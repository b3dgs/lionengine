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
package com.b3dgs.lionengine.multiplayer;

/**
 * The rule of a registry id, {@code namespace:name}, each part matching {@code [a-z][a-z0-9_-]*} (ADR-0032), for the
 * ids of the replicated trait and object types (ADR-0113).
 */
final class RegistryIds
{
    /** Separator between the namespace and the name. */
    private static final char SEPARATOR = ':';

    /**
     * Tells whether an id has the {@code namespace:name} form.
     *
     * @param id The id (may be {@code null}).
     * @return {@code true} if {@code namespace:name}, each part matching {@code [a-z][a-z0-9_-]*}.
     */
    static boolean isValid(String id)
    {
        boolean valid = id != null;
        if (valid)
        {
            final int separator = id.indexOf(SEPARATOR);
            valid = separator > 0 && isPart(id, 0, separator) && isPart(id, separator + 1, id.length());
        }
        return valid;
    }

    /**
     * Tells whether a range of an id is a part: a lower-case letter, then lower-case letters, digits, {@code _} or
     * {@code -}.
     *
     * @param id The id.
     * @param start The first index.
     * @param end The index after the last.
     * @return {@code true} if a valid part.
     */
    private static boolean isPart(String id, int start, int end)
    {
        boolean valid = start < end && isLetter(id.charAt(start));
        for (int i = start + 1; valid && i < end; i++)
        {
            final char c = id.charAt(i);
            valid = isLetter(c) || isDigit(c) || c == '_' || c == '-';
        }
        return valid;
    }

    /**
     * Tells whether a character is a lower-case ASCII letter.
     *
     * @param c The character.
     * @return {@code true} if in {@code [a-z]}.
     */
    private static boolean isLetter(char c)
    {
        return c >= 'a' && c <= 'z';
    }

    /**
     * Tells whether a character is an ASCII digit.
     *
     * @param c The character.
     * @return {@code true} if in {@code [0-9]}.
     */
    private static boolean isDigit(char c)
    {
        return c >= '0' && c <= '9';
    }

    /**
     * Private constructor.
     */
    private RegistryIds()
    {
        throw new UnsupportedOperationException();
    }
}
