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
 * Chooses and places the glyphs of the scripts whose letters change with their neighbours, such as Arabic, or carry
 * marks, such as Hebrew and Hindi (REQ-TEXT-007, ADR-0607).
 *
 * <p>
 * A {@link BitmapFont} has one when it was built with it ({@link BitmapFontBuilder#shaper(TextShaper)}); the fonts of
 * {@link com.b3dgs.lionengine.graphics.truetype.TrueTypeLoader} have theirs. The characters it does not take are drawn
 * by the font, one glyph each. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public interface TextShaper
{
    /**
     * Tells whether this shaper draws a character.
     *
     * @param character The character.
     * @return {@code true} if it does, always the same answer for a character.
     * @since 11.0.0
     */
    boolean isShaped(char character);

    /**
     * Adds the glyphs of a part of a text, from left to right. Every character of the part is one this shaper draws.
     *
     * @param text The text.
     * @param start The first index of the part.
     * @param end The index after its last character.
     * @param rightToLeft {@code true} if the first character is at the right.
     * @param run The run the glyphs are added to; the index of a glyph is the one in the text, never lower than the one
     *            of the glyph before it in the order of reading.
     * @since 11.0.0
     */
    void shape(CharSequence text, int start, int end, boolean rightToLeft, GlyphRun run);
}
