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

import com.b3dgs.lionengine.graphics.Argb;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;

/**
 * The bands of a sky, computed once (ADR-0439): one color per band of lines from the top of the frame, for one row
 * (a theme) or one row per step (a fade), each drawn as one tinted rectangle of the width of the frame.
 *
 * <p>
 * The colors are {@code 0xAARRGGBB}: the alpha is the opacity of the band, a band of opacity {@code 0} is not drawn.
 * The last band reaches the bottom of the frame. Drawing allocates nothing once the buffer fits the frame.
 * </p>
 */
final class SkyBands
{
    /** Opacity of an opaque band, out of {@code 255}. */
    private static final int OPAQUE = 255;

    /**
     * Computes the bands of the sky of a theme.
     *
     * @param definition The definition of the theme.
     * @param lines The number of lines of the frame.
     * @return The bands, of one row; {@code null} if the theme has no sky.
     */
    static SkyBands of(ThemeDefinition definition, int lines)
    {
        final ThemeSky sky = definition.getSky();
        SkyBands bands = null;
        if (sky != null)
        {
            final int count = sky.getBandCount(lines);
            bands = new SkyBands(sky.getBand(), count, 1);
            for (int i = 0; i < count; i++)
            {
                final int rgb = sky.getColor(i * sky.getBand(), definition.getHorizon(), definition.getColorDepth());
                bands.colors[i] = Argb.OPAQUE | rgb;
            }
        }
        return bands;
    }

    /**
     * Computes the bands of the sky of a fade: the bands of the sky of the first theme, or of the second when the
     * first has none, one row per step. When both themes have a sky, the color of a band is the interpolation of the
     * colors of both skies on its first line, quantized to the color depth of the first; when one only has a sky, its
     * colors are drawn at the opacity of its theme.
     *
     * @param first The definition of the first theme.
     * @param second The definition of the second theme.
     * @param steps The number of steps of the fade.
     * @param lines The number of lines of the frame.
     * @return The bands, of {@code steps + 1} rows; {@code null} if neither theme has a sky.
     */
    static SkyBands fade(ThemeDefinition first, ThemeDefinition second, int steps, int lines)
    {
        final ThemeSky from = first.getSky();
        final ThemeSky to = second.getSky();
        SkyBands bands = null;
        if (from != null || to != null)
        {
            final ThemeSky shape = from == null ? to : from;
            final int count = shape.getBandCount(lines);
            bands = new SkyBands(shape.getBand(), count, steps + 1);
            for (int i = 0; i < count; i++)
            {
                final int line = i * shape.getBand();
                final int a = from == null ? 0 : from.getColor(line, first.getHorizon(), first.getColorDepth());
                final int b = to == null ? 0 : to.getColor(line, second.getHorizon(), second.getColorDepth());
                bands.writeSteps(i, a, b, from != null, to != null, first.getColorDepth());
            }
        }
        return bands;
    }

    /**
     * Returns a part of an opacity, rounded to the nearest.
     *
     * @param part The part, in {@code [0, whole]}.
     * @param whole The whole, positive.
     * @return The opacity, in {@code [0, 255]}.
     */
    private static int weigh(long part, long whole)
    {
        return (int) ((OPAQUE * part * 2 + whole) / (whole * 2));
    }

    /** Height of a band, in lines. */
    private final int band;
    /** Number of bands of a row. */
    private final int count;
    /** Number of rows. */
    private final int rows;
    /** The colors of the bands, {@code 0xAARRGGBB}, row by row. */
    private final int[] colors;

    /**
     * Creates the bands, all transparent.
     *
     * @param band The height of a band, positive.
     * @param count The number of bands of a row, positive.
     * @param rows The number of rows, positive.
     */
    private SkyBands(int band, int count, int rows)
    {
        this.band = band;
        this.count = count;
        this.rows = rows;
        colors = new int[rows * count];
    }

    /**
     * Writes the color of a band on every step of a fade.
     *
     * @param index The band.
     * @param a The color of the first sky, {@code 0xRRGGBB}.
     * @param b The color of the second sky, {@code 0xRRGGBB}.
     * @param hasFirst {@code true} if the first theme has a sky.
     * @param hasSecond {@code true} if the second theme has a sky.
     * @param depth The color depth of the fade.
     */
    private void writeSteps(int index, int a, int b, boolean hasFirst, boolean hasSecond, int depth)
    {
        final int steps = rows - 1;
        for (int step = 0; step <= steps; step++)
        {
            final int argb;
            if (hasFirst && hasSecond)
            {
                argb = Argb.OPAQUE | ThemeColors.quantize(ThemeColors.mix(a, b, step, steps), depth);
            }
            else if (hasFirst)
            {
                argb = weigh((long) steps - step, steps) << Argb.ALPHA_SHIFT | a;
            }
            else
            {
                argb = weigh(step, steps) << Argb.ALPHA_SHIFT | b;
            }
            colors[step * count + index] = argb;
        }
    }

    /**
     * Draws the bands of a row in the layer of the sky.
     *
     * @param commands The render commands of the frame.
     * @param shapes The shapes drawing the rectangles, whose layer is set to the one of the sky.
     * @param row The row, in {@code [0, getRowCount())}.
     * @param width The width of the frame, in pixels.
     * @param height The height of the frame, in pixels.
     */
    void render(CommandBuffer commands, Shapes shapes, int row, int width, int height)
    {
        final int offset = row * count;
        shapes.layer(Theme.SKY_LAYER);
        for (int i = 0; i < count && (long) i * band < height; i++)
        {
            final int top = i * band;
            final int bottom = i == count - 1 ? height : Math.min(height, top + band);
            final int argb = colors[offset + i];
            if (argb >>> Argb.ALPHA_SHIFT != 0)
            {
                final int rowsHeight = bottom - top;
                shapes.color(argb).fillRectangle(commands, 0.0F, (float) top, (float) width, (float) rowsHeight);
            }
        }
    }

    /**
     * Returns the height of a band.
     *
     * @return The height, in lines.
     */
    int getBand()
    {
        return band;
    }

    /**
     * Returns the number of bands of a row.
     *
     * @return The number of bands.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the number of rows.
     *
     * @return The number of rows: {@code 1} for a theme, the steps plus one for a fade.
     */
    int getRowCount()
    {
        return rows;
    }

    /**
     * Returns the color of a band.
     *
     * @param row The row, in {@code [0, getRowCount())}.
     * @param index The band, in {@code [0, getCount())}.
     * @return The color, {@code 0xAARRGGBB}.
     */
    int getColor(int row, int index)
    {
        return colors[row * count + index];
    }
}
