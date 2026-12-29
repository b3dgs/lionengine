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

/**
 * Rule N0 of the bidirectional algorithm: both brackets of a pair take one direction, from the letters inside them.
 */
final class BidiBrackets
{
    /** Greatest number of brackets not closed yet. */
    private static final int DEPTH = 63;
    /** Angle bracket of the technical symbols, equal to the one of the ideographs. */
    private static final char ANGLE_OLD = (char) 0x232A;
    /** Angle bracket of the ideographs. */
    private static final char ANGLE = (char) 0x3009;

    /** Closing bracket expected by each opening one. */
    private final char[] expected = new char[DEPTH];
    /** Place of each opening bracket. */
    private final int[] opened = new int[DEPTH];
    /** Closing bracket of each opening one, {@code 0} for none. */
    private int[] closings;

    /**
     * Creates the rule.
     */
    BidiBrackets()
    {
        super();
    }

    /**
     * Makes room for a paragraph.
     *
     * @param capacity The number of characters.
     */
    void grow(int capacity)
    {
        closings = new int[capacity];
    }

    /**
     * Returns a bracket without its equal one.
     *
     * @param character The bracket.
     * @return The bracket to compare.
     */
    private static char normalize(char character)
    {
        return character == ANGLE_OLD ? ANGLE : character;
    }

    /**
     * Applies the rule.
     *
     * @param text The text.
     * @param start The first index of the paragraph.
     * @param parts The classes of the paragraph.
     * @param sequence The characters of the sequence.
     * @param rules The classes of the sequence.
     */
    void apply(CharSequence text, int start, BidiParts parts, int[] sequence, BidiRules rules)
    {
        final int size = rules.getSize();
        if (findPairs(text, start, sequence, rules))
        {
            int strong = rules.getBefore();
            for (int i = 0; i < size; i++)
            {
                if (closings[i] > 0)
                {
                    final int type = getDirection(rules, i, strong);
                    set(parts, sequence, rules, i, type);
                    set(parts, sequence, rules, closings[i], type);
                }
                final int own = rules.getStrong(i);
                strong = own < 0 ? strong : own;
            }
        }
    }

    /**
     * Finds the pairs.
     *
     * @param text The text.
     * @param start The first index of the paragraph.
     * @param sequence The characters of the sequence.
     * @param rules The classes of the sequence.
     * @return {@code true} if there is at least one.
     */
    private boolean findPairs(CharSequence text, int start, int[] sequence, BidiRules rules)
    {
        int depth = 0;
        boolean found = false;
        for (int i = 0; i < rules.getSize(); i++)
        {
            closings[i] = 0;
            final char character = text.charAt(start + sequence[i]);
            final boolean neutral = depth >= 0 && rules.isNeutral(i);
            final char closing = neutral ? BidiClasses.getClosing(character) : 0;
            final int match = neutral && BidiClasses.isClosing(character) ? find(depth, normalize(character)) : -1;
            if (closing != 0)
            {
                depth = open(depth, normalize(closing), i);
            }
            else if (match >= 0)
            {
                closings[opened[match]] = i;
                depth = match;
                found = true;
            }
        }
        return found;
    }

    /**
     * Adds an opening bracket.
     *
     * @param depth The number of brackets not closed.
     * @param closing The bracket that closes it.
     * @param index Its place.
     * @return The new number, {@code -1} when there are too many: the brackets after it have no pair.
     */
    private int open(int depth, char closing, int index)
    {
        int next = -1;
        if (depth < DEPTH)
        {
            expected[depth] = closing;
            opened[depth] = index;
            next = depth + 1;
        }
        return next;
    }

    /**
     * Finds the last opening bracket of a closing one.
     *
     * @param depth The number of brackets not closed.
     * @param closing The closing bracket.
     * @return Its index, {@code -1} for none.
     */
    private int find(int depth, char closing)
    {
        int index = depth - 1;
        while (index >= 0 && expected[index] != closing)
        {
            index--;
        }
        return index;
    }

    /**
     * Returns the direction of a pair.
     *
     * @param rules The classes of the sequence.
     * @param opening The place of the opening bracket.
     * @param strong The class of the last letter before it.
     * @return The class, {@code -1} without letter inside.
     */
    private int getDirection(BidiRules rules, int opening, int strong)
    {
        final int inner = rules.getInner();
        int found = -1;
        for (int i = opening + 1; i < closings[opening] && found != inner; i++)
        {
            final int type = rules.getStrong(i);
            found = type < 0 ? found : type;
        }
        final boolean other = found >= 0 && found != inner;
        return other && strong != found ? inner : found;
    }

    /**
     * Sets the direction of a bracket and of the marks over it.
     *
     * @param parts The classes of the paragraph.
     * @param sequence The characters of the sequence.
     * @param rules The classes of the sequence.
     * @param index The place of the bracket.
     * @param type Its class, {@code -1} to leave it.
     */
    private static void set(BidiParts parts, int[] sequence, BidiRules rules, int index, int type)
    {
        int mark = index + 1;
        if (type >= 0)
        {
            rules.setStrong(index, type);
        }
        while (type >= 0 && mark < rules.getSize() && parts.getOriginal(sequence[mark]) == BidiClasses.NSM)
        {
            rules.setStrong(mark, type);
            mark++;
        }
    }
}
