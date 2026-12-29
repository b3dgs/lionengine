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
 * Rules of the bidirectional algorithm about the characters of one level that follow each other: the digits (W1 to W7),
 * the brackets (N0), the neutral characters (N1, N2) and the levels they end with (I1, I2).
 */
final class BidiRules
{
    /** Class of each character of the sequence, changed by the rules. */
    private byte[] types;
    /** The brackets of the sequence. */
    private final BidiBrackets brackets = new BidiBrackets();
    /** Number of characters of the sequence. */
    private int size;
    /** Class of the direction of the level of the sequence. */
    private int inner;
    /** Class before the sequence. */
    private int before;
    /** Class after the sequence. */
    private int after;

    /**
     * Creates the rules.
     *
     * @param capacity The number of characters.
     */
    BidiRules(int capacity)
    {
        super();
        grow(capacity);
    }

    /**
     * Makes room for a paragraph.
     *
     * @param capacity The number of characters.
     */
    void grow(int capacity)
    {
        types = new byte[capacity];
        brackets.grow(capacity);
    }

    /**
     * Returns the direction of a level.
     *
     * @param level The level.
     * @return Its class.
     */
    private static int getDirection(int level)
    {
        return level % 2 == 0 ? BidiClasses.L : BidiClasses.R;
    }

    /**
     * Applies the rules to a sequence and sets the level of its characters.
     *
     * @param text The text.
     * @param start The first index of the paragraph.
     * @param parts The classes and the levels of the paragraph.
     * @param sequence The characters.
     * @param count Their number.
     */
    void apply(CharSequence text, int start, BidiParts parts, int[] sequence, int count)
    {
        size = count;
        for (int i = 0; i < count; i++)
        {
            types[i] = (byte) parts.getType(sequence[i]);
        }
        final int level = parts.getLevel(sequence[0]);
        final int last = sequence[count - 1];
        final int next = parts.getNext(last, parts.getEnd());
        final boolean open = next < 0 || BidiParts.isIsolate(parts.getOriginal(last))
                                         && parts.getOriginal(last) != BidiClasses.PDI;
        inner = getDirection(level);
        before = getDirection(Math.max(level, parts.getLevelBefore(sequence[0])));
        after = getDirection(Math.max(level, open ? parts.getBase() : parts.getLevel(next)));

        resolveMarks();
        resolveDigits();
        resolveSeparators();
        resolveSigns();
        resolveOthers();
        brackets.apply(text, start, parts, sequence, this);
        resolveNeutrals();
        for (int i = 0; i < count; i++)
        {
            parts.setResult(sequence[i], getLevel(level, types[i]));
        }
    }

    /**
     * Returns the level a character ends with.
     *
     * @param level The level of the sequence.
     * @param type The class of the character.
     * @return Its level.
     */
    private static int getLevel(int level, int type)
    {
        final int added;
        if (level % 2 != 0)
        {
            added = type == BidiClasses.R ? 0 : 1;
        }
        else if (type == BidiClasses.L)
        {
            added = 0;
        }
        else
        {
            added = type == BidiClasses.R ? 1 : 2;
        }
        return level + added;
    }

    /**
     * Gives a mark the class of its letter (W1).
     */
    private void resolveMarks()
    {
        int previous = before;
        for (int i = 0; i < size; i++)
        {
            if (types[i] == BidiClasses.NSM)
            {
                types[i] = (byte) (BidiParts.isIsolate(previous) ? BidiClasses.ON : previous);
            }
            previous = types[i];
        }
    }

    /**
     * Makes the digits after an Arabic letter Arabic ones, and the Arabic letters right-to-left ones (W2, W3).
     */
    private void resolveDigits()
    {
        int strong = before;
        for (int i = 0; i < size; i++)
        {
            final int type = types[i];
            if (type <= BidiClasses.AL)
            {
                strong = type;
            }
            if (type == BidiClasses.EN && strong == BidiClasses.AL)
            {
                types[i] = BidiClasses.AN;
            }
            else if (type == BidiClasses.AL)
            {
                types[i] = BidiClasses.R;
            }
        }
    }

    /**
     * Joins the sign between two digits to them (W4).
     */
    private void resolveSeparators()
    {
        for (int i = 1; i < size - 1; i++)
        {
            final int left = types[i - 1];
            final boolean common = types[i] == BidiClasses.CS;
            final boolean european = left == BidiClasses.EN && (common || types[i] == BidiClasses.ES);
            final boolean arabic = left == BidiClasses.AN && common;
            if (left == types[i + 1] && (european || arabic))
            {
                types[i] = (byte) left;
            }
        }
    }

    /**
     * Joins the marks beside the digits to them, and makes the other signs neutral (W5, W6).
     */
    private void resolveSigns()
    {
        int i = 0;
        while (i < size)
        {
            int end = i + 1;
            if (types[i] == BidiClasses.ET)
            {
                end = getEnd(i);
                final boolean left = i > 0 && types[i - 1] == BidiClasses.EN;
                final boolean right = end < size && types[end] == BidiClasses.EN;
                set(i, end, left || right ? BidiClasses.EN : BidiClasses.ON);
            }
            else if (types[i] == BidiClasses.ES || types[i] == BidiClasses.CS)
            {
                types[i] = BidiClasses.ON;
            }
            i = end;
        }
    }

    /**
     * Returns the end of the characters of the same class as one.
     *
     * @param index The first one.
     * @return The index after the last one.
     */
    private int getEnd(int index)
    {
        int end = index;
        while (end < size && types[end] == types[index])
        {
            end++;
        }
        return end;
    }

    /**
     * Sets a class.
     *
     * @param first The first character.
     * @param last The index after the last one.
     * @param type The class.
     */
    private void set(int first, int last, int type)
    {
        for (int i = first; i < last; i++)
        {
            types[i] = (byte) type;
        }
    }

    /**
     * Makes the digits after a left-to-right letter part of it (W7).
     */
    private void resolveOthers()
    {
        int strong = before;
        for (int i = 0; i < size; i++)
        {
            if (types[i] <= BidiClasses.R)
            {
                strong = types[i];
            }
            else if (types[i] == BidiClasses.EN && strong == BidiClasses.L)
            {
                types[i] = BidiClasses.L;
            }
        }
    }

    /**
     * Gives the neutral characters the direction of the letters on both sides, else the one of the level (N1, N2).
     */
    private void resolveNeutrals()
    {
        int i = 0;
        while (i < size)
        {
            int end = i;
            while (end < size && getStrong(end) < 0)
            {
                end++;
            }
            if (end > i)
            {
                final int left = i > 0 ? getStrong(i - 1) : before;
                final int right = end < size ? getStrong(end) : after;
                set(i, end, left == right ? left : inner);
            }
            i = end + 1;
        }
    }

    /**
     * Returns the direction of a character, a digit being right-to-left.
     *
     * @param index The character of the sequence.
     * @return {@link BidiClasses#L}, {@link BidiClasses#R}, or {@code -1} for a neutral one.
     */
    int getStrong(int index)
    {
        return switch (types[index])
        {
            case BidiClasses.L -> BidiClasses.L;
            case BidiClasses.R, BidiClasses.EN, BidiClasses.AN -> BidiClasses.R;
            default -> -1;
        };
    }

    /**
     * Tells whether a character is still neutral.
     *
     * @param index The character of the sequence.
     * @return {@code true} if it is a neutral symbol.
     */
    boolean isNeutral(int index)
    {
        return types[index] == BidiClasses.ON;
    }

    /**
     * Sets the direction of a bracket.
     *
     * @param index The character of the sequence.
     * @param type Its class.
     */
    void setStrong(int index, int type)
    {
        types[index] = (byte) type;
    }

    /**
     * Returns the number of characters of the sequence.
     *
     * @return The number.
     */
    int getSize()
    {
        return size;
    }

    /**
     * Returns the class of the level of the sequence.
     *
     * @return {@link BidiClasses#L} or {@link BidiClasses#R}.
     */
    int getInner()
    {
        return inner;
    }

    /**
     * Returns the class before the sequence.
     *
     * @return {@link BidiClasses#L} or {@link BidiClasses#R}.
     */
    int getBefore()
    {
        return before;
    }
}
