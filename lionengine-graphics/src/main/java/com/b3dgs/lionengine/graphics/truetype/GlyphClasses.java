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
 * The kinds of the glyphs, from the {@code GDEF} table: letters, ligatures, marks, and the groups of marks the rules of
 * a font skip or look at.
 */
final class GlyphClasses
{
    /** Kind: a letter. The kinds are the bits of the flags of the lookups that skip them. */
    static final int BASE = 2;
    /** Kind: a ligature. */
    static final int LIGATURE = 4;
    /** Kind: a mark. */
    static final int MARK = 8;

    /** Class of a mark in the table. */
    private static final int LAST_KIND = 3;
    /** Offset of the place of the kinds. */
    private static final int KINDS = 4;
    /** Offset of the place of the groups of marks. */
    private static final int GROUPS = 10;
    /** Offset of the place of the sets of marks. */
    private static final int SETS = 12;
    /** First version with sets of marks. */
    private static final int VERSION_SETS = 0x0001_0002;
    /** Bytes of the place of a set. */
    private static final int SET = 4;

    /** The table, {@code null} without one. */
    private final FontData table;
    /** The offset of the kinds, {@code 0} without any. */
    private final int kindTable;
    /** The offset of the groups, {@code 0} without any. */
    private final int groupTable;
    /** The offset of the sets, {@code 0} without any. */
    private final int setTable;

    /**
     * Reads the places of the lists.
     *
     * @param table The {@code GDEF} table, {@code null} without one.
     */
    GlyphClasses(FontData table)
    {
        super();

        this.table = table;
        kindTable = table == null ? 0 : table.getUnsigned(KINDS);
        groupTable = table == null ? 0 : table.getUnsigned(GROUPS);
        setTable = table == null || table.getInt(0) < VERSION_SETS ? 0 : table.getUnsigned(SETS);
    }

    /**
     * Tells whether the font gives the kinds of its glyphs.
     *
     * @return {@code true} if it does.
     */
    boolean isKnown()
    {
        return kindTable != 0;
    }

    /**
     * Returns the kind of a glyph.
     *
     * @param glyph The glyph.
     * @return The kind, {@code 0} for none.
     */
    int getKind(int glyph)
    {
        final int kind = kindTable == 0 ? 0 : GlyphSet.getClass(table, kindTable, glyph);
        return kind == 0 || kind > LAST_KIND ? 0 : 1 << kind;
    }

    /**
     * Returns the group of a mark.
     *
     * @param glyph The glyph.
     * @return The group, {@code 0} for none.
     */
    int getGroup(int glyph)
    {
        return groupTable == 0 ? 0 : GlyphSet.getClass(table, groupTable, glyph);
    }

    /**
     * Tells whether a glyph is in a set of marks.
     *
     * @param set The set.
     * @param glyph The glyph.
     * @return {@code true} if it is.
     */
    boolean isInSet(int set, int glyph)
    {
        final boolean known = setTable != 0 && set < table.getUnsigned(setTable + 2);
        return known && GlyphSet.getCoverage(table,
                                             setTable + table.getSize(setTable + SET + set * SET),
                                             glyph) != GlyphSet.NOT_COVERED;
    }
}
