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
 * The tooltip text of a widget as the lines of a {@link TooltipBox}: split at each line break, all in one color, read
 * without copy nor allocation (REQ-UI-007, ADR-0276, ADR-0477).
 */
final class WidgetTooltip implements TooltipLines
{
    /** Character that breaks a line. */
    private static final char LINE_BREAK = '\n';

    /** The view of the last line read. */
    private final TextLine line = new TextLine();
    /** The text. */
    private CharSequence text = "";
    /** The color of the lines. */
    private int color;

    /**
     * Creates the lines of an empty text.
     */
    WidgetTooltip()
    {
        super();
    }

    /**
     * Sets the text and its color.
     *
     * @param source The text, read at each call and never copied.
     * @param argb The color of the lines, packed {@code 0xAARRGGBB}.
     */
    void set(CharSequence source, int argb)
    {
        text = source;
        color = argb;
    }

    /**
     * Returns the end of the line that starts at an index.
     *
     * @param start The index of the first character of the line.
     * @return The index of the next line break, the length of the text if there is none.
     */
    private int endOf(int start)
    {
        final int length = text.length();
        int end = start;
        while (end < length && text.charAt(end) != LINE_BREAK)
        {
            end++;
        }
        return end;
    }

    @Override
    public int size()
    {
        final int length = text.length();
        int count = 1;
        for (int i = 0; i < length; i++)
        {
            if (text.charAt(i) == LINE_BREAK)
            {
                count++;
            }
        }
        return count;
    }

    @Override
    public CharSequence getText(int index)
    {
        int start = 0;
        for (int i = 0; i < index; i++)
        {
            start = endOf(start) + 1;
        }
        line.set(text, start, endOf(start));
        return line;
    }

    @Override
    public int getColor(int index)
    {
        return color;
    }
}
