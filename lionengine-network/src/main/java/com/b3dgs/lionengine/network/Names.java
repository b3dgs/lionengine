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
package com.b3dgs.lionengine.network;

import java.util.Locale;

import com.b3dgs.lionengine.RegistryIds;

/**
 * Rules of the names, ids and properties of the sessions (REQ-NET-005, REQ-NET-008, ADR-0032 section 1, ADR-0039
 * sections 4 and 6, ADR-0103, ADR-0108).
 *
 * <ul>
 * <li>A player name, and a server name, is 1 to {@value #MAX_LENGTH} UTF-16 code units after {@link String#trim()},
 * without control character ({@link Character#isISOControl(char)}) nor unpaired surrogate, which UTF-8 cannot carry
 * (ADR-0466); two player names are the same when their lower-case forms with {@link Locale#ROOT} are equal.</li>
 * <li>A game id is a registry id ({@link RegistryIds}).</li>
 * <li>A property key matches {@code [a-z][a-z0-9_-]*} with at most {@value PlayerInfo#MAX_KEY_LENGTH} characters; a
 * property value has at most {@value PlayerInfo#MAX_VALUE_LENGTH} UTF-16 code units and no unpaired surrogate.</li>
 * </ul>
 */
final class Names
{
    /** Longest name after trimming, in UTF-16 code units. */
    static final int MAX_LENGTH = 24;

    /**
     * Returns a name trimmed if it is valid.
     *
     * @param name The name as given (may be {@code null}).
     * @return The trimmed name, or {@code null} if invalid.
     */
    static String validName(String name)
    {
        String valid = null;
        if (name != null)
        {
            final String trimmed = name.trim();
            final boolean sized = !trimmed.isEmpty() && trimmed.length() <= MAX_LENGTH;
            if (sized && !hasControl(trimmed) && NetWriter.utf8Bytes(trimmed) >= 0L)
            {
                valid = trimmed;
            }
        }
        return valid;
    }

    /**
     * Returns the form of a name compared for uniqueness.
     *
     * @param name The valid name.
     * @return Its lower-case form with {@link Locale#ROOT}.
     */
    static String key(String name)
    {
        return name.toLowerCase(Locale.ROOT);
    }

    /**
     * Checks a property key.
     *
     * @param key The key (may be {@code null}).
     * @return {@code true} if it matches {@code [a-z][a-z0-9_-]*} with at most {@value PlayerInfo#MAX_KEY_LENGTH}
     *         characters.
     */
    static boolean isPropertyKey(String key)
    {
        return key != null && key.length() <= PlayerInfo.MAX_KEY_LENGTH && RegistryIds.isValidName(key);
    }

    /**
     * Checks a property value.
     *
     * @param value The value (may be {@code null}).
     * @return {@code true} if it has at most {@value PlayerInfo#MAX_VALUE_LENGTH} UTF-16 code units and no unpaired
     *         surrogate.
     */
    static boolean isPropertyValue(String value)
    {
        return value != null && value.length() <= PlayerInfo.MAX_VALUE_LENGTH && NetWriter.utf8Bytes(value) >= 0L;
    }

    /**
     * Checks for a control character.
     *
     * @param value The text.
     * @return {@code true} if it holds a control character.
     */
    static boolean hasControl(String value)
    {
        boolean control = false;
        for (int i = 0; !control && i < value.length(); i++)
        {
            control = Character.isISOControl(value.charAt(i));
        }
        return control;
    }

    /**
     * Private constructor.
     */
    private Names()
    {
        throw new UnsupportedOperationException();
    }
}
