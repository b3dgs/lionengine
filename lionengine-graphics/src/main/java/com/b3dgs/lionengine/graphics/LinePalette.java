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

import com.b3dgs.lionengine.render.TextureStore;

/**
 * Line palette: the colors of a {@link RasterPalette} for each line of the logical frame, as a {@link LineProgram}
 * chooses them (ADR-0245, REQ-RASTER-003).
 *
 * <p>
 * The table holds {@code K} colors per line, {@code 0xRRGGBB}, {@code K} being the number of source colors of the
 * palette: on a line the program gives the row {@code r}, the colors of the row {@code r} of the palette; on a line
 * without row, the source colors themselves, so that a renderer replaces the colors of every line the same way. A
 * palette of 16 colors over 240 lines holds 3,840 values, 15 KB. A new table holds the source colors on every line.
 * </p>
 *
 * <p>
 * {@link #resolve(LineProgram)} follows a program: it writes only the lines whose row changed since the last call, and
 * tells whether a line changed, so that a frame whose program did not change costs one comparison per line and nothing
 * else. Nothing is allocated after the creation, and the same programs give the same colors on every platform.
 * </p>
 *
 * <p>
 * The table is also a resource of the texture store of the render backend (ADR-0249, REQ-RASTER-004), created over the
 * same colors ({@link TextureStore#createLinePalette(int, int, int[])}) and named by {@link #getHandle()}: a sprite or
 * a tile map given it with an {@link IndexMap} ({@link Sprite#setRaster(IndexMap, LinePalette)}) is drawn with the
 * colors of each line. A resolution that changes a line tells the store once ({@link TextureStore#update(int)}), so
 * the backend draws the new colors from the next present and uploads nothing in a frame whose program did not change.
 * Resolve before the present of the frame, never during it. Not thread-safe: owned by the code that creates it,
 * resolves it and closes it ({@link #close()}), on the runtime thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class LinePalette implements AutoCloseable
{
    /** Start of the range of an index, in the messages. */
    private static final String OUTSIDE = " outside [0, ";

    /** The texture store holding the line palette of the backend. */
    private final TextureStore textures;
    /** The palette. */
    private final RasterPalette palette;
    /** Number of colors per line. */
    private final int colorCount;
    /** Colors, {@code 0xRRGGBB}, line by line. */
    private final int[] colors;
    /** Row resolved on each line. */
    private final int[] rows;
    /** Handle of the line palette in the texture store. */
    private final int handle;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates the line palette of a palette, with the source colors on every line, and its resource in a texture
     * store, over the same colors.
     *
     * @param textures The texture store of the render backend (never {@code null}).
     * @param palette The palette (never {@code null}).
     * @param lines The number of lines of the logical frame: its height in pixels (positive).
     * @throws IllegalArgumentException If an argument is {@code null}, {@code lines} is not positive, or the table
     *             would hold more values than an array can.
     * @throws UnsupportedOperationException If the texture store holds no raster resource.
     */
    public LinePalette(TextureStore textures, RasterPalette palette, int lines)
    {
        super();

        ImageCache.checkNotNull(textures, "Texture store");
        ImageCache.checkNotNull(palette, "Palette");
        LineProgram.checkPositive(lines, "Lines");
        this.palette = palette;
        colorCount = palette.getColorCount();
        if ((long) lines * colorCount > Integer.MAX_VALUE)
        {
            throw new IllegalArgumentException("Too many lines for " + colorCount + " colors: " + lines);
        }
        colors = new int[lines * colorCount];
        rows = new int[lines];
        for (int line = 0; line < lines; line++)
        {
            palette.copyRow(LineProgram.NO_ROW, colors, line * colorCount);
        }
        this.textures = textures;
        handle = textures.createLinePalette(colorCount, lines, colors);
    }

    /**
     * Follows a program: each line whose row differs from the one resolved before takes the colors of its new row.
     *
     * @param program The program, of the same number of lines, whose rows are at most the number of replacement rows
     *            of the palette (never {@code null}).
     * @return {@code true} if the colors of at least one line changed: the texture store was then told once.
     * @throws IllegalArgumentException If {@code program} is {@code null}, has another number of lines, or gives a
     *             line a row above the rows of the palette; nothing is changed then. The resource of the texture store
     *             is released by {@link #close()} only: released another way, the store refuses the update after the
     *             lines were written.
     * @throws IllegalStateException If the line palette is closed.
     */
    public boolean resolve(LineProgram program)
    {
        checkOpen();
        ImageCache.checkNotNull(program, "Program");
        final int lines = rows.length;
        if (program.getLineCount() != lines)
        {
            throw new IllegalArgumentException("Program of " + program.getLineCount() + " lines, not " + lines);
        }
        final int rowCount = palette.getRowCount();
        final int[] programRows = program.array();
        for (int line = 0; line < lines; line++)
        {
            if (programRows[line] > rowCount)
            {
                throw new IllegalArgumentException("Row "
                                                   + programRows[line]
                                                   + " of line "
                                                   + line
                                                   + " above the "
                                                   + rowCount
                                                   + " rows of the palette");
            }
        }
        boolean changed = false;
        for (int line = 0; line < lines; line++)
        {
            final int row = programRows[line];
            if (row != rows[line])
            {
                rows[line] = row;
                palette.copyRow(row, colors, line * colorCount);
                changed = true;
            }
        }
        if (changed)
        {
            textures.update(handle);
        }
        return changed;
    }

    /**
     * Returns the handle of the line palette in the texture store, for
     * {@link com.b3dgs.lionengine.render.CommandBuffer#raster(int, int)}.
     *
     * @return The handle.
     * @throws IllegalStateException If the line palette is closed.
     */
    public int getHandle()
    {
        checkOpen();
        return handle;
    }

    /**
     * Tells whether the line palette is closed.
     *
     * @return {@code true} once {@link #close()} was called.
     */
    public boolean isClosed()
    {
        return closed;
    }

    /**
     * Releases the line palette of the texture store. Idempotent: a second call has no effect. The code that created
     * the line palette closes it; an entry that still names it is then drawn without raster.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            textures.release(handle);
        }
    }

    /**
     * Returns the palette.
     *
     * @return The palette the colors come from (never {@code null}).
     */
    public RasterPalette getPalette()
    {
        return palette;
    }

    /**
     * Returns the number of lines.
     *
     * @return The number of lines of the logical frame the table was created for.
     */
    public int getLineCount()
    {
        return rows.length;
    }

    /**
     * Returns the number of colors per line.
     *
     * @return The number of source colors of the palette.
     */
    public int getColorCount()
    {
        return colorCount;
    }

    /**
     * Returns the row resolved on a line.
     *
     * @param line The frame line, in {@code [0, getLineCount())}.
     * @return The row of the last program resolved, {@link LineProgram#NO_ROW} for the source colors.
     * @throws IndexOutOfBoundsException If {@code line} is outside {@code [0, getLineCount())}.
     */
    public int getRow(int line)
    {
        checkLine(line);
        return rows[line];
    }

    /**
     * Returns a color of a line.
     *
     * @param line The frame line, in {@code [0, getLineCount())}.
     * @param color The source color replaced, in {@code [0, getColorCount())}.
     * @return The color drawn on that line in place of the source color, {@code 0xRRGGBB}.
     * @throws IndexOutOfBoundsException If {@code line} or {@code color} is outside its range.
     */
    public int getColor(int line, int color)
    {
        checkLine(line);
        if (color < 0 || color >= colorCount)
        {
            throw new IndexOutOfBoundsException("Color " + color + OUTSIDE + colorCount + ')');
        }
        return colors[line * colorCount + color];
    }

    /**
     * Checks that the line palette is not closed.
     *
     * @throws IllegalStateException If it is closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException("Line palette closed");
        }
    }

    /**
     * Checks a line.
     *
     * @param line The line.
     * @throws IndexOutOfBoundsException If the line is outside the table.
     */
    private void checkLine(int line)
    {
        if (line < 0 || line >= rows.length)
        {
            throw new IndexOutOfBoundsException("Line " + line + OUTSIDE + rows.length + ')');
        }
    }
}
