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
package com.b3dgs.lionengine.text;

import com.b3dgs.lionengine.Checks;

/**
 * Direction of a paragraph of text: the side its lines start from, and the order of its parts.
 *
 * @since 11.0.0
 */
public enum TextDirection
{
    /** The direction of the first letter of the paragraph, left to right without letter. */
    AUTO,
    /** From left to right, as Latin, Greek, Cyrillic, Devanagari. */
    LEFT_TO_RIGHT,
    /** From right to left, as Arabic and Hebrew. */
    RIGHT_TO_LEFT;

    /**
     * Returns the direction of a text: the one of its first letter.
     *
     * @param text The text, not {@code null}.
     * @return {@link #RIGHT_TO_LEFT} if its first letter is read from right to left, else {@link #LEFT_TO_RIGHT}.
     * @throws IllegalArgumentException If {@code text} is {@code null}.
     * @since 11.0.0
     */
    public static TextDirection of(CharSequence text)
    {
        Checks.notNull(text, "Text");
        return BidiLevels.isRightToLeft(text, 0, text.length()) ? RIGHT_TO_LEFT : LEFT_TO_RIGHT;
    }
}
