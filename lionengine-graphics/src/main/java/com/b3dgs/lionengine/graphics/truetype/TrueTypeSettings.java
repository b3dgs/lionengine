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
package com.b3dgs.lionengine.graphics.truetype;

import com.b3dgs.lionengine.Checks;

/**
 * What a {@link TrueTypeLoader} draws of a font file: the size, the characters and the kind of edges (REQ-TEXT-005,
 * ADR-0606).
 *
 * @param size The size of the font, in pixels per em, from {@code 1} to {@link #MAX_SIZE}: about the distance between
 *            the lines of a plain text.
 * @param characters The characters drawn (never {@code null}). A character may come several times, and a control
 *            character is skipped, so that a game may give all its texts one after the other. The space is always
 *            added. Characters outside the Basic Multilingual Plane (two surrogates) are refused.
 * @param smooth {@code true} for smooth edges (a pixel partly covered is partly transparent), {@code false} for hard
 *            edges (a pixel is drawn when at least half of it is covered).
 * @since 11.0.0
 */
public record TrueTypeSettings(int size, String characters, boolean smooth)
{
    /** Largest size, in pixels per em. */
    public static final int MAX_SIZE = 512;
    /** The 95 printable ASCII characters. */
    public static final String ASCII = range(' ', '~');
    /**
     * The characters of the languages of Europe written in Latin letters: ASCII, Latin-1, Latin Extended-A, the dashes,
     * the quotation marks, the ellipsis and the euro sign.
     */
    public static final String LATIN = ASCII
                                       + range((char) 0x00A0, (char) 0x017F)
                                       + range((char) 0x2013, (char) 0x2014)
                                       + range((char) 0x2018, (char) 0x201A)
                                       + range((char) 0x201C, (char) 0x201E)
                                       + (char) 0x2026
                                       + (char) 0x20AC;

    /**
     * Returns the characters of a range, to complete the characters of a font: Greek, Cyrillic, the kana.
     *
     * @param first The first character.
     * @param last The last character, included.
     * @return The characters, in order.
     * @throws IllegalArgumentException If the last character is before the first one.
     */
    public static String range(char first, char last)
    {
        if (last < first)
        {
            throw new IllegalArgumentException("Range ends before it starts: " + (int) first + " to " + (int) last);
        }
        final StringBuilder builder = new StringBuilder(last - first + 1);
        for (int character = first; character <= last; character++)
        {
            builder.append((char) character);
        }
        return builder.toString();
    }

    /**
     * Creates settings.
     *
     * @param size The size of the font, in pixels per em, from {@code 1} to {@link #MAX_SIZE}.
     * @param characters The characters drawn (never {@code null}).
     * @param smooth {@code true} for smooth edges, {@code false} for hard edges.
     * @throws IllegalArgumentException If the size is out of range, or the characters are {@code null} or hold a
     *             surrogate.
     */
    public TrueTypeSettings
    {
        if (size < 1 || size > MAX_SIZE)
        {
            throw new IllegalArgumentException("Size must be 1 to " + MAX_SIZE + ", not " + size);
        }
        Checks.notNull(characters, "Characters");
        for (int i = 0; i < characters.length(); i++)
        {
            if (Character.isSurrogate(characters.charAt(i)))
            {
                throw new IllegalArgumentException("Character outside the Basic Multilingual Plane at index " + i);
            }
        }
    }

    /**
     * Creates settings with smooth edges.
     *
     * @param size The size of the font, in pixels per em, from {@code 1} to {@link #MAX_SIZE}.
     * @param characters The characters drawn (never {@code null}).
     * @throws IllegalArgumentException If the size is out of range, or the characters are {@code null} or hold a
     *             surrogate.
     */
    public TrueTypeSettings(int size, String characters)
    {
        this(size, characters, true);
    }
}
