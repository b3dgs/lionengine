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

/**
 * A text written again only when its value changes, in a builder kept, so that a step allocates nothing while the value
 * holds still.
 */
final class LiveText
{
    /** The text. */
    private final StringBuilder text = new StringBuilder();
    /** The key of the text written. */
    private String writtenKey = "";
    /** The value written, {@code -1} before the first one. */
    private long written = -1L;

    /**
     * Creates the text, empty.
     */
    LiveText()
    {
        super();
    }

    /**
     * Takes a value: the text is cleared when it is not the one written, to be written again.
     *
     * @param value The value, from {@code 0}.
     * @return {@code true} if the text is to be written.
     */
    boolean change(long value)
    {
        return change("", value);
    }

    /**
     * Takes a value shown by a text of the game: the text is cleared when the text or the value is not the one written,
     * to be written again.
     *
     * @param key The key of the text of the game.
     * @param value The value, from {@code 0}.
     * @return {@code true} if the text is to be written.
     */
    boolean change(String key, long value)
    {
        final boolean changed = value != written || !key.equals(writtenKey);
        if (changed)
        {
            writtenKey = key;
            written = value;
            text.setLength(0);
        }
        return changed;
    }

    /**
     * Returns the text.
     *
     * @return The text, to write when it changes.
     */
    StringBuilder getText()
    {
        return text;
    }
}
