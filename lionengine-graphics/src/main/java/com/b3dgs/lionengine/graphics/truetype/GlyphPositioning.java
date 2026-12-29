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

import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;

/**
 * Applies the lookups of the {@code GPOS} table: distances between glyphs, letters written one after the other, marks
 * on their letter.
 */
final class GlyphPositioning extends ShapeEngine
{
    /** The kinds of the table. */
    static final ShapeKinds KINDS = new ShapeKinds(7, 8, 9);

    /** Kind: the place of a glyph. */
    private static final int SINGLE = 1;
    /** Kind: the distance between two glyphs. */
    private static final int PAIR = 2;
    /** Kind: a letter written after another one. */
    private static final int CURSIVE = 3;
    /** Kind: a mark on a letter. */
    private static final int ON_BASE = 4;
    /** Kind: a mark on a letter of a ligature. */
    private static final int ON_LIGATURE = 5;
    /** Kind: a mark on a mark. */
    private static final int ON_MARK = 6;

    /** Offset of the kind of the value of a glyph. */
    private static final int VALUE_KIND = 4;
    /** Offset of the value of a glyph. */
    private static final int VALUE = 6;
    /** Offset of the first value of a list of values. */
    private static final int VALUES = 8;
    /** Offset of the kind of the second value of a pair. */
    private static final int SECOND_KIND = 6;
    /** Bit of a value: the horizontal offset. */
    private static final int HAS_X = 1;
    /** Bit of a value: the vertical offset. */
    private static final int HAS_Y = 2;
    /** Bit of a value: the advance. */
    private static final int HAS_ADVANCE = 4;
    /** Offset of the first anchors of a chain of letters. */
    private static final int ANCHORS = 6;
    /** Bytes of the anchors of a letter in a chain. */
    private static final int ANCHOR_PAIR = 4;
    /** Offset of the place of the letters of the marks. */
    private static final int LETTERS = 4;
    /** Offset of the number of classes of marks. */
    private static final int CLASS_COUNT = 6;
    /** Offset of the place of the marks. */
    private static final int MARKS = 8;
    /** Offset of the place of the anchors of the letters. */
    private static final int LETTER_ANCHORS = 10;
    /** Bytes of the class and the anchor of a mark. */
    private static final int MARK = 4;
    /** Offset of the vertical position of an anchor. */
    private static final int ANCHOR_Y = 4;
    /** Longest chain of glyphs attached to each other. */
    private static final int LONGEST = 64;

    /** The offsets of the rules of pairs, in ascending order. */
    private final int[] places;
    /** The rules of pairs. */
    private final PairRule[] pairs;

    /**
     * Creates the positions.
     *
     * @param table The {@code GPOS} table.
     * @param classes The kinds of the glyphs.
     */
    GlyphPositioning(ShapeTable table, GlyphClasses classes)
    {
        super(table, KINDS, classes);

        final Map<Integer, PairRule> found = new TreeMap<>();
        for (int i = 0; i < table.getCount(); i++)
        {
            final ShapeLookup lookup = table.getLookup(i);
            for (int j = 0; j < lookup.getCount() && lookup.getKind() == PAIR; j++)
            {
                final int rule = lookup.getRule(j);
                found.put(Integer.valueOf(rule), new PairRule(table.getData().getRest(rule)));
            }
        }
        places = found.keySet().stream().mapToInt(Integer::intValue).toArray();
        pairs = found.values().toArray(new PairRule[0]);
    }

    @Override
    boolean isReversed(ShapeLookup lookup)
    {
        return false;
    }

    @Override
    int applyRule(ShapeLookup lookup, int rule, int index)
    {
        final int item = find(rule, 2, index);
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
                case PAIR -> applyPair(rule, index);
                case CURSIVE -> applyCursive(lookup, rule, item, index);
                case ON_BASE -> applyOnLetter(rule, item, index, false);
                case ON_LIGATURE -> applyOnLetter(rule, item, index, true);
                case ON_MARK -> applyOnMark(lookup, rule, item, index);
                default -> NONE;
            };
        }
        return next;
    }

    /**
     * Returns the number of a glyph in a list of a rule.
     *
     * @param rule The offset of the rule.
     * @param list The offset of the place of the list in the rule.
     * @param index The glyph.
     * @return The number, {@link GlyphSet#NOT_COVERED} if not in the list.
     */
    private int find(int rule, int list, int index)
    {
        final int glyph = getBuffer().get(index, ShapeBuffer.GLYPH);
        return GlyphSet.getCoverage(getData(), rule + getData().getUnsigned(rule + list), glyph);
    }

    /**
     * Adds a value to the place of a glyph.
     *
     * @param offset The offset of the value.
     * @param kind The kind of the value.
     * @param index The glyph.
     */
    private void addValue(int offset, int kind, int index)
    {
        final FontData data = getData();
        final ShapeBuffer buffer = getBuffer();
        int place = offset;
        if ((kind & HAS_X) != 0)
        {
            buffer.increase(index, ShapeBuffer.X, data.getSigned(place));
            place += 2;
        }
        if ((kind & HAS_Y) != 0)
        {
            buffer.increase(index, ShapeBuffer.Y, data.getSigned(place));
            place += 2;
        }
        if ((kind & HAS_ADVANCE) != 0)
        {
            buffer.increase(index, ShapeBuffer.ADVANCE, data.getSigned(place));
        }
    }

    /**
     * Applies the place of a glyph.
     *
     * @param rule The offset of the rule.
     * @param item The number of the glyph in the rule.
     * @param index The glyph.
     * @return The glyph to go on with.
     */
    private int applySingle(int rule, int item, int index)
    {
        final FontData data = getData();
        final int kind = data.getUnsigned(rule + VALUE_KIND);
        final boolean same = data.getUnsigned(rule) == 1;
        addValue(same ? rule + VALUE : rule + VALUES + item * Integer.bitCount(kind) * 2, kind, index);
        return index + 1;
    }

    /**
     * Applies the distance between two glyphs.
     *
     * @param rule The offset of the rule.
     * @param index The first glyph.
     * @return The glyph to go on with.
     */
    private int applyPair(int rule, int index)
    {
        final FontData data = getData();
        final ShapeBuffer buffer = getBuffer();
        final int second = getMatcher().walk(index, 1, false, ShapeMatcher.ANY, 0, 0);
        int next = NONE;
        if (second != ShapeMatcher.NONE)
        {
            final PairRule pair = pairs[Arrays.binarySearch(places, rule)];
            final int position = pair.find(buffer.get(index, ShapeBuffer.GLYPH),
                                           buffer.get(second, ShapeBuffer.GLYPH));
            if (position >= 0)
            {
                final int kind = data.getUnsigned(rule + VALUE_KIND);
                final int secondKind = data.getUnsigned(rule + SECOND_KIND);
                addValue(rule + position, kind, index);
                addValue(rule + position + Integer.bitCount(kind) * 2, secondKind, second);
                next = secondKind == 0 ? second : second + 1;
            }
        }
        return next;
    }

    /**
     * Applies the place of a letter written after another one: it starts where the other one ends.
     *
     * @param lookup The lookup.
     * @param rule The offset of the rule.
     * @param item The number of the glyph in the rule.
     * @param index The second letter.
     * @return The glyph to go on with.
     */
    private int applyCursive(ShapeLookup lookup, int rule, int item, int index)
    {
        final FontData data = getData();
        final int entry = data.getUnsigned(rule + ANCHORS + item * ANCHOR_PAIR);
        final int before = entry == 0 ? ShapeMatcher.NONE
                                      : getMatcher().walk(index, -1, false, ShapeMatcher.ANY, 0, 0);
        final int other = before == ShapeMatcher.NONE ? GlyphSet.NOT_COVERED : find(rule, 2, before);
        final int exit = other == GlyphSet.NOT_COVERED ? 0
                                                       : data.getUnsigned(rule + ANCHORS + other * ANCHOR_PAIR + 2);
        int next = NONE;
        if (exit != 0)
        {
            linkAdvances(before, data.getSigned(rule + exit + 2), index, data.getSigned(rule + entry + 2));
            final int rise = data.getSigned(rule + entry + ANCHOR_Y) - data.getSigned(rule + exit + ANCHOR_Y);
            if ((lookup.getFlags() & ShapeLookup.RIGHT_TO_LEFT) == 0)
            {
                link(index, before, -rise);
            }
            else
            {
                link(before, index, rise);
            }
            next = index + 1;
        }
        return next;
    }

    /**
     * Puts the end of a letter at the start of the next one.
     *
     * @param first The first letter.
     * @param exit The horizontal position of its end.
     * @param second The second letter.
     * @param entry The horizontal position of its start.
     */
    private void linkAdvances(int first, int exit, int second, int entry)
    {
        final ShapeBuffer buffer = getBuffer();
        final int out = exit + buffer.get(first, ShapeBuffer.X);
        final int in = entry + buffer.get(second, ShapeBuffer.X);
        if (buffer.isRightToLeft())
        {
            buffer.increase(first, ShapeBuffer.ADVANCE, -out);
            buffer.increase(first, ShapeBuffer.X, -out);
            buffer.set(second, ShapeBuffer.ADVANCE, in);
        }
        else
        {
            buffer.set(first, ShapeBuffer.ADVANCE, out);
            buffer.increase(second, ShapeBuffer.ADVANCE, -in);
            buffer.increase(second, ShapeBuffer.X, -in);
        }
    }

    /**
     * Makes a letter follow the height of another one, and those that followed it before too.
     *
     * @param child The letter.
     * @param parent The letter followed.
     * @param rise The height of the letter over the other one.
     */
    private void link(int child, int parent, int rise)
    {
        final ShapeBuffer buffer = getBuffer();
        turn(child, parent);
        buffer.set(child, ShapeBuffer.PARENT, parent - child);
        buffer.set(child, ShapeBuffer.LINK, ShapeBuffer.CURSIVE_LINK);
        buffer.set(child, ShapeBuffer.Y, rise);
        if (buffer.get(parent, ShapeBuffer.PARENT) == child - parent)
        {
            buffer.set(parent, ShapeBuffer.PARENT, 0);
            buffer.set(parent, ShapeBuffer.Y, 0);
        }
    }

    /**
     * Turns the links that go from a letter up to the root, so that they go to the letter.
     *
     * @param start The letter.
     * @param stop The letter where the links are not turned any more.
     */
    private void turn(int start, int stop)
    {
        final ShapeBuffer buffer = getBuffer();
        int index = start;
        int chain = getCursiveParent(index);
        int rise = buffer.get(index, ShapeBuffer.Y);
        buffer.set(index, ShapeBuffer.PARENT, chain == 0 ? buffer.get(index, ShapeBuffer.PARENT) : 0);
        int count = 0;
        while (chain != 0 && index + chain != stop && count < LONGEST)
        {
            index += chain;
            final int nextChain = getCursiveParent(index);
            final int nextRise = buffer.get(index, ShapeBuffer.Y);
            buffer.set(index, ShapeBuffer.Y, -rise);
            buffer.set(index, ShapeBuffer.PARENT, -chain);
            buffer.set(index, ShapeBuffer.LINK, ShapeBuffer.CURSIVE_LINK);
            chain = nextChain;
            rise = nextRise;
            count++;
        }
    }

    /**
     * Returns the link of a letter to another one.
     *
     * @param index The letter.
     * @return The distance to the other letter, {@code 0} for none.
     */
    private int getCursiveParent(int index)
    {
        final boolean cursive = getBuffer().get(index, ShapeBuffer.LINK) == ShapeBuffer.CURSIVE_LINK;
        return cursive ? getBuffer().get(index, ShapeBuffer.PARENT) : 0;
    }

    /**
     * Tells whether marks may be put on a glyph: of several glyphs that took the place of one, only the first one.
     *
     * @param index The glyph.
     * @return {@code true} if they may.
     */
    private boolean isLetter(int index)
    {
        final ShapeBuffer buffer = getBuffer();
        final int component = buffer.get(index, ShapeBuffer.COMPONENT);
        boolean letter = !buffer.has(index, ShapeBuffer.MULTIPLIED) || component == 0 || index == 0;
        if (!letter)
        {
            final int before = index - 1;
            letter = buffer.get(before, ShapeBuffer.KIND) == GlyphClasses.MARK
                     || !buffer.has(before, ShapeBuffer.MULTIPLIED)
                     || buffer.get(before, ShapeBuffer.LIGATURE) != buffer.get(index, ShapeBuffer.LIGATURE)
                     || buffer.get(before, ShapeBuffer.COMPONENT) + 1 != component;
        }
        return letter;
    }

    /**
     * Finds the letter of a mark.
     *
     * @param rule The offset of the rule.
     * @param index The mark.
     * @return The letter, {@link ShapeMatcher#NONE} if there is none.
     */
    private int findLetter(int rule, int index)
    {
        getMatcher().setFlags(ShapeLookup.IGNORE_MARKS, 0);
        int letter = getMatcher().walk(index, -1, false, ShapeMatcher.ANY, 0, 0);
        while (letter != ShapeMatcher.NONE
               && !isLetter(letter)
               && find(rule, LETTERS, letter) == GlyphSet.NOT_COVERED)
        {
            letter = getMatcher().walk(letter, -1, false, ShapeMatcher.ANY, 0, 0);
        }
        return letter;
    }

    /**
     * Applies the place of a mark on a letter.
     *
     * @param rule The offset of the rule.
     * @param item The number of the mark in the rule.
     * @param index The mark.
     * @param ligature {@code true} if the letter is a ligature, whose letters have their own anchors.
     * @return The glyph to go on with.
     */
    private int applyOnLetter(int rule, int item, int index, boolean ligature)
    {
        final FontData data = getData();
        final int letter = findLetter(rule, index);
        final int found = letter == ShapeMatcher.NONE ? GlyphSet.NOT_COVERED : find(rule, LETTERS, letter);
        int next = NONE;
        if (found != GlyphSet.NOT_COVERED)
        {
            final int anchors = rule + data.getUnsigned(rule + LETTER_ANCHORS);
            if (ligature)
            {
                final int letters = anchors + data.getUnsigned(anchors + 2 + found * 2);
                final int count = data.getUnsigned(letters);
                final int component = getComponent(index, letter, count);
                next = count == 0 ? NONE : attach(rule, item, index, letter, letters, component);
            }
            else
            {
                next = attach(rule, item, index, letter, anchors, found);
            }
        }
        return next;
    }

    /**
     * Returns the letter of a ligature that a mark is on: the one it was on before, else the last one.
     *
     * @param mark The mark.
     * @param ligature The ligature.
     * @param count The number of letters.
     * @return The letter, from {@code 0}.
     */
    private int getComponent(int mark, int ligature, int count)
    {
        final ShapeBuffer buffer = getBuffer();
        final int number = buffer.get(ligature, ShapeBuffer.LIGATURE);
        final int component = buffer.get(mark, ShapeBuffer.COMPONENT);
        final boolean known = number != 0 && number == buffer.get(mark, ShapeBuffer.LIGATURE) && component > 0;
        return known ? Math.min(count, component) - 1 : count - 1;
    }

    /**
     * Applies the place of a mark on another mark.
     *
     * @param lookup The lookup.
     * @param rule The offset of the rule.
     * @param item The number of the mark in the rule.
     * @param index The mark.
     * @return The glyph to go on with.
     */
    private int applyOnMark(ShapeLookup lookup, int rule, int item, int index)
    {
        final FontData data = getData();
        getMatcher().setFlags(lookup.getFlags() & ~ShapeLookup.IGNORED, lookup.getSet());
        final int other = getMatcher().walk(index, -1, false, ShapeMatcher.ANY, 0, 0);
        int next = NONE;
        if (other != ShapeMatcher.NONE && isSameLetter(index, other))
        {
            final int found = find(rule, LETTERS, other);
            if (found != GlyphSet.NOT_COVERED)
            {
                next = attach(rule, item, index, other, rule + data.getUnsigned(rule + LETTER_ANCHORS), found);
            }
        }
        return next;
    }

    /**
     * Tells whether two glyphs are marks on the same letter.
     *
     * @param mark The second mark.
     * @param other The glyph before it.
     * @return {@code true} if they are.
     */
    private boolean isSameLetter(int mark, int other)
    {
        final ShapeBuffer buffer = getBuffer();
        final int ligature = buffer.get(mark, ShapeBuffer.LIGATURE);
        final int otherLigature = buffer.get(other, ShapeBuffer.LIGATURE);
        final int component = buffer.get(mark, ShapeBuffer.COMPONENT);
        final int otherComponent = buffer.get(other, ShapeBuffer.COMPONENT);
        final boolean same;
        if (ligature == otherLigature)
        {
            same = ligature == 0 || component == otherComponent;
        }
        else
        {
            same = ligature > 0 && component == 0 || otherLigature > 0 && otherComponent == 0;
        }
        return same && buffer.get(other, ShapeBuffer.KIND) == GlyphClasses.MARK;
    }

    /**
     * Puts a mark on a glyph.
     *
     * @param rule The offset of the rule.
     * @param item The number of the mark in the rule.
     * @param mark The mark.
     * @param letter The glyph.
     * @param anchors The offset of the anchors of the glyphs.
     * @param row The number of the glyph in the anchors.
     * @return The glyph to go on with, {@link #NONE} if the glyph has no anchor for this mark.
     */
    private int attach(int rule, int item, int mark, int letter, int anchors, int row)
    {
        final FontData data = getData();
        final int marks = rule + data.getUnsigned(rule + MARKS);
        final int entry = marks + 2 + item * MARK;
        final int column = data.getUnsigned(entry);
        final int place = row * data.getUnsigned(rule + CLASS_COUNT) + column;
        final int offset = row < data.getUnsigned(anchors) ? data.getUnsigned(anchors + 2 + place * 2) : 0;
        int next = NONE;
        if (offset != 0)
        {
            final ShapeBuffer buffer = getBuffer();
            final int anchor = anchors + offset;
            final int own = marks + data.getUnsigned(entry + 2);
            buffer.set(mark, ShapeBuffer.X, data.getSigned(anchor + 2) - data.getSigned(own + 2));
            buffer.set(mark,
                       ShapeBuffer.Y,
                       getHeight(letter) + data.getSigned(anchor + ANCHOR_Y) - data.getSigned(own + ANCHOR_Y));
            buffer.set(mark, ShapeBuffer.LINK, ShapeBuffer.MARK_LINK);
            buffer.set(mark, ShapeBuffer.PARENT, letter - mark);
            next = mark + 1;
        }
        return next;
    }

    /**
     * Returns the height of a glyph, with the ones of the letters it is joined to.
     *
     * @param letter The glyph.
     * @return The height, in units of the font.
     */
    private int getHeight(int letter)
    {
        final ShapeBuffer buffer = getBuffer();
        int index = letter;
        int height = buffer.get(index, ShapeBuffer.Y);
        int chain = getCursiveParent(index);
        for (int count = 0; chain != 0 && count < LONGEST; count++)
        {
            index += chain;
            height += buffer.get(index, ShapeBuffer.Y);
            chain = getCursiveParent(index);
        }
        return height;
    }
}
