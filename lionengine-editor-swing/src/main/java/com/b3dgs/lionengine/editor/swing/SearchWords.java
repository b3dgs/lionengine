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
package com.b3dgs.lionengine.editor.swing;

import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The words of a search field: a text is found when it holds every one, whatever the case.
 */
final class SearchWords
{
    /** What stands between two words. */
    private static final Pattern SPACES = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

    /** The words, in lower case. */
    private String[] words = {};

    /**
     * Creates the words of an empty field.
     */
    SearchWords()
    {
        super();
    }

    /**
     * Sets the text searched.
     *
     * @param text The words, separated by spaces.
     * @return {@code true} if the words changed.
     */
    boolean setText(String text)
    {
        final String stripped = text.strip().toLowerCase(Locale.ROOT);
        final String[] searched = stripped.isEmpty() ? new String[0] : SPACES.split(stripped);
        final boolean changed = !Arrays.equals(words, searched);
        words = searched;
        return changed;
    }

    /**
     * Tells whether a word is searched.
     *
     * @return {@code true} if a word is searched.
     */
    boolean isSearching()
    {
        return words.length > 0;
    }

    /**
     * Tells whether a text holds every word searched.
     *
     * @param text The text.
     * @return {@code true} if it holds them, always when no word is searched.
     */
    boolean matches(String text)
    {
        final String lower = text.toLowerCase(Locale.ROOT);
        boolean matches = true;
        for (final String word : words)
        {
            matches = matches && lower.contains(word);
        }
        return matches;
    }
}
