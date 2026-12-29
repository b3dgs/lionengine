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
 * Applies the lookups of the {@code GSUB} table: a glyph takes the place of another one, of several ones, or several
 * ones the place of one.
 */
final class GlyphSubstitution extends ShapeEngine
{
    /** The kinds of the table. */
    static final ShapeKinds KINDS = new ShapeKinds(5, 6, 7);

    /** Kind: a glyph for a glyph. */
    static final int SINGLE = 1;
    /** Kind: several glyphs for a glyph. */
    static final int MULTIPLE = 2;
    /** Kind: a glyph for a glyph, among several to choose from. */
    static final int ALTERNATE = 3;
    /** Kind: a glyph for several glyphs. */
    static final int LIGATURE = 4;
    /** Kind: a glyph for a glyph, from the end of the text. */
    static final int REVERSED = 8;

    /** Offset of the number of glyphs or of sets of a rule. */
    private static final int COUNT = 4;
    /** Offset of the first glyph or of the first set of a rule. */
    static final int ITEMS = 6;
    /** Mask of a glyph. */
    private static final int GLYPH_MASK = 0xFFFF;

    /** The kinds of the glyphs. */
    private final GlyphClasses classes;

    /**
     * Creates the substitutions.
     *
     * @param table The {@code GSUB} table.
     * @param classes The kinds of the glyphs.
     */
    GlyphSubstitution(ShapeTable table, GlyphClasses classes)
    {
        super(table, KINDS, classes);

        this.classes = classes;
    }

    @Override
    boolean isReversed(ShapeLookup lookup)
    {
        return lookup.getKind() == REVERSED;
    }

    @Override
    int applyRule(ShapeLookup lookup, int rule, int index)
    {
        final FontData data = getData();
        final int glyph = getBuffer().get(index, ShapeBuffer.GLYPH);
        final int item = GlyphSet.getCoverage(data, rule + data.getUnsigned(rule + 2), glyph);
        final int next;
        if (item == GlyphSet.NOT_COVERED)
        {
            next = NONE;
        }
        else
        {
            next = switch (lookup.getKind())
            {
                case SINGLE -> applySingle(rule, item, index);
                case MULTIPLE -> applyMultiple(rule, item, index);
                case ALTERNATE -> applyAlternate(rule, item, index);
                case LIGATURE -> applyLigature(rule, item, index);
                case REVERSED -> applyReversed(rule, item, index);
                default -> NONE;
            };
        }
        return next;
    }

    /**
     * Replaces a glyph.
     *
     * @param index The glyph.
     * @param glyph The new glyph.
     * @param change What is done, besides the replacement.
     * @param kind The kind of the new glyph if the font does not give it, {@code 0} for the one it has.
     */
    private void replace(int index, int glyph, int change, int kind)
    {
        final ShapeBuffer buffer = getBuffer();
        int changes = buffer.get(index, ShapeBuffer.CHANGES) | ShapeBuffer.SUBSTITUTED | change;
        if (change == ShapeBuffer.LIGATED)
        {
            changes &= ~ShapeBuffer.MULTIPLIED;
        }
        buffer.set(index, ShapeBuffer.CHANGES, changes);
        buffer.set(index, ShapeBuffer.GLYPH, glyph);
        if (classes.isKnown())
        {
            buffer.set(index, ShapeBuffer.KIND, classes.getKind(glyph));
            buffer.set(index, ShapeBuffer.GROUP, classes.getGroup(glyph));
        }
        else if (kind != 0)
        {
            buffer.set(index, ShapeBuffer.KIND, kind);
        }
    }

    /**
     * Applies a rule of a glyph for a glyph.
     *
     * @param rule The offset of the rule.
     * @param item The number of the glyph in the rule.
     * @param index The glyph.
     * @return The glyph to go on with.
     */
    private int applySingle(int rule, int item, int index)
    {
        final FontData data = getData();
        int next = NONE;
        if (data.getUnsigned(rule) == 1)
        {
            final int glyph = getBuffer().get(index, ShapeBuffer.GLYPH) + data.getUnsigned(rule + COUNT);
            replace(index, glyph & GLYPH_MASK, 0, 0);
            next = index + 1;
        }
        else if (item < data.getUnsigned(rule + COUNT))
        {
            replace(index, data.getUnsigned(rule + ITEMS + item * 2), 0, 0);
            next = index + 1;
        }
        return next;
    }

    /**
     * Applies a rule of several glyphs for a glyph.
     *
     * @param rule The offset of the rule.
     * @param item The number of the glyph in the rule.
     * @param index The glyph.
     * @return The glyph to go on with.
     */
    private int applyMultiple(int rule, int item, int index)
    {
        final FontData data = getData();
        final ShapeBuffer buffer = getBuffer();
        final int list = rule + data.getUnsigned(rule + ITEMS + item * 2);
        final int count = data.getUnsigned(list);
        int next = NONE;
        if (count == 0)
        {
            buffer.remove(index);
            next = index;
        }
        else if (count == 1)
        {
            replace(index, data.getUnsigned(list + 2), 0, 0);
            next = index + 1;
        }
        else if (buffer.repeat(index, count - 1))
        {
            final boolean ligature = buffer.get(index, ShapeBuffer.KIND) == GlyphClasses.LIGATURE;
            final boolean alone = buffer.get(index, ShapeBuffer.LIGATURE) == 0;
            for (int i = 0; i < count; i++)
            {
                if (alone)
                {
                    buffer.set(index + i, ShapeBuffer.COMPONENT, i);
                }
                buffer.set(index + i, ShapeBuffer.PARTS, 1);
                final int glyph = data.getUnsigned(list + 2 + i * 2);
                replace(index + i, glyph, ShapeBuffer.MULTIPLIED, ligature ? GlyphClasses.BASE : 0);
            }
            next = index + count;
        }
        return next;
    }

    /**
     * Applies a rule of a glyph among several: the first one.
     *
     * @param rule The offset of the rule.
     * @param item The number of the glyph in the rule.
     * @param index The glyph.
     * @return The glyph to go on with.
     */
    private int applyAlternate(int rule, int item, int index)
    {
        final FontData data = getData();
        final int list = rule + data.getUnsigned(rule + ITEMS + item * 2);
        int next = NONE;
        if (data.getUnsigned(list) > 0)
        {
            replace(index, data.getUnsigned(list + 2), 0, 0);
            next = index + 1;
        }
        return next;
    }

    /**
     * Applies a rule from the end of the text.
     *
     * @param rule The offset of the rule.
     * @param item The number of the glyph in the rule.
     * @param index The glyph.
     * @return The glyph to go on with.
     */
    private int applyReversed(int rule, int item, int index)
    {
        final FontData data = getData();
        final ShapeSequence sequence = getSequence();
        int next = NONE;
        if (!isInside())
        {
            final int glyphs = sequence.openReversed(rule);
            if (item < data.getUnsigned(glyphs) && sequence.isAround(getMatcher(), index, index))
            {
                replace(index, data.getUnsigned(glyphs + 2 + item * 2), 0, 0);
                next = index + 1;
            }
        }
        return next;
    }

    /**
     * Applies the first ligature that fits.
     *
     * @param rule The offset of the rule.
     * @param item The number of the glyph in the rule.
     * @param index The first glyph.
     * @return The glyph to go on with.
     */
    private int applyLigature(int rule, int item, int index)
    {
        final FontData data = getData();
        final ShapeSequence sequence = getSequence();
        final ShapeMatch match = getMatch();
        sequence.openLigatures(rule + data.getUnsigned(rule + ITEMS + item * 2));
        int next = NONE;
        for (int i = 0; i < sequence.getRuleCount() && next == NONE; i++)
        {
            final int glyph = sequence.selectLigature(i);
            if (sequence.getCount() == 1)
            {
                replace(index, glyph, 0, 0);
                next = index + 1;
            }
            else if (sequence.getCount() > 1 && match.find(getMatcher(), getBuffer(), index, sequence))
            {
                next = join(match, glyph);
            }
        }
        return next;
    }

    /**
     * Tells whether the glyphs after the first one are all marks.
     *
     * @param match The glyphs.
     * @return {@code true} if they are.
     */
    private boolean isOnMarks(ShapeMatch match)
    {
        boolean marks = true;
        for (int i = 1; i < match.getCount() && marks; i++)
        {
            marks = getBuffer().get(match.getPosition(i), ShapeBuffer.KIND) == GlyphClasses.MARK;
        }
        return marks;
    }

    /**
     * Makes a ligature of glyphs. The marks left between them are put on the letter they were on; a letter with marks,
     * and marks alone, stay what they are.
     *
     * @param match The glyphs.
     * @param glyph The ligature.
     * @return The glyph to go on with.
     */
    private int join(ShapeMatch match, int glyph)
    {
        final ShapeBuffer buffer = getBuffer();
        final int first = match.getPosition(0);
        buffer.merge(first, match.getEnd());
        final int kind = isOnMarks(match) ? buffer.get(first, ShapeBuffer.KIND) : GlyphClasses.LIGATURE;
        final boolean onlyMarks = kind == GlyphClasses.MARK;
        final boolean ligature = !onlyMarks && kind != GlyphClasses.BASE;
        final int number = ligature ? buffer.createLigature() : 0;
        int last = buffer.get(first, ShapeBuffer.LIGATURE);
        int parts = buffer.get(first, ShapeBuffer.PARTS);
        int before = 0;
        if (ligature)
        {
            buffer.set(first, ShapeBuffer.LIGATURE, number);
            buffer.set(first, ShapeBuffer.COMPONENT, 0);
            buffer.set(first, ShapeBuffer.PARTS, match.getParts());
        }
        replace(first, glyph, ShapeBuffer.LIGATED, ligature ? GlyphClasses.LIGATURE : 0);
        int index = first + 1;
        for (int i = 1; i < match.getCount(); i++)
        {
            final int position = match.getPosition(i) - i + 1;
            if (ligature)
            {
                putMarks(index, position, number, before, parts);
            }
            index = position;
            last = buffer.get(index, ShapeBuffer.LIGATURE);
            before += parts;
            parts = buffer.get(index, ShapeBuffer.PARTS);
            buffer.remove(index);
        }
        if (!onlyMarks && last != 0)
        {
            putNextMarks(index, last, number, before, parts);
        }
        return index;
    }

    /**
     * Puts the marks between two letters of a ligature on the first one.
     *
     * @param start The first mark.
     * @param end The glyph after the last one.
     * @param number The ligature.
     * @param before The number of letters before those the marks were on.
     * @param parts The number of letters the marks were on.
     */
    private void putMarks(int start, int end, int number, int before, int parts)
    {
        for (int i = start; i < end; i++)
        {
            putMark(i, number, before, parts);
        }
    }

    /**
     * Puts the marks that follow a ligature, which were on its last letter, on the letters of the new one.
     *
     * @param start The first glyph after the ligature.
     * @param last The ligature they were on.
     * @param number The new ligature.
     * @param before The number of letters before those the marks were on.
     * @param parts The number of letters the marks were on.
     */
    private void putNextMarks(int start, int last, int number, int before, int parts)
    {
        final ShapeBuffer buffer = getBuffer();
        int index = start;
        while (index < buffer.getLength()
               && buffer.get(index, ShapeBuffer.LIGATURE) == last
               && buffer.get(index, ShapeBuffer.COMPONENT) != 0)
        {
            putMark(index, number, before, parts);
            index++;
        }
    }

    /**
     * Puts a mark on a letter of a ligature.
     *
     * @param index The mark.
     * @param number The ligature.
     * @param before The number of letters before those the mark was on.
     * @param parts The number of letters the mark was on.
     */
    private void putMark(int index, int number, int before, int parts)
    {
        final ShapeBuffer buffer = getBuffer();
        final int old = buffer.get(index, ShapeBuffer.COMPONENT);
        buffer.set(index, ShapeBuffer.LIGATURE, number);
        buffer.set(index, ShapeBuffer.COMPONENT, before + (old == 0 ? parts : Math.min(old, parts)));
        buffer.set(index, ShapeBuffer.PARTS, 1);
    }
}
