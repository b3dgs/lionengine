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
 * The last lines a font laid out, so that a text drawn at each frame is laid out once.
 */
final class LineCache
{
    /** Most lines kept. */
    private static final int SIZE = 16;

    /** The font. */
    private final BitmapFont font;
    /** The lines, {@code null} for those not used yet. */
    private final GlyphLine[] lines = new GlyphLine[SIZE];
    /** The line replaced by the next new text. */
    private int next;

    /**
     * Creates an empty cache.
     *
     * @param font The font.
     */
    LineCache(BitmapFont font)
    {
        super();

        this.font = font;
    }

    /**
     * Returns the line of a text.
     *
     * @param text The text.
     * @param direction Its direction.
     * @return The line, valid until the next call.
     */
    GlyphLine get(CharSequence text, TextDirection direction)
    {
        GlyphLine found = null;
        for (int i = 0; i < SIZE && found == null; i++)
        {
            if (lines[i] != null && lines[i].isSame(font, text, direction))
            {
                found = lines[i];
            }
        }
        if (found == null)
        {
            if (lines[next] == null)
            {
                lines[next] = new GlyphLine();
            }
            found = lines[next];
            found.layout(font, text, direction);
            next = (next + 1) % SIZE;
        }
        return found;
    }
}
