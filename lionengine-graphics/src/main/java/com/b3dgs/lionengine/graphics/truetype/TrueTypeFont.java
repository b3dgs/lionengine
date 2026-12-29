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
 * A font file open for reading: its characters, its sizes in the units of the font, its outlines and its kerning.
 */
final class TrueTypeFont
{
    /** Offset of the units per em in {@code head}. */
    private static final int HEAD_UNITS = 18;
    /** Offset of the form of {@code loca} in {@code head}. */
    private static final int HEAD_PLACES = 50;
    /** Offset of the height over the base line in {@code hhea}; the depth and the gap follow. */
    private static final int HHEA_ASCENT = 4;
    /** Offset of the number of advances in {@code hhea}. */
    private static final int HHEA_ADVANCES = 34;
    /** Offset of the number of glyphs in {@code maxp}. */
    private static final int MAXP_GLYPHS = 4;
    /** Offset of the flags in {@code OS/2}. */
    private static final int OS2_FLAGS = 62;
    /** Flag of {@code OS/2}: its heights are the ones to use. */
    private static final int OS2_USED = 0x80;
    /** Offset of the height over the base line in {@code OS/2}; the depth and the gap follow. */
    private static final int OS2_ASCENT = 68;
    /** Bytes of an advance. */
    private static final int ADVANCE = 4;

    /** The tables. */
    private final FontTables tables;
    /** The glyphs of the characters. */
    private final CharacterMap characters;
    /** The outlines. */
    private final GlyphOutlines outlines;
    /** The kerning, {@code null} if the font has none. */
    private final KerningSource kerning;
    /** The advances. */
    private final FontData advances;
    /** The number of advances, the glyphs after the last one having the last one. */
    private final int advanceCount;
    /** The units per em. */
    private final int units;
    /** The height over the base line; the depth and the gap follow. */
    private final FontData heights;

    /**
     * Opens a font.
     *
     * @param bytes The file.
     * @param source The source of the file, for the errors.
     */
    TrueTypeFont(byte[] bytes, String source)
    {
        super();

        tables = new FontTables(new FontData(bytes, source));
        final FontData head = tables.get("head");
        units = head.getUnsigned(HEAD_UNITS);
        if (units == 0)
        {
            throw head.error("Font without size");
        }
        characters = new CharacterMap(tables.get("cmap"));
        advances = tables.get("hmtx");
        final FontData hhea = tables.get("hhea");
        advanceCount = hhea.getUnsigned(HHEA_ADVANCES);
        if (advanceCount == 0)
        {
            throw hhea.error("Font without advance");
        }
        outlines = new GlyphOutlines(tables.get("loca"),
                                     tables.get("glyf"),
                                     head.getUnsigned(HEAD_PLACES) != 0,
                                     tables.get("maxp").getUnsigned(MAXP_GLYPHS));
        kerning = createKerning(tables);
        heights = getHeights(hhea, tables.find("OS/2"));
    }

    /**
     * Returns the heights of a line: those of the {@code OS/2} table when it says they are the ones to use.
     *
     * @param hhea The {@code hhea} table.
     * @param os2 The {@code OS/2} table, {@code null} if the font has none.
     * @return The height over the base line, the depth and the gap.
     */
    private static FontData getHeights(FontData hhea, FontData os2)
    {
        final boolean used = os2 != null && (os2.getUnsigned(OS2_FLAGS) & OS2_USED) != 0;
        return used ? os2.getRest(OS2_ASCENT) : hhea.getRest(HHEA_ASCENT);
    }

    /**
     * Creates the kerning: the one of {@code GPOS}, else the one of {@code kern}, else none.
     *
     * @param tables The tables.
     * @return The kerning, {@code null} for none.
     */
    private static KerningSource createKerning(FontTables tables)
    {
        final FontData positions = tables.find("GPOS");
        final FontData pairs = tables.find("kern");
        KerningSource kerning = pairs == null ? null : new KerningTable(pairs);
        if (positions != null)
        {
            final PairPositions rules = new PairPositions(positions);
            if (rules.hasRules())
            {
                kerning = rules;
            }
        }
        return kerning;
    }

    /**
     * Returns a table the font may not have.
     *
     * @param tag The tag.
     * @return The table, {@code null} if the font has none.
     */
    FontData findTable(String tag)
    {
        return tables.find(tag);
    }

    /**
     * Returns the pixels of a unit of the font.
     *
     * @param size The size of the font, in pixels per em.
     * @return The pixels per unit.
     */
    double getScale(int size)
    {
        return size / (double) units;
    }

    /**
     * Returns the height of a line over the base line.
     *
     * @return The height, in units of the font.
     */
    int getAscent()
    {
        return heights.getSigned(0);
    }

    /**
     * Returns the depth of a line under the base line.
     *
     * @return The depth, in units of the font, positive for most fonts.
     */
    int getDescent()
    {
        return -heights.getSigned(2);
    }

    /**
     * Returns the gap between two lines.
     *
     * @return The gap, in units of the font, zero or positive.
     */
    int getGap()
    {
        return Math.max(0, heights.getSigned(2 + 2));
    }

    /**
     * Returns the glyph of a character.
     *
     * @param character The character.
     * @return The glyph, {@link CharacterMap#MISSING} if the font does not have it.
     */
    int getGlyph(char character)
    {
        return characters.getGlyph(character);
    }

    /**
     * Returns the advance of a glyph.
     *
     * @param glyph The glyph.
     * @return The advance, in units of the font, zero or positive.
     */
    int getAdvance(int glyph)
    {
        return advances.getUnsigned(Math.min(glyph, advanceCount - 1) * ADVANCE);
    }

    /**
     * Returns the kerning of a pair of glyphs.
     *
     * @param first The first glyph.
     * @param second The second glyph.
     * @return The distance added, in units of the font.
     */
    int getKerning(int first, int second)
    {
        return kerning == null ? 0 : kerning.getKerning(first, second);
    }

    /**
     * Tells whether a glyph may be the first of a pair that has kerning.
     *
     * @param first The glyph.
     * @return {@code false} if every pair it starts has none.
     */
    boolean isFirst(int first)
    {
        return kerning != null && kerning.isFirst(first);
    }

    /**
     * Reads the outline of a glyph.
     *
     * @param glyph The glyph.
     * @param path The path receiving it.
     */
    void readOutline(int glyph, GlyphPath path)
    {
        outlines.read(glyph, path);
    }
}
