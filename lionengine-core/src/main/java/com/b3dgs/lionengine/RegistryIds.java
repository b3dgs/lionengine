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
package com.b3dgs.lionengine;

/**
 * The form of the ids of the engine and of its games (ADR-0032, ADR-0458, REQ-DEF-003): a registry id is
 * {@code namespace:name}, each part a name matching {@code [a-z][a-z0-9_-]*}, in ASCII.
 *
 * <p>
 * Every module that takes an id or a name of this form checks it here: a {@link Registry}, the scene ids and triggers
 * of a scene flow, the ids of a game. The checks allocate nothing; any thread may call them.
 * </p>
 *
 * @since 11.0.0
 */
public final class RegistryIds
{
    /** Separator between the namespace and the name. */
    private static final char SEPARATOR = ':';

    /**
     * Tells whether a text is a registry id: {@code namespace:name}, each part a name of
     * {@link #isValidName(String)}.
     *
     * @param id The text, may be {@code null}.
     * @return {@code true} if it is a registry id, {@code false} if not or {@code null}.
     */
    public static boolean isValid(String id)
    {
        boolean valid = id != null;
        if (valid)
        {
            final int separator = id.indexOf(SEPARATOR);
            valid = separator > 0 && isValidPart(id, 0, separator) && isValidPart(id, separator + 1, id.length());
        }
        return valid;
    }

    /**
     * Tells whether a text is a name, as each part of a registry id: an ASCII lower-case letter, then lower-case
     * letters, digits, {@code _} or {@code -} ({@code [a-z][a-z0-9_-]*}).
     *
     * @param name The text, may be {@code null}.
     * @return {@code true} if it is a name, {@code false} if not, empty or {@code null}.
     */
    public static boolean isValidName(String name)
    {
        return name != null && isValidPart(name, 0, name.length());
    }

    /**
     * Tells whether a part of a text matches {@code [a-z][a-z0-9_-]*}.
     *
     * @param text The text.
     * @param start The index of the first character of the part.
     * @param end The index after the last character of the part.
     * @return {@code true} if the part is a name.
     */
    private static boolean isValidPart(String text, int start, int end)
    {
        boolean valid = end > start && isLowerCase(text.charAt(start));
        for (int i = start + 1; valid && i < end; i++)
        {
            final char c = text.charAt(i);
            valid = isLowerCase(c) || JsonPath.isDigit(c) || c == '_' || c == '-';
        }
        return valid;
    }

    /**
     * Tells whether a character is an ASCII lower-case letter.
     *
     * @param c The character.
     * @return {@code true} for {@code a-z}.
     */
    private static boolean isLowerCase(char c)
    {
        return c >= 'a' && c <= 'z';
    }

    /**
     * Private constructor.
     */
    private RegistryIds()
    {
        throw new UnsupportedOperationException();
    }
}
