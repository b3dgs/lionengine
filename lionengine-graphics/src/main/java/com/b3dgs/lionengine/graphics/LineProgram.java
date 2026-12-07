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
package com.b3dgs.lionengine.graphics;

import java.util.Arrays;

/**
 * Line program: which row of a {@link RasterPalette} each line of the logical frame uses (ADR-0245, REQ-RASTER-003).
 *
 * <p>
 * A program holds one row number per line of the logical frame, line {@code 0} at the top: {@link #NO_ROW} for a line
 * left with the source colors of the art, {@code 1} to {@code N} for a replacement row of the palette. It is written by
 * segments, each one overriding on its lines what the segments before it wrote: {@link #bands(int, int, int, int)} for
 * a gradient, {@link #split(int, int)} for everything below a line such as a water surface,
 * {@link #none(int, int)} for lines left as drawn, {@link #fill(int, int, int)} and {@link #set(int, int)} for any
 * other pattern. A segment may start or end outside the frame: only its lines inside it are written. A game clears and
 * writes its program every frame, from its camera and its own values, then gives it to
 * {@link LinePalette#resolve(LineProgram)}; one program may be resolved by several palettes with the same rows.
 * </p>
 *
 * <p>
 * Lines are frame lines by default. After {@link #setCameraY(int)}, the lines given to the segments are world lines,
 * in pixels, Y down: each is placed at its line minus the camera line, the world line shown by line {@code 0} of the
 * frame, so that a gradient anchored to a level scrolls with it. {@link #clear()} sets the camera line back to
 * {@code 0}.
 * </p>
 *
 * <p>
 * Nothing is allocated after the creation, and the same calls give the same rows on every platform. Not thread-safe:
 * owned by the code that writes it, on the runtime thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class LineProgram
{
    /** Row of a line left with the source colors: no replacement row. */
    public static final int NO_ROW = 0;

    /** Error message of a row that is negative. */
    private static final String ERROR_ROW = "Row negative: ";

    /**
     * Checks that a count is positive, for the tables of this package.
     *
     * @param value The count.
     * @param name The name of the count, for the message.
     * @throws IllegalArgumentException If the count is not positive.
     */
    static void checkPositive(int value, String name)
    {
        if (value <= 0)
        {
            throw new IllegalArgumentException(name + " not positive: " + value);
        }
    }

    /**
     * Returns a line clipped to the lines of a table.
     *
     * @param line The line, maybe outside the table.
     * @param lines The number of lines of the table.
     * @return The line, in {@code [0, lines]}.
     */
    static int clip(long line, int lines)
    {
        return Math.clamp(line, 0, lines);
    }

    /**
     * Checks a row.
     *
     * @param row The row.
     * @throws IllegalArgumentException If the row is negative.
     */
    private static void checkRow(int row)
    {
        if (row < 0)
        {
            throw new IllegalArgumentException(ERROR_ROW + row);
        }
    }

    /** Row of each line. */
    private final int[] rows;
    /** World line shown by line {@code 0} of the frame. */
    private int cameraY;

    /**
     * Creates a program whose every line has no row.
     *
     * @param lines The number of lines of the logical frame: its height in pixels (positive).
     * @throws IllegalArgumentException If {@code lines} is not positive.
     */
    public LineProgram(int lines)
    {
        super();

        checkPositive(lines, "Lines");
        rows = new int[lines];
    }

    /**
     * Returns the number of lines.
     *
     * @return The number of lines of the logical frame the program was created for.
     */
    public int getLineCount()
    {
        return rows.length;
    }

    /**
     * Removes the row of every line and sets the camera line back to {@code 0}. Call it before writing the segments of
     * a frame.
     */
    public void clear()
    {
        Arrays.fill(rows, NO_ROW);
        cameraY = 0;
    }

    /**
     * Sets the camera line: the lines given to the segments written from now on are world lines, each placed at its
     * line minus the camera line. With {@code 0}, the default, they are frame lines.
     *
     * @param cameraY The world line shown by line {@code 0} of the frame, in pixels, Y down.
     */
    public void setCameraY(int cameraY)
    {
        this.cameraY = cameraY;
    }

    /**
     * Returns the camera line.
     *
     * @return The world line shown by line {@code 0} of the frame, {@code 0} unless set since the last clear.
     */
    public int getCameraY()
    {
        return cameraY;
    }

    /**
     * Writes bands of lines taking successive rows, such as the steps of a vertical gradient: the band {@code i}, the
     * lines {@code startLine + i * bandHeight} (included) to {@code startLine + (i + 1) * bandHeight} (excluded), takes
     * the row {@code firstRow + i}. The lines before the first band and after the last one are left as they are.
     *
     * @param startLine The first line of the first band; may be outside the frame.
     * @param bandHeight The number of lines of each band (positive).
     * @param firstRow The row of the first band (zero or positive).
     * @param rowCount The number of bands (positive).
     * @throws IllegalArgumentException If {@code bandHeight} or {@code rowCount} is not positive, {@code firstRow} is
     *             negative, or the last row is above {@link Integer#MAX_VALUE}; nothing is written then.
     */
    public void bands(int startLine, int bandHeight, int firstRow, int rowCount)
    {
        checkPositive(bandHeight, "Band height");
        checkPositive(rowCount, "Row count");
        checkRow(firstRow);
        if ((long) firstRow + rowCount - 1 > Integer.MAX_VALUE)
        {
            throw new IllegalArgumentException("Too many rows from " + firstRow + ": " + rowCount);
        }
        final long start = (long) startLine - cameraY;
        final int from = clip(start, rows.length);
        final int to = clip(start + (long) bandHeight * rowCount, rows.length);
        for (int line = from; line < to; line++)
        {
            rows[line] = firstRow + (int) ((line - start) / bandHeight);
        }
    }

    /**
     * Writes one row from a line down to the last line of the frame, such as the colors under a water surface.
     *
     * @param line The first line taking the row; may be outside the frame.
     * @param row The row (zero or positive; {@link #NO_ROW} for none).
     * @throws IllegalArgumentException If {@code row} is negative; nothing is written then.
     */
    public void split(int line, int row)
    {
        checkRow(row);
        Arrays.fill(rows, clip((long) line - cameraY, rows.length), rows.length, row);
    }

    /**
     * Removes the row of a range of lines: they keep the source colors.
     *
     * @param fromLine The first line (included); may be outside the frame.
     * @param toLine The last line (excluded); may be outside the frame. Nothing is written when it is not after
     *            {@code fromLine}.
     */
    public void none(int fromLine, int toLine)
    {
        fill(fromLine, toLine, NO_ROW);
    }

    /**
     * Writes one row on a range of lines.
     *
     * @param fromLine The first line (included); may be outside the frame.
     * @param toLine The last line (excluded); may be outside the frame. Nothing is written when it is not after
     *            {@code fromLine}.
     * @param row The row (zero or positive; {@link #NO_ROW} for none).
     * @throws IllegalArgumentException If {@code row} is negative; nothing is written then.
     */
    public void fill(int fromLine, int toLine, int row)
    {
        checkRow(row);
        final int from = clip((long) fromLine - cameraY, rows.length);
        final int to = clip((long) toLine - cameraY, rows.length);
        if (from < to)
        {
            Arrays.fill(rows, from, to, row);
        }
    }

    /**
     * Writes the row of one line.
     *
     * @param line The line; nothing is written when it is outside the frame.
     * @param row The row (zero or positive; {@link #NO_ROW} for none).
     * @throws IllegalArgumentException If {@code row} is negative; nothing is written then.
     */
    public void set(int line, int row)
    {
        checkRow(row);
        final long placed = (long) line - cameraY;
        if (placed >= 0 && placed < rows.length)
        {
            rows[(int) placed] = row;
        }
    }

    /**
     * Returns the rows, for the package.
     *
     * @return The row of each frame line, not copied.
     */
    int[] array()
    {
        return rows;
    }

    /**
     * Returns the row of a line of the frame.
     *
     * @param line The frame line, in {@code [0, getLineCount())}, whatever the camera line.
     * @return The row, {@link #NO_ROW} for none.
     * @throws IndexOutOfBoundsException If {@code line} is outside {@code [0, getLineCount())}.
     */
    public int getRow(int line)
    {
        if (line < 0 || line >= rows.length)
        {
            throw new IndexOutOfBoundsException("Line " + line + " outside [0, " + rows.length + ')');
        }
        return rows[line];
    }
}
