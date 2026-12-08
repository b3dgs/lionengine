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
package com.b3dgs.lionengine.testsupport;

import java.util.Arrays;

import com.b3dgs.lionengine.render.LineTable;

/**
 * Copy of a {@link LineTable} as it was when a frame was presented to the {@link RecordingBackend}: the table of an
 * entry drawn through one, or of a line-scroll stage (ADR-0256, REQ-FLOOR-002, REQ-RASTER-002).
 *
 * <p>
 * Immutable, and equal to another copy of the same values: a test compares it with the copy of the table it expects
 * ({@link #of(LineTable)}).
 * </p>
 *
 * @since 11.0.0
 */
public final class RecordedLineTable
{
    /**
     * Copies a line table.
     *
     * @param table The table (never {@code null}).
     * @return The copy.
     * @throws IllegalArgumentException If {@code table} is {@code null}.
     */
    public static RecordedLineTable of(LineTable table)
    {
        if (table == null)
        {
            throw new IllegalArgumentException("Line table must not be null");
        }
        return new RecordedLineTable(table);
    }

    /** Source rows by line. */
    private final int[] rows;
    /** Starts by line. */
    private final int[] starts;
    /** Steps by line. */
    private final int[] steps;

    /**
     * Copies a line table.
     *
     * @param table The table.
     */
    private RecordedLineTable(LineTable table)
    {
        final int lines = table.getLineCount();
        rows = new int[lines];
        starts = new int[lines];
        steps = new int[lines];
        for (int line = 0; line < lines; line++)
        {
            rows[line] = table.getSourceRow(line);
            starts[line] = table.getStart(line);
            steps[line] = table.getStep(line);
        }
    }

    /**
     * Returns the number of lines.
     *
     * @return The number of lines of the table.
     */
    public int getLineCount()
    {
        return rows.length;
    }

    /**
     * Returns the source row of a line.
     *
     * @param line The line, in {@code [0, getLineCount())}.
     * @return The row of the source the line shows.
     * @throws IndexOutOfBoundsException If {@code line} is outside the table.
     */
    public int getSourceRow(int line)
    {
        return rows[line];
    }

    /**
     * Returns the position of the first pixel of a line.
     *
     * @param line The line, in {@code [0, getLineCount())}.
     * @return The position, in {@code 1 / LineTable.ONE} of a source pixel.
     * @throws IndexOutOfBoundsException If {@code line} is outside the table.
     */
    public int getStart(int line)
    {
        return starts[line];
    }

    /**
     * Returns the step of a line from a pixel to the next.
     *
     * @param line The line, in {@code [0, getLineCount())}.
     * @return The step, in {@code 1 / LineTable.ONE} of a source pixel.
     * @throws IndexOutOfBoundsException If {@code line} is outside the table.
     */
    public int getStep(int line)
    {
        return steps[line];
    }

    @Override
    public boolean equals(Object object)
    {
        return object instanceof final RecordedLineTable other
               && Arrays.equals(rows, other.rows)
               && Arrays.equals(starts, other.starts)
               && Arrays.equals(steps, other.steps);
    }

    @Override
    public int hashCode()
    {
        return Arrays.hashCode(rows) * 31 * 31 + Arrays.hashCode(starts) * 31 + Arrays.hashCode(steps);
    }

    @Override
    public String toString()
    {
        return "RecordedLineTable[lines=" + rows.length + ']';
    }
}
