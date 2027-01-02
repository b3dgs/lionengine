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
package com.b3dgs.lionengine.showcase.demos;

import com.b3dgs.lionengine.showcase.GameStrings;

/**
 * The live values a demo tells, one line each under its title. A line is written again only when its value or the
 * language changes.
 *
 * @since 11.0.0
 */
public final class Report
{
    /** Number of lines. */
    public static final int LINE_COUNT = 4;
    /** Prefix of the keys of the lines in the strings files. */
    private static final String PREFIX = "value.";
    /** What the key of the text of a word starts with. */
    private static final String WORD = "word.";

    /** The texts of the player. */
    private final GameStrings strings;
    /** The line of each row, empty for none. */
    private final StringBuilder[] lines = new StringBuilder[LINE_COUNT];
    /** The name of each row, {@code null} for none. */
    private final String[] names = new String[LINE_COUNT];
    /** The key of each row in the strings files. */
    private final String[] keys = new String[LINE_COUNT];
    /** The number of each row, kept so that a number that changes at each step allocates nothing. */
    private final StringBuilder[] numbers = new StringBuilder[LINE_COUNT];
    /** What the text of each row is given. */
    private final CharSequence[][] arguments = new CharSequence[LINE_COUNT][1];
    /** The value of each row. */
    private final long[] values = new long[LINE_COUNT];
    /** The revision of the texts of each row. */
    private final int[] revisions = new int[LINE_COUNT];

    /**
     * Creates a report without a line.
     *
     * @param strings The texts of the player.
     */
    public Report(GameStrings strings)
    {
        this.strings = strings;
        for (int i = 0; i < LINE_COUNT; i++)
        {
            lines[i] = new StringBuilder();
            numbers[i] = new StringBuilder();
        }
    }

    /**
     * Tells a whole number.
     *
     * @param row The row.
     * @param name The name of the line in the strings files, without its prefix.
     * @param value The value.
     */
    public void set(int row, String name, long value)
    {
        if (needs(row, name, value))
        {
            numbers[row].setLength(0);
            numbers[row].append(value);
            arguments[row][0] = numbers[row];
            strings.append(lines[row], keys[row], arguments[row]);
        }
    }

    /**
     * Tells a word.
     *
     * @param row The row.
     * @param name The name of the line in the strings files, without its prefix.
     * @param word The name of the word in the strings files, without its prefix.
     */
    public void set(int row, String name, String word)
    {
        if (needs(row, name, word.hashCode()))
        {
            arguments[row][0] = strings.get(WORD + word);
            strings.append(lines[row], keys[row], arguments[row]);
        }
    }

    /**
     * Checks if a row changes, and empties it then.
     *
     * @param row The row.
     * @param name The name of the line.
     * @param value What its value is known by.
     * @return {@code true} if the line must be written.
     */
    private boolean needs(int row, String name, long value)
    {
        final boolean needed = !name.equals(names[row])
                               || values[row] != value
                               || revisions[row] != strings.getRevision();
        if (needed)
        {
            if (!name.equals(names[row]))
            {
                names[row] = name;
                keys[row] = PREFIX + name;
            }
            values[row] = value;
            revisions[row] = strings.getRevision();
            lines[row].setLength(0);
        }
        return needed;
    }

    /**
     * Returns whether a row tells something.
     *
     * @param row The row.
     * @return {@code true} once it was given a number or a word.
     */
    public boolean isTold(int row)
    {
        return names[row] != null;
    }

    /**
     * Returns a line.
     *
     * @param row The row.
     * @return The line, empty for none.
     */
    public CharSequence get(int row)
    {
        return lines[row];
    }
}
