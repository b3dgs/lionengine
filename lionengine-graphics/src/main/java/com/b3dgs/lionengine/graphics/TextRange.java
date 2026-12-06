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

/**
 * A window over a part of a text, read in place: a {@link TextBox} draws each of its lines through it with
 * {@link BitmapFont#draw(com.b3dgs.lionengine.render.CommandBuffer, CharSequence, double, double, TextAlign, int, int)}
 * without copying the text. Created once per box and reused, so drawing allocates nothing.
 */
final class TextRange implements CharSequence
{
    /** Text of no character. */
    private static final String EMPTY = "";

    /** The text, read, not copied. */
    private CharSequence text = EMPTY;
    /** The first index of the part in the text (included). */
    private int start;
    /** The last index of the part in the text (excluded). */
    private int end;

    /**
     * Creates an empty window.
     */
    TextRange()
    {
        super();
    }

    /**
     * Places the window over a part of a text.
     *
     * @param text The text.
     * @param start The first index of the part (included), from {@code 0} to {@code end}.
     * @param end The last index of the part (excluded), at most the length of the text.
     */
    void set(CharSequence text, int start, int end)
    {
        this.text = text;
        this.start = start;
        this.end = end;
    }

    /**
     * Empties the window, so that it keeps no reference to the text.
     */
    void clear()
    {
        set(EMPTY, 0, 0);
    }

    @Override
    public int length()
    {
        return end - start;
    }

    @Override
    public char charAt(int index)
    {
        return text.charAt(start + index);
    }

    @Override
    public CharSequence subSequence(int from, int to)
    {
        return text.subSequence(start + from, start + to);
    }

    @Override
    public String toString()
    {
        return text.subSequence(start, end).toString();
    }
}
