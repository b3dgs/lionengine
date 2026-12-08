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
package com.b3dgs.lionengine.render;

/**
 * Table of lines: for each line drawn, the row of a source it shows, the position it starts from and the step from a
 * pixel to the next (ADR-0256, REQ-FLOOR-002, REQ-RASTER-002).
 *
 * <p>
 * Positions and steps are whole numbers of {@code 1 /} {@value #ONE} of a pixel of the source: the pixel {@code x} of a
 * line shows the source column {@code floor((start + x * step) / ONE)} of its source row; {@code x} is counted from the
 * left edge of an entry, and is the column of the logical frame for a stage, whatever its viewport. Every renderer
 * decides each pixel from these integers, computed in {@code long}, so they cannot disagree. A step of {@link #ONE}
 * with a whole start is a shift by whole pixels; a larger step shrinks the source, a smaller one enlarges it, a
 * negative one mirrors it.
 * </p>
 *
 * <p>
 * A table has two uses. Given to an entry by {@link CommandBuffer#lines(LineTable, int, WrapMode)}, its source is the
 * source rectangle of the entry: the line {@code r} is the row {@code r} drawn from the top of the entry, its source
 * row and its positions are relative to the source rectangle. Given to a stage by
 * {@link CommandBuffer#lineScroll(int, LineTable)}, its source is the logical frame drawn so far: the line {@code r} is
 * the line {@code r} of the logical frame, its source row a line of the frame and its positions columns of the frame,
 * so that a new table leaves the frame as it is in any viewport; such a table has at least the lines of the logical
 * frame.
 * </p>
 *
 * <p>
 * A new table shows each line as it is: its own row, from the position {@code 0}, with a step of {@link #ONE}. The
 * table is plain memory, created for a number of lines and written again by its owner at each frame without
 * allocation. A command buffer refers to it, without copying it, until its next {@link CommandBuffer#clear()}, and a
 * backend reads it at the present: a table given twice in a frame is drawn twice with the values it holds at the
 * present, so a table is written once per frame. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class LineTable
{
    /** One pixel of a source, the unit of the positions and of the steps being {@code 1 / ONE} of it. */
    public static final int ONE = 4096;

    /** Source rows by line. */
    private final int[] rows;
    /** Positions of the first pixel by line, in {@code 1 / ONE} of a source pixel. */
    private final int[] starts;
    /** Steps from a pixel to the next by line, in {@code 1 / ONE} of a source pixel. */
    private final int[] steps;

    /**
     * Creates a table whose lines show themselves.
     *
     * @param lines The number of lines (positive).
     * @throws IllegalArgumentException If {@code lines} is not positive.
     */
    public LineTable(int lines)
    {
        if (lines <= 0)
        {
            throw new IllegalArgumentException("Lines not positive: " + lines);
        }
        rows = new int[lines];
        starts = new int[lines];
        steps = new int[lines];
        for (int line = 0; line < lines; line++)
        {
            rows[line] = line;
            steps[line] = ONE;
        }
    }

    /**
     * Sets a line.
     *
     * @param line The line, in {@code [0, getLineCount())}.
     * @param sourceRow The row of the source the line shows; a row outside the source of an entry draws nothing, and a
     *            line outside the viewport of a stage shows its nearest line.
     * @param start The position of the first pixel of the line, in {@code 1 / ONE} of a source pixel.
     * @param step The step from a pixel to the next, in {@code 1 / ONE} of a source pixel.
     * @throws IndexOutOfBoundsException If {@code line} is outside the table.
     */
    public void set(int line, int sourceRow, int start, int step)
    {
        rows[line] = sourceRow;
        starts[line] = start;
        steps[line] = step;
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
     * @return The position, in {@code 1 / ONE} of a source pixel.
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
     * @return The step, in {@code 1 / ONE} of a source pixel.
     * @throws IndexOutOfBoundsException If {@code line} is outside the table.
     */
    public int getStep(int line)
    {
        return steps[line];
    }
}
