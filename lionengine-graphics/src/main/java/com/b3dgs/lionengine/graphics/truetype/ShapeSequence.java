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
 * A rule about a sequence of glyphs, the glyphs before it and those after it, whatever the form the font wrote it in.
 */
final class ShapeSequence
{
    /** Form of a rule by glyphs. */
    private static final int BY_GLYPH = 1;
    /** Form of a rule by classes. */
    private static final int BY_CLASS = 2;
    /** Bytes of the place of a lookup applied. */
    private static final int RECORD = 4;
    /** Offset of the sets of rules by glyph. */
    private static final int GLYPH_SETS = 4;
    /** Offset of the place of the classes. */
    private static final int CLASSES = 4;
    /** Offset of the sets of rules by class. */
    private static final int CLASS_SETS = 6;
    /** Offset of the sets of rules by class, with their surroundings. */
    private static final int CHAIN_SETS = 10;
    /** Lists of glyphs of a rule and its surroundings. */
    private static final int GROUPS = 3;

    /** The table. */
    private final FontData table;
    /** {@code true} for a rule with its surroundings. */
    private boolean chain;
    /** The rule. */
    private int rule;
    /** The test of the glyphs. */
    private int test;
    /** The offset of the set of rules. */
    private int rules;
    /** The number of rules of the set. */
    private int ruleCount;
    /** The offsets of the values of the glyphs before, of the sequence and after. */
    private final int[] lists = new int[GROUPS];
    /** The numbers of glyphs before, of the sequence and after. */
    private final int[] counts = new int[GROUPS];
    /** The bases of the tests of the glyphs before, of the sequence and after. */
    private final int[] bases = new int[GROUPS];
    /** The offset of the lookups applied. */
    private int records;
    /** The number of lookups applied. */
    private int recordCount;

    /**
     * Creates a sequence.
     *
     * @param table The table.
     */
    ShapeSequence(FontData table)
    {
        super();

        this.table = table;
    }

    /**
     * Opens the rules about a glyph.
     *
     * @param rule The offset of the rules.
     * @param chain {@code true} for rules with their surroundings.
     * @param glyph The glyph.
     */
    void open(int rule, boolean chain, int glyph)
    {
        this.rule = rule;
        this.chain = chain;
        final int form = table.getUnsigned(rule);
        ruleCount = 0;
        switch (form)
        {
            case BY_GLYPH -> openSet(rule + GLYPH_SETS,
                                     GlyphSet.getCoverage(table, rule + table.getUnsigned(rule + 2), glyph));
            case BY_CLASS -> openClasses(glyph);
            default -> openRule();
        }
        test = switch (form)
        {
            case BY_GLYPH -> ShapeMatcher.GLYPH;
            case BY_CLASS -> ShapeMatcher.CLASS;
            default -> ShapeMatcher.COVERAGE;
        };
    }

    /**
     * Opens the only rule of a rule by lists of glyphs.
     */
    private void openRule()
    {
        for (int i = 0; i < GROUPS; i++)
        {
            bases[i] = rule;
        }
        rules = rule;
        ruleCount = 1;
    }

    /**
     * Opens the rules of the class of a glyph.
     *
     * @param glyph The glyph.
     */
    private void openClasses(int glyph)
    {
        for (int i = 0; i < GROUPS; i++)
        {
            bases[i] = rule + table.getUnsigned(rule + CLASSES + (chain ? i * 2 : 0));
        }
        if (GlyphSet.getCoverage(table, rule + table.getUnsigned(rule + 2), glyph) != GlyphSet.NOT_COVERED)
        {
            openSet(rule + (chain ? CHAIN_SETS : CLASS_SETS), GlyphSet.getClass(table, bases[1], glyph));
        }
    }

    /**
     * Opens a set of rules.
     *
     * @param sets The offset of the number of sets.
     * @param index The set.
     */
    private void openSet(int sets, int index)
    {
        if (index >= 0 && index < table.getUnsigned(sets))
        {
            final int offset = table.getUnsigned(sets + 2 + index * 2);
            if (offset != 0)
            {
                rules = rule + offset;
                ruleCount = table.getUnsigned(rules);
            }
        }
    }

    /**
     * Opens the ligatures of a glyph.
     *
     * @param set The offset of the set of ligatures.
     */
    void openLigatures(int set)
    {
        chain = false;
        test = ShapeMatcher.GLYPH;
        rules = set;
        ruleCount = table.getUnsigned(set);
    }

    /**
     * Returns the number of rules opened.
     *
     * @return The number of rules.
     */
    int getRuleCount()
    {
        return ruleCount;
    }

    /**
     * Selects a ligature opened.
     *
     * @param index The ligature.
     * @return The glyph of the ligature.
     */
    int selectLigature(int index)
    {
        final int ligature = rules + table.getUnsigned(rules + 2 + index * 2);
        counts[1] = table.getUnsigned(ligature + 2);
        lists[1] = ligature + 2;
        return table.getUnsigned(ligature);
    }

    /**
     * Selects a rule opened.
     *
     * @param index The rule.
     */
    void select(int index)
    {
        final boolean lone = test == ShapeMatcher.COVERAGE;
        final int offset = lone ? rule + 2 : rules + table.getUnsigned(rules + 2 + index * 2);
        if (chain)
        {
            int place = offset;
            for (int i = 0; i < GROUPS; i++)
            {
                counts[i] = table.getUnsigned(place);
                final boolean shorter = i == 1 && !lone;
                lists[i] = place + (shorter ? 0 : 2);
                place = lists[i] + counts[i] * 2 + (shorter && counts[i] == 0 ? 2 : 0);
            }
            recordCount = table.getUnsigned(place);
            records = place + 2;
        }
        else
        {
            counts[0] = 0;
            counts[1] = table.getUnsigned(offset);
            counts[2] = 0;
            recordCount = table.getUnsigned(offset + 2);
            lists[1] = offset + RECORD - (lone ? 0 : 2);
            records = lists[1] + counts[1] * 2;
        }
    }

    /**
     * Tells whether the rule selected may start at a glyph.
     *
     * @param glyph The glyph, one of those the rules were opened for.
     * @return {@code true} if it may.
     */
    boolean isFirst(int glyph)
    {
        return test != ShapeMatcher.COVERAGE
               || GlyphSet.getCoverage(table, rule + getValue(0), glyph) != GlyphSet.NOT_COVERED;
    }

    /**
     * Returns the number of glyphs of the sequence.
     *
     * @return The number of glyphs, the first one included.
     */
    int getCount()
    {
        return counts[1];
    }

    /**
     * Returns the test of the glyphs.
     *
     * @return The test, of {@link ShapeMatcher}.
     */
    int getTest()
    {
        return test;
    }

    /**
     * Returns the base of the test of the sequence.
     *
     * @return The base.
     */
    int getBase()
    {
        return bases[1];
    }

    /**
     * Returns the value expected of a glyph of the sequence.
     *
     * @param index The number of the glyph in the sequence, from {@code 1}.
     * @return The value.
     */
    int getValue(int index)
    {
        return table.getUnsigned(lists[1] + index * 2);
    }

    /**
     * Tells whether the glyphs around a sequence are those expected.
     *
     * @param matcher The matcher.
     * @param start The first glyph of the sequence.
     * @param last The last glyph of the sequence.
     * @return {@code true} if they are.
     */
    boolean isAround(ShapeMatcher matcher, int start, int last)
    {
        return isAround(matcher, start, -1, 0) && isAround(matcher, last, 1, 2);
    }

    /**
     * Tells whether the glyphs on a side of a sequence are those expected.
     *
     * @param matcher The matcher.
     * @param from The glyph of the sequence on this side.
     * @param direction {@code 1} for the glyphs after, {@code -1} for those before.
     * @param group {@code 0} for the glyphs before, {@code 2} for those after.
     * @return {@code true} if they are.
     */
    private boolean isAround(ShapeMatcher matcher, int from, int direction, int group)
    {
        int position = from;
        for (int i = 0; i < counts[group] && position != ShapeMatcher.NONE; i++)
        {
            final int value = table.getUnsigned(lists[group] + i * 2);
            position = matcher.walk(position, direction, true, test, bases[group], value);
        }
        return position != ShapeMatcher.NONE;
    }

    /**
     * Tells whether the rule selected is about two glyphs.
     *
     * @param first The first glyph, one of those the rules were opened for.
     * @param second The second glyph.
     * @param alone {@code true} to refuse a rule that has surroundings.
     * @return {@code true} if it is.
     */
    boolean isPair(int first, int second, boolean alone)
    {
        final boolean fits = counts[1] == 2 && (!alone || !chain || counts[0] + counts[2] == 0);
        return fits && isFirst(first) && ShapeMatcher.isExpected(table, second, test, bases[1], getValue(1));
    }

    /**
     * Returns the number of lookups applied.
     *
     * @return The number of lookups.
     */
    int getRecordCount()
    {
        return recordCount;
    }

    /**
     * Returns the offset of the first lookup applied.
     *
     * @return The offset: for each one, the number of its glyph in the sequence and its number.
     */
    int getRecords()
    {
        return records;
    }

    /**
     * Opens the rule of a change made from the last glyph to the first one, which has one glyph and its surroundings.
     *
     * @param offset The offset of the rule.
     * @return The offset after the surroundings.
     */
    int openReversed(int offset)
    {
        rule = offset;
        test = ShapeMatcher.COVERAGE;
        bases[0] = offset;
        bases[2] = offset;
        counts[0] = table.getUnsigned(offset + GLYPH_SETS);
        lists[0] = offset + GLYPH_SETS + 2;
        final int after = lists[0] + counts[0] * 2;
        counts[2] = table.getUnsigned(after);
        lists[2] = after + 2;
        return lists[2] + counts[2] * 2;
    }
}
