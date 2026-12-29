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
 * Glyphs of a line of text, from left to right, each with its place: what a {@link TextShaper} fills
 * (REQ-TEXT-007, ADR-0607).
 *
 * <p>
 * Units: pixels at scale {@code 1}, Y down. A glyph is drawn at the pen plus its offset, then the pen moves by its
 * advance. The same run serves any number of lines: it grows with the longest one, then allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class GlyphRun
{
    /** Values of a glyph: its number, its index in the text, its offsets, its advance. */
    private static final int VALUES = 5;
    /** Position of the horizontal offset. */
    private static final int X = 2;
    /** Position of the vertical offset. */
    private static final int Y = 3;
    /** Position of the advance. */
    private static final int ADVANCE = 4;
    /** Glyphs of the first line without a new array. */
    private static final int CAPACITY = 32;

    /** The glyphs. */
    private int[] rows = new int[CAPACITY * VALUES];
    /** The number of glyphs. */
    private int count;

    /**
     * Creates an empty run.
     *
     * @since 11.0.0
     */
    public GlyphRun()
    {
        super();
    }

    /**
     * Removes the glyphs.
     *
     * @since 11.0.0
     */
    public void clear()
    {
        count = 0;
    }

    /**
     * Adds a glyph at the right of the others.
     *
     * @param glyph The number of the glyph in the font, {@link BitmapFont#NO_GLYPH} for a gap.
     * @param index The index in the text of the first character it is drawn for.
     * @param offsetX The horizontal offset from the pen.
     * @param offsetY The vertical offset from the line, positive to go down.
     * @param advance How much the pen moves after it.
     * @since 11.0.0
     */
    public void add(int glyph, int index, int offsetX, int offsetY, int advance)
    {
        final int row = count * VALUES;
        if (row == rows.length)
        {
            rows = Arrays.copyOf(rows, row * 2);
        }
        rows[row] = glyph;
        rows[row + 1] = index;
        rows[row + X] = offsetX;
        rows[row + Y] = offsetY;
        rows[row + ADVANCE] = advance;
        count++;
    }

    /**
     * Returns the number of glyphs.
     *
     * @return The number of glyphs.
     * @since 11.0.0
     */
    public int getCount()
    {
        return count;
    }

    /**
     * Returns the number of a glyph in the font.
     *
     * @param i The glyph, from {@code 0} to {@link #getCount()} excluded.
     * @return Its number, {@link BitmapFont#NO_GLYPH} for a gap.
     * @since 11.0.0
     */
    public int getGlyph(int i)
    {
        return rows[i * VALUES];
    }

    /**
     * Returns the index in the text of the first character a glyph is drawn for.
     *
     * @param i The glyph, from {@code 0} to {@link #getCount()} excluded.
     * @return The index.
     * @since 11.0.0
     */
    public int getIndex(int i)
    {
        return rows[i * VALUES + 1];
    }

    /**
     * Returns the horizontal offset of a glyph from the pen.
     *
     * @param i The glyph, from {@code 0} to {@link #getCount()} excluded.
     * @return The offset, in pixels.
     * @since 11.0.0
     */
    public int getOffsetX(int i)
    {
        return rows[i * VALUES + X];
    }

    /**
     * Returns the vertical offset of a glyph from the line.
     *
     * @param i The glyph, from {@code 0} to {@link #getCount()} excluded.
     * @return The offset, in pixels, Y down.
     * @since 11.0.0
     */
    public int getOffsetY(int i)
    {
        return rows[i * VALUES + Y];
    }

    /**
     * Returns how much the pen moves after a glyph.
     *
     * @param i The glyph, from {@code 0} to {@link #getCount()} excluded.
     * @return The advance, in pixels.
     * @since 11.0.0
     */
    public int getAdvance(int i)
    {
        return rows[i * VALUES + ADVANCE];
    }

    /**
     * Moves the glyphs that follow the last one.
     *
     * @param amount The pixels added to its advance.
     */
    void space(int amount)
    {
        rows[(count - 1) * VALUES + ADVANCE] += amount;
    }
}
