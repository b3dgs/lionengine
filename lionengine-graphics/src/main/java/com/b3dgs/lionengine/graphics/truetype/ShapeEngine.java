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

import java.util.ArrayList;
import java.util.List;

/**
 * Applies the lookups of a table to a text. What the rules of a lookup do to the glyphs is the work of a class of each
 * table; the rules about sequences, which apply other lookups, are the same in both.
 */
abstract class ShapeEngine
{
    /** Index of no glyph: the rule was not applied. */
    static final int NONE = -1;

    /** Most rules inside a rule. */
    private static final int DEPTH = 16;
    /** Lookups applied inside the others for one glyph, so that a damaged font does not take forever. */
    private static final int EFFORT = 256;
    /** Offset of the lookup in the record of a sequence. */
    private static final int RECORD_LOOKUP = 2;
    /** Bytes of the record of a sequence. */
    private static final int RECORD = 4;

    /** The table. */
    private final ShapeTable table;
    /** The kinds of the table. */
    private final ShapeKinds kinds;
    /** The matcher. */
    private final ShapeMatcher matcher;
    /** The rule being compared at each depth. */
    private final List<ShapeSequence> sequences = new ArrayList<>();
    /** The glyphs found at each depth. */
    private final List<ShapeMatch> matches = new ArrayList<>();
    /** The glyphs. */
    private ShapeBuffer buffer;
    /** The number of rules inside the ones being applied. */
    private int nested;
    /** The lookups that may still be applied inside the others. */
    private int remaining;

    /**
     * Creates an engine.
     *
     * @param table The table.
     * @param kinds The kinds of the table.
     * @param classes The kinds of the glyphs.
     */
    ShapeEngine(ShapeTable table, ShapeKinds kinds, GlyphClasses classes)
    {
        super();

        this.table = table;
        this.kinds = kinds;
        matcher = new ShapeMatcher(table.getData(), classes);
        for (int i = 0; i <= DEPTH; i++)
        {
            sequences.add(new ShapeSequence(table.getData()));
            matches.add(new ShapeMatch());
        }
    }

    /**
     * Applies a rule that is not about a sequence.
     *
     * @param lookup The lookup of the rule.
     * @param rule The offset of the rule.
     * @param index The glyph.
     * @return The glyph to go on with, {@link #NONE} if the rule was not applied.
     */
    abstract int applyRule(ShapeLookup lookup, int rule, int index);

    /**
     * Tells whether a lookup goes from the last glyph to the first one.
     *
     * @param lookup The lookup.
     * @return {@code true} if it does.
     */
    abstract boolean isReversed(ShapeLookup lookup);

    /**
     * Applies a lookup to the glyphs.
     *
     * @param target The glyphs.
     * @param step The lookup.
     */
    final void apply(ShapeBuffer target, ShapeStep step)
    {
        buffer = target;
        nested = 0;
        remaining = (buffer.getLength() + 1) * EFFORT;
        matcher.start(buffer, step);
        if (isReversed(step.lookup()))
        {
            for (int i = buffer.getLength() - 1; i >= 0; i--)
            {
                applyAt(step, i);
            }
        }
        else
        {
            int index = 0;
            while (index < buffer.getLength())
            {
                final int next = applyAt(step, index);
                index = next == NONE ? index + 1 : next;
            }
        }
    }

    /**
     * Applies a lookup at a glyph, if it has the feature.
     *
     * @param step The lookup.
     * @param index The glyph.
     * @return The glyph to go on with, {@link #NONE} if the lookup was not applied.
     */
    private int applyAt(ShapeStep step, int index)
    {
        final ShapeLookup lookup = step.lookup();
        int next = NONE;
        if ((buffer.get(index, ShapeBuffer.MASK) & step.mask()) != 0
            && lookup.isStart(buffer.get(index, ShapeBuffer.GLYPH)))
        {
            matcher.setFlags(lookup.getFlags(), lookup.getSet());
            if (matcher.isSeen(index))
            {
                next = applyLookup(lookup, index);
            }
        }
        return next;
    }

    /**
     * Applies the first rule of a lookup that fits a glyph.
     *
     * @param lookup The lookup.
     * @param index The glyph.
     * @return The glyph to go on with, {@link #NONE} if no rule was applied.
     */
    private int applyLookup(ShapeLookup lookup, int index)
    {
        matcher.setStart(index);
        final int kind = lookup.getKind();
        final boolean chain = kind == kinds.chain();
        int next = NONE;
        for (int i = 0; i < lookup.getCount() && next == NONE; i++)
        {
            matcher.setFlags(lookup.getFlags(), lookup.getSet());
            final int rule = lookup.getRule(i);
            next = chain || kind == kinds.sequence() ? applySequences(rule, chain, index)
                                                     : applyRule(lookup, rule, index);
        }
        return next;
    }

    /**
     * Applies the first rule about a sequence that fits.
     *
     * @param rule The offset of the rules.
     * @param chain {@code true} for rules with their surroundings.
     * @param index The first glyph.
     * @return The glyph to go on with, {@link #NONE} if no rule was applied.
     */
    private int applySequences(int rule, boolean chain, int index)
    {
        final ShapeSequence sequence = sequences.get(nested);
        final int glyph = buffer.get(index, ShapeBuffer.GLYPH);
        sequence.open(rule, chain, glyph);
        final ShapeMatch match = matches.get(nested);
        boolean found = false;
        for (int i = 0; i < sequence.getRuleCount() && !found; i++)
        {
            sequence.select(i);
            found = sequence.isFirst(glyph)
                    && match.find(matcher, buffer, index, sequence)
                    && sequence.isAround(matcher, index, match.getEnd() - 1);
        }
        int next = NONE;
        if (found)
        {
            applyInside(sequence, match);
            next = match.getEnd();
        }
        return next;
    }

    /**
     * Applies the lookups of a rule about a sequence.
     *
     * @param sequence The rule.
     * @param match The glyphs of the sequence.
     */
    private void applyInside(ShapeSequence sequence, ShapeMatch match)
    {
        final FontData data = table.getData();
        for (int i = 0; i < sequence.getRecordCount(); i++)
        {
            final int entry = sequence.getRecords() + i * RECORD;
            final int slot = data.getUnsigned(entry);
            remaining--;
            final boolean allowed = nested < DEPTH && remaining > 0 && slot < match.getCount();
            if (allowed && match.getPosition(slot) < buffer.getLength())
            {
                final int length = buffer.getLength();
                nested++;
                applyLookup(table.getLookup(data.getUnsigned(entry + RECORD_LOOKUP)), match.getPosition(slot));
                nested--;
                final int change = buffer.getLength() - length;
                if (change != 0)
                {
                    match.shift(slot, change);
                }
            }
        }
    }

    /**
     * Returns the glyphs.
     *
     * @return The glyphs.
     */
    final ShapeBuffer getBuffer()
    {
        return buffer;
    }

    /**
     * Returns the matcher.
     *
     * @return The matcher.
     */
    final ShapeMatcher getMatcher()
    {
        return matcher;
    }

    /**
     * Returns the data of the table.
     *
     * @return The data.
     */
    final FontData getData()
    {
        return table.getData();
    }

    /**
     * Returns the rule being compared.
     *
     * @return The rule, free for the use of the lookup being applied.
     */
    final ShapeSequence getSequence()
    {
        return sequences.get(nested);
    }

    /**
     * Returns the glyphs found.
     *
     * @return The glyphs, free for the use of the lookup being applied.
     */
    final ShapeMatch getMatch()
    {
        return matches.get(nested);
    }

    /**
     * Tells whether the lookup being applied is inside another one.
     *
     * @return {@code true} if it is.
     */
    final boolean isInside()
    {
        return nested > 0;
    }
}
