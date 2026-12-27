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
package com.b3dgs.lionengine.scenery;

import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * The line palette of a view under its light (ADR-0511): the texture store the {@link LinePalette} of the view tells
 * its changes to, between it and the store of the render backend.
 *
 * <p>
 * The line palette, the backend and this class share one table of colors, line by line, which the line palette
 * allocates. A resolution writes in it the rows of the raster palette, then calls {@link #update(int)}, which replaces
 * those of the lines whose row changed by the colors of the view and tells the backend: the colors of the rows given at
 * the creation, or, for a cycle, those of the rows it computes at each step ({@link #getRows()}), multiplied by the
 * light. A line without row takes the source colors under the light. When the colors change and not the rows,
 * {@link #show(int, int, boolean)} writes the table by itself. Without light nor changing rows, a resolution goes
 * straight to the backend.
 * </p>
 *
 * <p>
 * Nothing is allocated after the creation. Runtime thread only.
 * </p>
 */
final class ThemeLines implements TextureStore
{
    /**
     * Creates the line palette of a view, without light.
     *
     * @param textures The texture store of the render backend.
     * @param pixels The pixels of the palette: the source colors, then the rows.
     * @param lines The number of lines of the frame.
     * @param changing {@code true} if the view writes other colors in the pixels later, {@code false} if the rows keep
     *            their colors: the pixels are not kept then.
     * @return The lines.
     */
    static ThemeLines create(TextureStore textures, PixelBuffer pixels, int lines, boolean changing)
    {
        final ThemeLines created = new ThemeLines(textures, changing ? pixels : null);
        created.palette = new LinePalette(created, RasterPalette.of(pixels), lines);
        return created;
    }

    /** The texture store of the render backend. */
    private final TextureStore textures;
    /** The colors of the rows, {@code null} when they are those of the raster palette. */
    private final PixelBuffer rows;
    /** The line palette. */
    private LinePalette palette;
    /** The table of the line palette, {@code 0xRRGGBB}, line by line, read by the backend. */
    private int[] table;
    /** The row whose colors each line of the table had when it was written last. */
    private int[] shownRows;
    /** The light in the table. */
    private int shownLight = CommandBuffer.NO_TINT;
    /** The color depth of the colors under a light. */
    private int shownDepth;

    /**
     * Creates the store, without its line palette.
     *
     * @param textures The texture store of the render backend.
     * @param rows The colors of the rows, {@code null} for those of the raster palette.
     */
    private ThemeLines(TextureStore textures, PixelBuffer rows)
    {
        super();

        this.textures = textures;
        this.rows = rows;
    }

    /**
     * Returns the line palette.
     *
     * @return The line palette, to close with the view.
     */
    LinePalette getPalette()
    {
        return palette;
    }

    /**
     * Returns the rows a cycle writes the colors of its step in.
     *
     * @return The pixels, the source colors on the row {@code 0}; {@code null} when the rows do not change.
     */
    PixelBuffer getRows()
    {
        return rows;
    }

    /**
     * Shows the colors under a light: writes the table and tells the backend when the colors differ from those shown,
     * does nothing otherwise.
     *
     * @param light The light, opaque.
     * @param depth The color depth the colors under a light are rounded to.
     * @param changed {@code true} if the colors of the rows changed.
     */
    void show(int light, int depth, boolean changed)
    {
        if (changed || light != shownLight)
        {
            shownLight = light;
            shownDepth = depth;
            write(true);
            textures.update(palette.getHandle());
        }
    }

    /**
     * Writes the colors of lines in the table.
     *
     * @param whole {@code true} for every line, {@code false} for those whose row changed since they were written.
     */
    private void write(boolean whole)
    {
        for (int line = 0; line < shownRows.length; line++)
        {
            final int row = palette.getRow(line);
            if (whole || row != shownRows[line])
            {
                writeLine(line, row);
                shownRows[line] = row;
            }
        }
    }

    /**
     * Writes the colors of a line in the table, copied from the line above when it has the same row.
     *
     * @param line The line, those above it written.
     * @param row The row of the line.
     */
    private void writeLine(int line, int row)
    {
        final int count = palette.getColorCount();
        final int offset = line * count;
        if (line > 0 && row == shownRows[line - 1])
        {
            System.arraycopy(table, offset - count, table, offset, count);
        }
        else
        {
            for (int column = 0; column < count; column++)
            {
                table[offset + column] = ThemeColors.light(getColor(row, column), shownLight, shownDepth);
            }
        }
    }

    /**
     * Returns a color of a row, without light.
     *
     * @param row The row, {@code 0} for the source colors.
     * @param column The source color replaced.
     * @return The color, {@code 0xRRGGBB}.
     */
    private int getColor(int row, int column)
    {
        final int rgb;
        if (rows == null)
        {
            rgb = palette.getPalette().getColor(row, column);
        }
        else
        {
            rgb = rows.getPixel(column, row) & ThemeColors.RGB;
        }
        return rgb;
    }

    @Override
    public int createLinePalette(int colors, int lines, int[] rgb)
    {
        table = rgb;
        shownRows = new int[lines];
        return textures.createLinePalette(colors, lines, rgb);
    }

    @Override
    public void update(int linePalette)
    {
        if (rows != null || shownLight != CommandBuffer.NO_TINT)
        {
            write(false);
        }
        textures.update(linePalette);
    }

    @Override
    public int create(int width, int height, int[] argb)
    {
        return textures.create(width, height, argb);
    }

    @Override
    public void prepare(int texture)
    {
        textures.prepare(texture);
    }

    @Override
    public void release(int texture)
    {
        textures.release(texture);
    }
}
