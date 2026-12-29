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
 * Walks from a glyph to the next one that a lookup looks at, and compares it with what a rule expects.
 */
final class ShapeMatcher
{
    /** Test: any glyph. */
    static final int ANY = 0;
    /** Test: one glyph. */
    static final int GLYPH = 1;
    /** Test: the glyphs of a class. */
    static final int CLASS = 2;
    /** Test: the glyphs of a list. */
    static final int COVERAGE = 3;
    /** Index of no glyph. */
    static final int NONE = -1;

    /** Flags of the group of marks looked at. */
    private static final int GROUP = 0xFF00;
    /** Shift of the group of marks looked at. */
    private static final int GROUP_SHIFT = 8;
    /** Answer: the glyph is the one expected. */
    private static final int FOUND = 0;
    /** Answer: the glyph is not looked at. */
    private static final int SKIPPED = 1;
    /** Answer: the glyph is not the one expected. */
    private static final int REFUSED = 2;

    /**
     * Tells whether a glyph passes a test.
     *
     * @param table The table of the rules.
     * @param glyph The glyph.
     * @param test The test, not {@link #ANY}.
     * @param base The offset of the classes, or the start of the offsets of the lists.
     * @param value The glyph, the class or the offset of the list.
     * @return {@code true} if it passes.
     */
    static boolean isExpected(FontData table, int glyph, int test, int base, int value)
    {
        return switch (test)
        {
            case GLYPH -> glyph == value;
            case CLASS -> GlyphSet.getClass(table, base, glyph) == value;
            default -> GlyphSet.getCoverage(table, base + value, glyph) != GlyphSet.NOT_COVERED;
        };
    }

    /** The table of the rules. */
    private final FontData table;
    /** The kinds of the glyphs. */
    private final GlyphClasses classes;
    /** The glyphs. */
    private ShapeBuffer buffer;
    /** The lookup being applied, on its own or for another one. */
    private ShapeStep step;
    /** The flags of the lookup. */
    private int flags;
    /** The set of marks of the lookup. */
    private int set;
    /** The syllable looked at, {@code 0} for the whole text. */
    private int syllable;

    /**
     * Creates a matcher.
     *
     * @param table The table of the rules.
     * @param classes The kinds of the glyphs.
     */
    ShapeMatcher(FontData table, GlyphClasses classes)
    {
        super();

        this.table = table;
        this.classes = classes;
    }

    /**
     * Starts a lookup.
     *
     * @param buffer The glyphs.
     * @param step The lookup.
     */
    void start(ShapeBuffer buffer, ShapeStep step)
    {
        this.buffer = buffer;
        this.step = step;
    }

    /**
     * Changes the glyphs skipped.
     *
     * @param flags The flags of a lookup.
     * @param set Its set of marks.
     */
    void setFlags(int flags, int set)
    {
        this.flags = flags;
        this.set = set;
    }

    /**
     * Tells whether the lookup looks at a glyph.
     *
     * @param index The glyph.
     * @return {@code false} if it is skipped.
     */
    boolean isSeen(int index)
    {
        final int kind = buffer.get(index, ShapeBuffer.KIND);
        final boolean seen;
        if ((kind & flags & ShapeLookup.IGNORED) != 0)
        {
            seen = false;
        }
        else if (kind != GlyphClasses.MARK)
        {
            seen = true;
        }
        else if ((flags & ShapeLookup.USES_SET) == 0)
        {
            final int group = (flags & GROUP) >> GROUP_SHIFT;
            seen = group == 0 || group == buffer.get(index, ShapeBuffer.GROUP);
        }
        else
        {
            seen = classes.isInSet(set, buffer.get(index, ShapeBuffer.GLYPH));
        }
        return seen;
    }

    /**
     * Tells whether a glyph is a joining character that may be skipped.
     *
     * @param index The glyph.
     * @param around {@code true} for the surroundings of a sequence.
     * @return {@code true} if it may.
     */
    private boolean isInvisible(int index, boolean around)
    {
        final int code = buffer.get(index, ShapeBuffer.CODE);
        final boolean over;
        if (code == ShapeBuffer.JOINER)
        {
            over = around || step.overJoiners();
        }
        else
        {
            over = code == ShapeBuffer.NON_JOINER && step.overNonJoiners();
        }
        return over && !buffer.has(index, ShapeBuffer.SUBSTITUTED);
    }

    /**
     * Compares a glyph with what is expected.
     *
     * @param index The glyph.
     * @param around {@code true} for the surroundings of a sequence.
     * @param test The test.
     * @param base The base of the test.
     * @param value The value of the test.
     * @return The answer.
     */
    private int compare(int index, boolean around, int test, int base, int value)
    {
        final int answer;
        if (!isSeen(index))
        {
            answer = SKIPPED;
        }
        else
        {
            final boolean invisible = isInvisible(index, around);
            final boolean taken = around || (buffer.get(index, ShapeBuffer.MASK) & step.mask()) != 0;
            final int glyph = buffer.get(index, ShapeBuffer.GLYPH);
            final boolean passes = test == ANY ? !invisible : isExpected(table, glyph, test, base, value);
            if (taken && passes)
            {
                answer = FOUND;
            }
            else
            {
                answer = invisible ? SKIPPED : REFUSED;
            }
        }
        return answer;
    }

    /**
     * Returns the next glyph the lookup looks at, if it is the one expected.
     *
     * @param from The glyph to start from, not looked at.
     * @param direction {@code 1} for the next one, {@code -1} for the previous one.
     * @param around {@code true} for the surroundings of a sequence.
     * @param test The test.
     * @param base The base of the test.
     * @param value The value of the test.
     * @return The glyph, {@link #NONE} if it is not the one expected.
     */
    int walk(int from, int direction, boolean around, int test, int base, int value)
    {
        int index = from;
        int answer = SKIPPED;
        while (answer == SKIPPED)
        {
            index += direction;
            answer = isInside(index) ? compare(index, around, test, base, value) : REFUSED;
        }
        return answer == FOUND ? index : NONE;
    }

    /**
     * Sets the glyph the rules start at, whose syllable is the one looked at.
     *
     * @param index The glyph.
     */
    void setStart(int index)
    {
        syllable = step.inSyllable() ? buffer.get(index, ShapeBuffer.SYLLABLE) : 0;
    }

    /**
     * Tells whether an index is a glyph the rules may look at.
     *
     * @param index The index.
     * @return {@code true} if it is in the text and in the syllable.
     */
    private boolean isInside(int index)
    {
        return index >= 0
               && index < buffer.getLength()
               && (syllable == 0 || buffer.get(index, ShapeBuffer.SYLLABLE) == syllable);
    }
}
