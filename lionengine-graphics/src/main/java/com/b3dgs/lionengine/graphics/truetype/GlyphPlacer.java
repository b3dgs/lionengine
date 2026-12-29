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
 * Places the glyphs of a text: their advances, then the rules of the font about their places.
 */
final class GlyphPlacer
{
    /** Feature of the distances between the glyphs. */
    private static final String SPACES = "kern";
    /** Longest chain of glyphs attached to each other. */
    private static final int LONGEST = 64;

    /** The font. */
    private final ShapeFont font;
    /** The features of the places. */
    private final ShapePlan plan;
    /** {@code true} if a mark takes no room whatever the font says. */
    private final boolean overMarks;
    /** {@code true} if the distances between the glyphs come from the older table of the font. */
    private final boolean spaced;

    /**
     * Creates a placer.
     *
     * @param font The font.
     * @param overMarks {@code true} if a mark takes no room whatever the font says.
     * @param tags The tags of the script, the preferred one first.
     */
    GlyphPlacer(ShapeFont font, boolean overMarks, String... tags)
    {
        super();

        this.font = font;
        this.overMarks = overMarks;
        final FontData data = font.getFont().findTable("GPOS");
        final ShapeTable table = data == null ? null : new ShapeTable(data, GlyphPositioning.KINDS, tags);
        plan = new ShapePlan(table, table == null ? null : new GlyphPositioning(table, font.getClasses()));
        plan.add(1, true, true, "abvm", "blwm", "curs", "dist", SPACES);
        plan.add(1, true, false, "mark", "mkmk");
        plan.end();
        spaced = !plan.has(SPACES);
    }

    /**
     * Places the glyphs.
     *
     * @param buffer The glyphs.
     */
    void place(ShapeBuffer buffer)
    {
        for (int i = 0; i < buffer.getLength(); i++)
        {
            buffer.set(i, ShapeBuffer.ADVANCE, font.getFont().getAdvance(buffer.get(i, ShapeBuffer.GLYPH)));
        }
        plan.apply(buffer);
        if (spaced)
        {
            space(buffer);
        }
        for (int i = 0; i < buffer.getLength(); i++)
        {
            if (overMarks && buffer.get(i, ShapeBuffer.KIND) == GlyphClasses.MARK || isInvisible(buffer, i))
            {
                buffer.set(i, ShapeBuffer.ADVANCE, 0);
            }
        }
        for (int i = 0; i < buffer.getLength(); i++)
        {
            follow(buffer, i, 0);
        }
    }

    /**
     * Tells whether a glyph is a joining character, never drawn.
     *
     * @param buffer The glyphs.
     * @param index The glyph.
     * @return {@code true} if it is.
     */
    static boolean isInvisible(ShapeBuffer buffer, int index)
    {
        final int code = buffer.get(index, ShapeBuffer.CODE);
        return (code == ShapeBuffer.JOINER || code == ShapeBuffer.NON_JOINER)
               && !buffer.has(index, ShapeBuffer.SUBSTITUTED);
    }

    /**
     * Adds the distances of the older table of the font.
     *
     * @param buffer The glyphs.
     */
    private void space(ShapeBuffer buffer)
    {
        int before = -1;
        for (int i = 0; i < buffer.getLength(); i++)
        {
            if (buffer.get(i, ShapeBuffer.KIND) != GlyphClasses.MARK)
            {
                if (before >= 0)
                {
                    final int left = buffer.isRightToLeft() ? i : before;
                    final int right = buffer.isRightToLeft() ? before : i;
                    buffer.increase(left,
                                    ShapeBuffer.ADVANCE,
                                    font.getFont().getKerning(buffer.get(left, ShapeBuffer.GLYPH),
                                                              buffer.get(right, ShapeBuffer.GLYPH)));
                }
                before = i;
            }
        }
    }

    /**
     * Adds to the height of a letter the height of the ones it is joined to; a mark has its height already.
     *
     * @param buffer The glyphs.
     * @param index The glyph.
     * @param depth The number of glyphs attached to each other until this one.
     */
    private static void follow(ShapeBuffer buffer, int index, int depth)
    {
        final int link = buffer.get(index, ShapeBuffer.LINK);
        final int chain = buffer.get(index, ShapeBuffer.PARENT);
        if (chain != 0 && link == ShapeBuffer.CURSIVE_LINK && depth < LONGEST)
        {
            buffer.set(index, ShapeBuffer.LINK, 0);
            follow(buffer, index + chain, depth + 1);
            buffer.increase(index, ShapeBuffer.Y, buffer.get(index + chain, ShapeBuffer.Y));
        }
    }
}
