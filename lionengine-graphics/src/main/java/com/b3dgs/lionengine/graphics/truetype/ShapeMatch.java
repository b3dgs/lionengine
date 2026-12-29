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

/**
 * The glyphs that a rule about a sequence was found to be about.
 */
final class ShapeMatch
{
    /** Longest sequence. */
    private static final int LONGEST = 64;
    /** The marks in between were not looked at yet. */
    private static final int UNKNOWN = 0;
    /** The ligature under the marks is looked at. */
    private static final int SEEN = 1;
    /** The ligature under the marks is skipped. */
    private static final int UNSEEN = 2;

    /** The glyphs found. */
    private final int[] positions = new int[LONGEST];
    /** Their count. */
    private int count;
    /** The glyph after the last one. */
    private int end;
    /** The number of letters of the glyphs found. */
    private int parts;
    /** What is known of the ligature under the marks. */
    private int under;

    /**
     * Creates a match without glyph.
     */
    ShapeMatch()
    {
        super();
    }

    /**
     * Finds the glyphs of a sequence.
     *
     * @param matcher The matcher.
     * @param buffer The glyphs.
     * @param index The first glyph, already compared.
     * @param sequence The rule.
     * @return {@code true} if they are all there.
     */
    boolean find(ShapeMatcher matcher, ShapeBuffer buffer, int index, ShapeSequence sequence)
    {
        count = sequence.getCount();
        positions[0] = index;
        end = index + 1;
        parts = buffer.get(index, ShapeBuffer.PARTS);
        under = UNKNOWN;
        boolean found = count <= LONGEST;
        for (int i = 1; i < count && found; i++)
        {
            final int position = matcher.walk(positions[i - 1],
                                              1,
                                              false,
                                              sequence.getTest(),
                                              sequence.getBase(),
                                              sequence.getValue(i));
            found = position != ShapeMatcher.NONE && isTogether(matcher, buffer, index, position);
            if (found)
            {
                positions[i] = position;
                parts += buffer.get(position, ShapeBuffer.PARTS);
                end = position + 1;
            }
        }
        return found;
    }

    /**
     * Tells whether a glyph may be in the sequence of the first one: marks on two letters of a ligature are not, unless
     * the lookup does not look at the ligature.
     *
     * @param matcher The matcher.
     * @param buffer The glyphs.
     * @param first The first glyph.
     * @param index The glyph.
     * @return {@code true} if it may.
     */
    private boolean isTogether(ShapeMatcher matcher, ShapeBuffer buffer, int first, int index)
    {
        final int ligature = buffer.get(first, ShapeBuffer.LIGATURE);
        final int component = buffer.get(first, ShapeBuffer.COMPONENT);
        final boolean same = ligature == buffer.get(index, ShapeBuffer.LIGATURE);
        final int other = buffer.get(index, ShapeBuffer.COMPONENT);
        final boolean together;
        if (ligature != 0 && component != 0)
        {
            together = same && component == other || isUnseen(matcher, buffer, first);
        }
        else
        {
            together = same || other == 0 || buffer.get(index, ShapeBuffer.LIGATURE) == 0;
        }
        return together;
    }

    /**
     * Tells whether the lookup skips the ligature that a mark is on.
     *
     * @param matcher The matcher.
     * @param buffer The glyphs.
     * @param mark The mark.
     * @return {@code true} if it does.
     */
    private boolean isUnseen(ShapeMatcher matcher, ShapeBuffer buffer, int mark)
    {
        if (under == UNKNOWN)
        {
            final int ligature = buffer.get(mark, ShapeBuffer.LIGATURE);
            int i = mark - 1;
            while (i >= 0
                   && buffer.get(i, ShapeBuffer.LIGATURE) == ligature
                   && buffer.get(i, ShapeBuffer.COMPONENT) != 0)
            {
                i--;
            }
            final boolean found = i >= 0 && buffer.get(i, ShapeBuffer.LIGATURE) == ligature;
            under = found && !matcher.isSeen(i) ? UNSEEN : SEEN;
        }
        return under == UNSEEN;
    }

    /**
     * Follows a change of the number of glyphs made at one of the glyphs found.
     *
     * @param slot The number of the glyph in the sequence.
     * @param change The number of glyphs added, negative for glyphs removed.
     */
    void shift(int slot, int change)
    {
        int delta = change;
        end += delta;
        if (end < positions[slot])
        {
            delta += positions[slot] - end;
            end = positions[slot];
        }
        int next = slot + 1;
        if (delta <= 0)
        {
            delta = Math.max(delta, next - count);
            next -= delta;
        }
        if (count + delta > LONGEST)
        {
            count = next;
        }
        else
        {
            System.arraycopy(positions, next, positions, next + delta, count - next);
            next += delta;
            count += delta;
            for (int i = slot + 1; i < next; i++)
            {
                positions[i] = positions[i - 1] + 1;
            }
            for (int i = next; i < count; i++)
            {
                positions[i] += delta;
            }
        }
    }

    /**
     * Returns a glyph found.
     *
     * @param slot Its number in the sequence.
     * @return The glyph.
     */
    int getPosition(int slot)
    {
        return positions[slot];
    }

    /**
     * Returns the number of glyphs found.
     *
     * @return The number of glyphs.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the glyph after the last one.
     *
     * @return The glyph.
     */
    int getEnd()
    {
        return end;
    }

    /**
     * Returns the number of letters of the glyphs found.
     *
     * @return The number of letters.
     */
    int getParts()
    {
        return parts;
    }

    @Override
    public String toString()
    {
        return Arrays.toString(Arrays.copyOf(positions, Math.min(count, LONGEST)));
    }
}
