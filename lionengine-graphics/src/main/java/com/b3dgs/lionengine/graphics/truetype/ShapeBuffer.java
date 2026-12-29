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
 * The glyphs of a text while they are shaped: a table of one row per glyph, in the order of the text, whose columns are
 * the constants of this class. The rows are kept between two texts.
 */
final class ShapeBuffer
{
    /** Column: the character the glyph comes from. */
    static final int CODE = 0;
    /** Column: the glyph. */
    static final int GLYPH = 1;
    /** Column: the index in the text of the first character the glyph comes from. */
    static final int CLUSTER = 2;
    /** Column: the features the glyph takes, one bit each. */
    static final int MASK = 3;
    /** Column: the kind of the glyph, of {@link GlyphClasses}. */
    static final int KIND = 4;
    /** Column: the group of the glyph among the marks. */
    static final int GROUP = 5;
    /** Column: the ligature the glyph is in or the mark is on, {@code 0} for none. */
    static final int LIGATURE = 6;
    /** Column: the letter of the ligature the mark is on, from {@code 1}, {@code 0} for the ligature itself. */
    static final int COMPONENT = 7;
    /** Column: the number of letters of a ligature. */
    static final int PARTS = 8;
    /** Column: the class of the character, whose meaning is the one of the script. */
    static final int CATEGORY = 9;
    /** Column: the place of the character in its syllable. */
    static final int PLACE = 10;
    /** Column: the syllable, {@code 0} for none. */
    static final int SYLLABLE = 11;
    /** Column: what was done to the glyph, of {@link #SUBSTITUTED}, {@link #LIGATED} and {@link #MULTIPLIED}. */
    static final int CHANGES = 12;
    /** Column: the advance, in units of the font. */
    static final int ADVANCE = 13;
    /** Column: the horizontal offset, in units of the font. */
    static final int X = 14;
    /** Column: the vertical offset, in units of the font, Y up. */
    static final int Y = 15;
    /** Column: the distance to the glyph this one is attached to, {@code 0} for none. */
    static final int PARENT = 16;
    /** Column: the way the glyph is attached, of {@link #MARK_LINK} and {@link #CURSIVE_LINK}. */
    static final int LINK = 17;

    /** Change: the glyph took the place of another one. */
    static final int SUBSTITUTED = 1;
    /** Change: the glyph took the place of several ones. */
    static final int LIGATED = 2;
    /** Change: the glyph is one of several that took the place of one. */
    static final int MULTIPLIED = 4;
    /** Link: a mark on its letter. */
    static final int MARK_LINK = 1;
    /** Link: a letter to the next one. */
    static final int CURSIVE_LINK = 2;

    /** Character that forbids two letters to join. */
    static final int NON_JOINER = 0x200C;
    /** Character that makes a letter join. */
    static final int JOINER = 0x200D;

    /** Number of columns. */
    private static final int COLUMNS = 18;
    /** Rows allocated at first. */
    private static final int CAPACITY = 64;
    /** Most rows for one character, so that a damaged font does not fill the memory. */
    private static final int GROWTH = 32;

    /** The rows. */
    private int[] values = new int[CAPACITY * COLUMNS];
    /** A row being moved. */
    private final int[] moved = new int[COLUMNS];
    /** The number of rows. */
    private int length;
    /** The most rows of this text. */
    private int limit;
    /** The last ligature made. */
    private int lastLigature;
    /** {@code true} for a text drawn from right to left. */
    private boolean rightToLeft;

    /**
     * Creates an empty buffer.
     */
    ShapeBuffer()
    {
        super();
    }

    /**
     * Removes the rows.
     *
     * @param rightToLeft {@code true} for a text drawn from right to left.
     */
    void clear(boolean rightToLeft)
    {
        this.rightToLeft = rightToLeft;
        length = 0;
        limit = CAPACITY;
        lastLigature = 0;
    }

    /**
     * Adds a row for a character.
     *
     * @param code The character.
     * @param cluster Its index in the text.
     */
    void add(int code, int cluster)
    {
        final int row = length * COLUMNS;
        if (row == values.length)
        {
            values = Arrays.copyOf(values, row * 2);
        }
        Arrays.fill(values, row, row + COLUMNS, 0);
        values[row + CODE] = code;
        values[row + CLUSTER] = cluster;
        values[row + MASK] = 1;
        values[row + PARTS] = 1;
        length++;
        limit += GROWTH;
    }

    /**
     * Returns the number of rows.
     *
     * @return The number of glyphs.
     */
    int getLength()
    {
        return length;
    }

    /**
     * Tells the direction of the text.
     *
     * @return {@code true} from right to left.
     */
    boolean isRightToLeft()
    {
        return rightToLeft;
    }

    /**
     * Returns a value.
     *
     * @param index The row.
     * @param column The column.
     * @return The value.
     */
    int get(int index, int column)
    {
        return values[index * COLUMNS + column];
    }

    /**
     * Changes a value.
     *
     * @param index The row.
     * @param column The column.
     * @param value The value.
     */
    void set(int index, int column, int value)
    {
        values[index * COLUMNS + column] = value;
    }

    /**
     * Adds to a value.
     *
     * @param index The row.
     * @param column The column.
     * @param value The value added.
     */
    void increase(int index, int column, int value)
    {
        values[index * COLUMNS + column] += value;
    }

    /**
     * Tells whether a glyph has a change.
     *
     * @param index The row.
     * @param change The change.
     * @return {@code true} if it has.
     */
    boolean has(int index, int change)
    {
        return (values[index * COLUMNS + CHANGES] & change) != 0;
    }

    /**
     * Puts copies of a row after it, unless the text is already far longer than its characters.
     *
     * @param index The row.
     * @param copies The number of copies.
     * @return {@code true} if they were added.
     */
    boolean repeat(int index, int copies)
    {
        final boolean fits = length + copies <= limit;
        if (fits)
        {
            final int size = (length + copies) * COLUMNS;
            if (size > values.length)
            {
                values = Arrays.copyOf(values, Math.max(size, values.length * 2));
            }
            final int next = (index + 1) * COLUMNS;
            System.arraycopy(values, next, values, next + copies * COLUMNS, length * COLUMNS - next);
            for (int i = 0; i < copies; i++)
            {
                System.arraycopy(values, index * COLUMNS, values, next + i * COLUMNS, COLUMNS);
            }
            length += copies;
        }
        return fits;
    }

    /**
     * Removes a row.
     *
     * @param index The row.
     */
    void remove(int index)
    {
        final int next = (index + 1) * COLUMNS;
        System.arraycopy(values, next, values, index * COLUMNS, length * COLUMNS - next);
        length--;
    }

    /**
     * Moves a row, those between the two places taking one step the other way.
     *
     * @param from The row.
     * @param to The place it takes.
     */
    void move(int from, int to)
    {
        final int source = from * COLUMNS;
        final int target = to * COLUMNS;
        System.arraycopy(values, source, moved, 0, COLUMNS);
        if (from < to)
        {
            System.arraycopy(values, source + COLUMNS, values, source, target - source);
        }
        else
        {
            System.arraycopy(values, target, values, target + COLUMNS, source - target);
        }
        System.arraycopy(moved, 0, values, target, COLUMNS);
    }

    /**
     * Sorts rows by a column, those with the same value keeping their order.
     *
     * @param start The first row.
     * @param end The row after the last one.
     * @param column The column.
     */
    void sort(int start, int end, int column)
    {
        for (int i = start + 1; i < end; i++)
        {
            final int value = get(i, column);
            int place = i;
            while (place > start && get(place - 1, column) > value)
            {
                place--;
            }
            if (place < i)
            {
                move(i, place);
            }
        }
    }

    /**
     * Makes glyphs one piece of the text, with those that already come from the same characters.
     *
     * @param start The first row.
     * @param end The row after the last one.
     */
    void merge(int start, int end)
    {
        if (end - start > 1)
        {
            int first = start;
            int last = end;
            while (first > 0 && get(first - 1, CLUSTER) == get(start, CLUSTER))
            {
                first--;
            }
            while (last < length && get(last, CLUSTER) == get(end - 1, CLUSTER))
            {
                last++;
            }
            int cluster = Integer.MAX_VALUE;
            for (int i = first; i < last; i++)
            {
                cluster = Math.min(cluster, get(i, CLUSTER));
            }
            for (int i = first; i < last; i++)
            {
                set(i, CLUSTER, cluster);
            }
        }
    }

    /**
     * Returns the number of a new ligature.
     *
     * @return The number, positive.
     */
    int createLigature()
    {
        lastLigature++;
        return lastLigature;
    }
}
