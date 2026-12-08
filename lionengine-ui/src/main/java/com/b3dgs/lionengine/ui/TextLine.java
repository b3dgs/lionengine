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
package com.b3dgs.lionengine.ui;

/**
 * A view of one line of a text, the characters from a start to an end, reused for each line of a tooltip so that a
 * text of several lines is measured and drawn without allocation (REQ-UI-007, ADR-0276).
 */
final class TextLine implements CharSequence
{
    /** Text of a view not set. */
    private static final String EMPTY = "";

    /** The text viewed. */
    private CharSequence text = EMPTY;
    /** The index of the first character of the line in the text. */
    private int start;
    /** The index after the last character of the line in the text. */
    private int end;

    /**
     * Creates an empty view.
     */
    TextLine()
    {
        super();
    }

    /**
     * Sets the line viewed.
     *
     * @param text The text, read and never copied.
     * @param first The index of the first character of the line in the text.
     * @param after The index after the last character of the line in the text, at least {@code first}.
     */
    void set(CharSequence text, int first, int after)
    {
        this.text = text;
        start = first;
        end = after;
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
