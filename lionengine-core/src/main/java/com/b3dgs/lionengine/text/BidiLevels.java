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
package com.b3dgs.lionengine.text;

import java.util.Arrays;

import com.b3dgs.lionengine.Checks;

/**
 * Order of the characters of a paragraph that mixes directions: the bidirectional algorithm of Unicode (UAX 9), with
 * its embedded and isolated parts and its brackets.
 *
 * <p>
 * {@link #resolve} reads a paragraph; {@link #order} then gives the parts of one of its lines from left to right. The
 * same instance serves any number of paragraphs: once it has seen its longest one, nothing is allocated.
 * </p>
 *
 * <p>
 * Used by one thread at a time.
 * </p>
 *
 * @since 11.0.0
 */
public final class BidiLevels
{
    /** Characters of the first paragraph without a new array. */
    private static final int CAPACITY = 64;

    /** First character of the last paragraph in its text. */
    private int origin;
    /** Number of characters of the last paragraph. */
    private int length;
    /** The parts of the paragraph with a direction of their own. */
    private final BidiParts parts = new BidiParts(CAPACITY);
    /** The rules about the letters, the digits and the neutral characters. */
    private final BidiRules rules = new BidiRules(CAPACITY);
    /** Characters of a sequence of the paragraph. */
    private int[] sequence = new int[CAPACITY];
    /** Whether a character is in a sequence already seen. */
    private boolean[] seen = new boolean[CAPACITY];
    /** Level of each character of the last line. */
    private byte[] lineLevels = new byte[CAPACITY];
    /** First character of each part of the last line, from left to right, then the character after the last one. */
    private int[] starts = new int[CAPACITY];
    /** End of each part of the last line. */
    private int[] ends = new int[CAPACITY];
    /** Number of parts of the last line. */
    private int count;

    /**
     * Creates an order without paragraph.
     *
     * @since 11.0.0
     */
    public BidiLevels()
    {
        super();
    }

    /**
     * Tells whether the first letter of a part of a text is read from right to left.
     *
     * @param text The text.
     * @param start The first index.
     * @param end The index after the last character.
     * @return {@code true} if it is, {@code false} for another letter or without letter.
     */
    static boolean isRightToLeft(CharSequence text, int start, int end)
    {
        int depth = 0;
        int found = -1;
        int i = start;
        while (i < end && found < 0)
        {
            final int codePoint = Character.codePointAt(text, i);
            final int type = BidiClasses.get(codePoint);
            if (type >= BidiClasses.LRI && type <= BidiClasses.FSI)
            {
                depth++;
            }
            else if (type == BidiClasses.PDI)
            {
                depth = Math.max(0, depth - 1);
            }
            else if (depth == 0 && type <= BidiClasses.AL)
            {
                found = type;
            }
            i += Character.charCount(codePoint);
        }
        return found > BidiClasses.L;
    }

    /**
     * Tells whether a character has no part to play in the order of a text of left-to-right letters: a text of such
     * characters only is drawn in its order.
     *
     * @param character The character.
     * @return {@code true} if it is before the first right-to-left letter of Unicode and the marks of direction.
     * @since 11.0.0
     */
    public static boolean isPlain(char character)
    {
        return BidiClasses.isPlain(character);
    }

    /**
     * Returns the character drawn in place of another in a part read from right to left, such as the other bracket.
     *
     * @param character The character.
     * @return Its mirrored character, itself if it has none.
     * @since 11.0.0
     */
    public static char getMirror(char character)
    {
        return BidiClasses.getMirror(character);
    }

    /**
     * Reads a paragraph.
     *
     * @param text The text, not {@code null}.
     * @param start The first index of the paragraph.
     * @param end The index after its last character.
     * @param direction The direction of the paragraph, not {@code null}.
     * @throws IllegalArgumentException If an argument is {@code null}, or if the paragraph is not inside the text.
     * @since 11.0.0
     */
    public void resolve(CharSequence text, int start, int end, TextDirection direction)
    {
        Checks.notNull(text, "Text");
        Checks.notNull(direction, "Direction");
        check(start, end, 0, text.length());
        origin = start;
        length = end - start;
        count = 0;
        grow();
        final boolean right = direction == TextDirection.RIGHT_TO_LEFT
                              || direction == TextDirection.AUTO && isRightToLeft(text, start, end);
        parts.read(text, start, length, right ? 1 : 0);
        Arrays.fill(seen, 0, length, false);
        for (int i = 0; i < length; i++)
        {
            if (!seen[i] && !parts.isRemoved(i))
            {
                final int size = follow(i);
                rules.apply(text, start, parts, sequence, size);
            }
        }
        parts.fillRemoved(length);
    }

    /**
     * Checks that a part is inside another.
     *
     * @param start The first index.
     * @param end The index after the last character.
     * @param first The least first index.
     * @param last The greatest end.
     */
    private static void check(int start, int end, int first, int last)
    {
        if (start < first || end < start || end > last)
        {
            throw new IllegalArgumentException("Part outside " + first + " to " + last + ": " + start + ", " + end);
        }
    }

    /**
     * Makes room for the paragraph.
     */
    private void grow()
    {
        if (length > sequence.length)
        {
            final int size = Math.max(length, sequence.length * 2);
            sequence = new int[size];
            seen = new boolean[size];
            lineLevels = new byte[size];
            starts = new int[size];
            ends = new int[size];
            parts.grow(size);
            rules.grow(size);
        }
    }

    /**
     * Gathers the characters of one level that follow each other, past the isolated parts between them.
     *
     * @param first The first character.
     * @return The number of characters gathered.
     */
    private int follow(int first)
    {
        final int level = parts.getLevel(first);
        int size = 0;
        int current = first;
        while (current >= 0)
        {
            sequence[size] = current;
            size++;
            seen[current] = true;
            int next = parts.getNext(current, length);
            if (next >= 0 && parts.getLevel(next) != level)
            {
                next = parts.getMatch(current);
            }
            current = next;
        }
        return size;
    }

    /**
     * Tells whether the last paragraph is read from right to left.
     *
     * @return {@code true} if it is.
     * @since 11.0.0
     */
    public boolean isRightToLeft()
    {
        return parts.getBase() == 1;
    }

    /**
     * Orders the characters of a line of the last paragraph.
     *
     * @param start The first index of the line in the text.
     * @param end The index after its last character.
     * @throws IllegalArgumentException If the line is not inside the paragraph.
     * @since 11.0.0
     */
    public void order(int start, int end)
    {
        check(start, end, origin, origin + length);
        readLine(start - origin, end - origin);
        split(start - origin, end - origin);
        reverse();
    }

    /**
     * Reads the levels of a line: the spaces at its end and around its tabulations have the one of the paragraph.
     *
     * @param first The first character.
     * @param last The character after the last one.
     */
    private void readLine(int first, int last)
    {
        boolean reset = true;
        for (int i = last - 1; i >= first; i--)
        {
            final int type = parts.getOriginal(i);
            if (type == BidiClasses.S || type == BidiClasses.B)
            {
                reset = true;
            }
            else if (!parts.isRemoved(i) && type != BidiClasses.WS && !BidiParts.isIsolate(type))
            {
                reset = false;
            }
            lineLevels[i] = (byte) (reset ? parts.getBase() : parts.getResult(i));
        }
    }

    /**
     * Cuts a line into the parts of one level.
     *
     * @param first The first character.
     * @param last The character after the last one.
     */
    private void split(int first, int last)
    {
        count = 0;
        for (int i = first; i < last; i++)
        {
            if (i == first || lineLevels[i] != lineLevels[i - 1])
            {
                starts[count] = i;
                count++;
            }
            ends[count - 1] = i + 1;
        }
    }

    /**
     * Puts the parts of the line from left to right.
     */
    private void reverse()
    {
        int highest = 0;
        for (int i = 0; i < count; i++)
        {
            highest = Math.max(highest, lineLevels[starts[i]]);
        }
        for (int level = highest; level > 0; level--)
        {
            int i = 0;
            while (i < count)
            {
                int j = i;
                while (j < count && lineLevels[starts[j]] >= level)
                {
                    j++;
                }
                swap(starts, i, j - 1);
                swap(ends, i, j - 1);
                i = j + 1;
            }
        }
    }

    /**
     * Reverses a part of an array.
     *
     * @param values The array.
     * @param first The first index.
     * @param last The last index, included.
     */
    private static void swap(int[] values, int first, int last)
    {
        int i = first;
        int j = last;
        while (i < j)
        {
            final int value = values[i];
            values[i] = values[j];
            values[j] = value;
            i++;
            j--;
        }
    }

    /**
     * Returns the number of parts of the last line.
     *
     * @return The number of parts, {@code 0} for an empty line.
     * @since 11.0.0
     */
    public int getCount()
    {
        return count;
    }

    /**
     * Returns the first index of a part of the last line.
     *
     * @param part The part, from left to right, from {@code 0} to {@link #getCount()} excluded.
     * @return The index in the text.
     * @since 11.0.0
     */
    public int getStart(int part)
    {
        return origin + starts[part];
    }

    /**
     * Returns the index after the last character of a part of the last line.
     *
     * @param part The part, from left to right, from {@code 0} to {@link #getCount()} excluded.
     * @return The index in the text.
     * @since 11.0.0
     */
    public int getEnd(int part)
    {
        return origin + ends[part];
    }

    /**
     * Tells whether a part of the last line is read from right to left.
     *
     * @param part The part, from left to right, from {@code 0} to {@link #getCount()} excluded.
     * @return {@code true} if its first character is at its right.
     * @since 11.0.0
     */
    public boolean isRightToLeft(int part)
    {
        return lineLevels[starts[part]] % 2 != 0;
    }
}
