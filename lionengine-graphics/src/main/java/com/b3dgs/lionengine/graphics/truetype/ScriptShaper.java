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

import java.util.BitSet;

/**
 * Shapes the text of one script: the order of its characters, then the features of the font in the order the script
 * needs, then the places of the glyphs.
 */
abstract class ScriptShaper
{
    /** The features every glyph takes. */
    static final int ALL = 1;

    /** The font. */
    private final ShapeFont font;
    /** The substitutions of the font, {@code null} if it has none. */
    private final ShapeTable substitutions;
    /** The features of the substitutions. */
    private final ShapePlan plan;
    /** The places of the glyphs. */
    private final GlyphPlacer placer;

    /**
     * Creates a shaper.
     *
     * @param font The font.
     * @param overMarks {@code true} if a mark takes no room whatever the font says.
     * @param tags The tags of the script, the preferred one first.
     */
    ScriptShaper(ShapeFont font, boolean overMarks, String... tags)
    {
        super();

        this.font = font;
        final FontData data = font.getFont().findTable("GSUB");
        substitutions = data == null ? null : new ShapeTable(data, GlyphSubstitution.KINDS, tags);
        final ShapeEngine engine = substitutions == null ? null
                                                         : new GlyphSubstitution(substitutions, font.getClasses());
        plan = new ShapePlan(substitutions, engine);
        placer = new GlyphPlacer(font, overMarks, tags);
    }

    /**
     * Puts the characters in the order of the script, and gives them their glyphs and their features.
     *
     * @param buffer The characters.
     */
    abstract void prepare(ShapeBuffer buffer);

    /**
     * Returns the order of the marks.
     *
     * @return The order.
     */
    abstract CharacterOrder getOrder();

    /**
     * Shapes a text.
     *
     * @param buffer The characters, replaced by the glyphs and their places.
     */
    final void shape(ShapeBuffer buffer)
    {
        prepare(buffer);
        plan.apply(buffer);
        placer.place(buffer);
    }

    /**
     * Returns the glyphs that shaping may give from some glyphs.
     *
     * @param glyphs The glyphs, completed.
     */
    final void close(BitSet glyphs)
    {
        if (substitutions != null)
        {
            new GlyphClosure(substitutions, plan.getUsed()).close(glyphs);
        }
    }

    /**
     * Returns the font.
     *
     * @return The font.
     */
    final ShapeFont getFont()
    {
        return font;
    }

    /**
     * Returns the substitutions.
     *
     * @return The table, {@code null} if the font has none.
     */
    final ShapeTable getSubstitutions()
    {
        return substitutions;
    }

    /**
     * Returns the features of the substitutions.
     *
     * @return The features, filled by the script.
     */
    final ShapePlan getPlan()
    {
        return plan;
    }
}
