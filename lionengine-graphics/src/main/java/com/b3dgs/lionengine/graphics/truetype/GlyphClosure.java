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
 * Finds the glyphs that the substitutions of a script may give from some glyphs, those to draw in the image of a font.
 * The surroundings a rule asks for are not looked at: a few glyphs may never be used.
 */
final class GlyphClosure
{
    /** Offset of the number of glyphs or of sets of a rule. */
    private static final int COUNT = 4;
    /** Offset of the first glyph or of the first set of a rule. */
    private static final int ITEMS = 6;
    /** Bytes of the record of a sequence. */
    private static final int RECORD = 4;
    /** Mask of a glyph. */
    private static final int GLYPH_MASK = 0xFFFF;

    /** The table. */
    private final ShapeTable table;
    /** The data of the table. */
    private final FontData data;
    /** The lookups used. */
    private final BitSet used;
    /** The glyphs. */
    private BitSet glyphs = new BitSet();

    /**
     * Creates a closure.
     *
     * @param table The substitutions.
     * @param used The lookups of the features of the script.
     */
    GlyphClosure(ShapeTable table, BitSet used)
    {
        super();

        this.table = table;
        data = table.getData();
        this.used = (BitSet) used.clone();
    }

    /**
     * Adds the glyphs that the substitutions may give.
     *
     * @param target The glyphs, completed.
     */
    void close(BitSet target)
    {
        glyphs = target;
        int before = 0;
        int after = glyphs.cardinality() + used.cardinality();
        while (after != before)
        {
            before = after;
            for (int i = used.nextSetBit(0); i >= 0; i = used.nextSetBit(i + 1))
            {
                final ShapeLookup lookup = table.getLookup(i);
                for (int j = 0; j < lookup.getCount(); j++)
                {
                    apply(lookup, lookup.getRule(j));
                }
            }
            after = glyphs.cardinality() + used.cardinality();
        }
    }

    /**
     * Applies a rule to every glyph.
     *
     * @param lookup The lookup of the rule.
     * @param rule The offset of the rule.
     */
    private void apply(ShapeLookup lookup, int rule)
    {
        final int kind = lookup.getKind();
        final boolean chain = kind == GlyphSubstitution.KINDS.chain();
        final ShapeSequence sequence = new ShapeSequence(data);
        for (int glyph = glyphs.nextSetBit(0); glyph >= 0; glyph = glyphs.nextSetBit(glyph + 1))
        {
            if (lookup.isStart(glyph) && (chain || kind == GlyphSubstitution.KINDS.sequence()))
            {
                sequence.open(rule, chain, glyph);
                addLookups(sequence);
            }
            else if (lookup.isStart(glyph))
            {
                applyItem(kind, rule, glyph);
            }
        }
    }

    /**
     * Adds the lookups that rules about sequences apply.
     *
     * @param sequence The rules, open.
     */
    private void addLookups(ShapeSequence sequence)
    {
        for (int i = 0; i < sequence.getRuleCount(); i++)
        {
            sequence.select(i);
            for (int j = 0; j < sequence.getRecordCount(); j++)
            {
                used.set(data.getUnsigned(sequence.getRecords() + j * RECORD + 2));
            }
        }
    }

    /**
     * Adds what a rule gives for a glyph.
     *
     * @param kind The kind of the rule.
     * @param rule The offset of the rule.
     * @param glyph The glyph.
     */
    private void applyItem(int kind, int rule, int glyph)
    {
        final int item = GlyphSet.getCoverage(data, rule + data.getUnsigned(rule + 2), glyph);
        if (item != GlyphSet.NOT_COVERED)
        {
            applyItem(kind, rule, item, glyph);
        }
    }

    /**
     * Adds what a rule gives for a glyph.
     *
     * @param kind The kind of the rule.
     * @param rule The offset of the rule.
     * @param item The number of the glyph in the rule.
     * @param glyph The glyph.
     */
    private void applyItem(int kind, int rule, int item, int glyph)
    {
        switch (kind)
        {
            case GlyphSubstitution.SINGLE:
                final boolean moved = data.getUnsigned(rule) == 1;
                glyphs.set(moved ? glyph + data.getUnsigned(rule + COUNT) & GLYPH_MASK
                                 : data.getUnsigned(rule + ITEMS + item * 2));
                break;
            case GlyphSubstitution.MULTIPLE:
                final int list = rule + data.getUnsigned(rule + ITEMS + item * 2);
                addGlyphs(list, data.getUnsigned(list));
                break;
            case GlyphSubstitution.ALTERNATE:
                addGlyphs(rule + data.getUnsigned(rule + ITEMS + item * 2), 1);
                break;
            case GlyphSubstitution.LIGATURE:
                addLigatures(rule + data.getUnsigned(rule + ITEMS + item * 2));
                break;
            default:
                final int after = rule + ITEMS + data.getUnsigned(rule + COUNT) * 2;
                glyphs.set(data.getUnsigned(after + 2 + data.getUnsigned(after) * 2 + 2 + item * 2));
                break;
        }
    }

    /**
     * Adds glyphs.
     *
     * @param list The offset of the list, whose glyphs follow their number.
     * @param count The number of glyphs added.
     */
    private void addGlyphs(int list, int count)
    {
        for (int i = 0; i < count; i++)
        {
            glyphs.set(data.getUnsigned(list + 2 + i * 2));
        }
    }

    /**
     * Adds the ligatures whose glyphs are all there.
     *
     * @param set The offset of the ligatures of a glyph.
     */
    private void addLigatures(int set)
    {
        final ShapeSequence sequence = new ShapeSequence(data);
        sequence.openLigatures(set);
        for (int i = 0; i < sequence.getRuleCount(); i++)
        {
            final int ligature = sequence.selectLigature(i);
            boolean complete = true;
            for (int j = 1; j < sequence.getCount() && complete; j++)
            {
                complete = glyphs.get(sequence.getValue(j));
            }
            if (complete)
            {
                glyphs.set(ligature);
            }
        }
    }
}
