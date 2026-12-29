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

/**
 * What the shaping of the scripts needs from a font: the glyphs of the characters, their advances, their kinds and the
 * tables of the rules.
 */
final class ShapeFont
{
    /** The font. */
    private final TrueTypeFont font;
    /** The kinds of the glyphs. */
    private final GlyphClasses classes;

    /**
     * Creates a font.
     *
     * @param font The font.
     */
    ShapeFont(TrueTypeFont font)
    {
        super();

        this.font = font;
        classes = new GlyphClasses(font.findTable("GDEF"));
    }

    /**
     * Returns the font.
     *
     * @return The font.
     */
    TrueTypeFont getFont()
    {
        return font;
    }

    /**
     * Returns the kinds of the glyphs.
     *
     * @return The kinds.
     */
    GlyphClasses getClasses()
    {
        return classes;
    }

    /**
     * Tells whether the font has a character.
     *
     * @param code The character.
     * @return {@code true} if it does.
     */
    boolean has(int code)
    {
        return font.getGlyph((char) code) != CharacterMap.MISSING;
    }

    /**
     * Gives each character its glyph.
     *
     * @param buffer The characters.
     */
    void setGlyphs(ShapeBuffer buffer)
    {
        for (int i = 0; i < buffer.getLength(); i++)
        {
            final int code = buffer.get(i, ShapeBuffer.CODE);
            final int glyph = font.getGlyph((char) code);
            buffer.set(i, ShapeBuffer.GLYPH, glyph);
            if (classes.isKnown())
            {
                buffer.set(i, ShapeBuffer.KIND, classes.getKind(glyph));
                buffer.set(i, ShapeBuffer.GROUP, classes.getGroup(glyph));
            }
            else
            {
                final boolean mark = Character.getType((char) code) == Character.NON_SPACING_MARK;
                buffer.set(i, ShapeBuffer.KIND, mark ? GlyphClasses.MARK : GlyphClasses.BASE);
            }
        }
    }
}
