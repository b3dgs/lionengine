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
 * A lookup of the {@code GSUB} or {@code GPOS} table: rules of one kind, the first one that fits a glyph being applied.
 */
final class ShapeLookup
{
    /** Flag: the marks are skipped. */
    static final int IGNORE_MARKS = 8;
    /** Flags of the kinds of glyphs skipped. */
    static final int IGNORED = 0xE;
    /** Flag: the marks out of a set are skipped. */
    static final int USES_SET = 0x10;
    /** Flag: the last letter of a chain is the one on the line. */
    static final int RIGHT_TO_LEFT = 1;

    /** Offset of the flags. */
    private static final int FLAGS = 2;
    /** Offset of the number of rules. */
    private static final int RULES = 4;
    /** Offset of the place of a rule that is elsewhere. */
    private static final int EXTENSION = 4;
    /** Form of a rule by lists of glyphs. */
    private static final int FORM_LISTS = 3;
    /** Offset of the first list of a sequence by lists of glyphs. */
    private static final int LISTS = 6;
    /** Offset of the number of lists before, in a sequence with its surroundings. */
    private static final int BEFORE = 2;

    /** The table. */
    private final FontData table;
    /** The kind of the rules. */
    private final int kind;
    /** The flags. */
    private final int skipFlags;
    /** The set of marks. */
    private final int set;
    /** The offsets of the rules. */
    private final int[] ruleStarts;
    /** The glyphs a rule may start at. */
    private final BitSet starts = new BitSet();

    /**
     * Reads a lookup.
     *
     * @param table The table.
     * @param start The offset of the lookup.
     * @param kinds The kinds of the table.
     */
    ShapeLookup(FontData table, int start, ShapeKinds kinds)
    {
        super();

        this.table = table;
        skipFlags = table.getUnsigned(start + FLAGS);
        ruleStarts = new int[table.getUnsigned(start + RULES)];
        int found = table.getUnsigned(start);
        final boolean extension = found == kinds.extension();
        for (int i = 0; i < ruleStarts.length; i++)
        {
            ruleStarts[i] = start + table.getUnsigned(start + RULES + 2 + i * 2);
            if (extension)
            {
                found = table.getUnsigned(ruleStarts[i] + 2);
                ruleStarts[i] += table.getSize(ruleStarts[i] + EXTENSION);
            }
        }
        kind = found;
        set = (skipFlags & USES_SET) == 0 ? 0 : table.getUnsigned(start + RULES + 2 + ruleStarts.length * 2);
        for (final int rule : ruleStarts)
        {
            GlyphSet.addCoverage(table, getCoverage(rule, kinds), starts);
        }
    }

    /**
     * Returns the list of the glyphs a rule starts at.
     *
     * @param rule The rule.
     * @param kinds The kinds of the table.
     * @return The offset of the list.
     */
    private int getCoverage(int rule, ShapeKinds kinds)
    {
        final boolean lists = table.getUnsigned(rule) == FORM_LISTS;
        final int place;
        if (lists && kind == kinds.sequence())
        {
            place = rule + LISTS;
        }
        else if (lists && kind == kinds.chain())
        {
            place = rule + BEFORE + 2 + table.getUnsigned(rule + BEFORE) * 2 + 2;
        }
        else
        {
            place = rule + 2;
        }
        return rule + table.getUnsigned(place);
    }

    /**
     * Tells whether a rule may start at a glyph.
     *
     * @param glyph The glyph.
     * @return {@code false} if none does.
     */
    boolean isStart(int glyph)
    {
        return starts.get(glyph);
    }

    /**
     * Returns the kind of the rules.
     *
     * @return The kind.
     */
    int getKind()
    {
        return kind;
    }

    /**
     * Returns the flags.
     *
     * @return The flags.
     */
    int getFlags()
    {
        return skipFlags;
    }

    /**
     * Returns the set of marks that are not skipped.
     *
     * @return The set, used with the flag {@link #USES_SET}.
     */
    int getSet()
    {
        return set;
    }

    /**
     * Returns the number of rules.
     *
     * @return The number of rules.
     */
    int getCount()
    {
        return ruleStarts.length;
    }

    /**
     * Returns the offset of a rule.
     *
     * @param index The rule.
     * @return The offset in the table.
     */
    int getRule(int index)
    {
        return ruleStarts[index];
    }
}
