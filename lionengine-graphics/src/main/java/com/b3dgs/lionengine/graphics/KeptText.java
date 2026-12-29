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
package com.b3dgs.lionengine.graphics;

import com.b3dgs.lionengine.text.TextDirection;

/**
 * The text a {@link TextLayout} laid out last, with how it was asked for, to tell whether the next one is the same. It
 * allocates only for a text longer than those before.
 */
final class KeptText
{
    /** Characters of the first text kept without a new array. */
    private static final int CAPACITY = 256;

    /** The characters. */
    private char[] characters = new char[CAPACITY];
    /** The number of characters, {@code 0} without text. */
    private int length;
    /** The first index laid out. */
    private int start;
    /** The widest line. */
    private int limit;
    /** The most lines. */
    private int lines;
    /** The direction. */
    private TextDirection direction = TextDirection.AUTO;

    /**
     * Creates the memory of no text.
     */
    KeptText()
    {
        // Nothing to do
    }

    /**
     * Tells whether a text is the one kept, asked for in the same way.
     *
     * @param text The text.
     * @param first The first index laid out.
     * @param width The widest line.
     * @param count The most lines.
     * @param way The direction.
     * @return {@code true} if it is, {@code false} without text kept.
     */
    boolean isSame(CharSequence text, int first, int width, int count, TextDirection way)
    {
        boolean same = length > 0 && length == text.length() && start == first && isAsked(width, count, way);
        for (int i = 0; i < length && same; i++)
        {
            same = characters[i] == text.charAt(i);
        }
        return same;
    }

    /**
     * Tells whether the box is the one of the text kept.
     *
     * @param width The widest line.
     * @param count The most lines.
     * @param way The direction.
     * @return {@code true} if it is.
     */
    private boolean isAsked(int width, int count, TextDirection way)
    {
        return limit == width && lines == count && direction == way;
    }

    /**
     * Keeps a text.
     *
     * @param text The text, empty for none.
     * @param first The first index laid out.
     * @param width The widest line.
     * @param count The most lines.
     * @param way The direction.
     */
    void keep(CharSequence text, int first, int width, int count, TextDirection way)
    {
        length = text.length();
        if (length > characters.length)
        {
            characters = new char[length];
        }
        for (int i = 0; i < length; i++)
        {
            characters[i] = text.charAt(i);
        }
        start = first;
        limit = width;
        lines = count;
        direction = way;
    }
}
