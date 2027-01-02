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
package com.b3dgs.lionengine.showcase.demos.effect;

import java.util.Locale;

import com.b3dgs.lionengine.render.CpuFilter;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The filters of the demo of filters, which run on the frame drawn so far, inside a part of it: their shader, and the
 * same picture computed by the processor for the renderer without a graphics card.
 */
enum LayerFilter implements CustomFilter
{
    /** Squares of one color. */
    MOSAIC(LayerFilter::mosaic),
    /** Brown colors of an old photo. */
    SEPIA(LayerFilter::sepia),
    /** Bright edges on a dark picture. */
    EDGES(LayerFilter::edges);

    /** Side of a square, in pixels. */
    private static final int CELL = 8;
    /** Bits of a channel. */
    private static final int BITS = 8;
    /** Largest value of a channel. */
    private static final int MOST = 0xFF;
    /** Opaque alpha. */
    private static final int OPAQUE = 0xFF000000;
    /** Part of each channel in the lightness, from the blue. */
    private static final double[] LIGHTNESS =
    {
        0.114, 0.587, 0.299
    };
    /** Color of the old photo at full light, from the blue. */
    private static final double[] PAPER =
    {
        0.78, 1.0, 1.15
    };
    /** Strength of the edges. */
    private static final double EDGE = 4.0;

    /**
     * Registers the filters the renderer does not have yet.
     *
     * @param renderer The renderer.
     */
    static void register(RenderBackend renderer)
    {
        for (final LayerFilter filter : values())
        {
            if (!renderer.isSupported(filter.getFilter()))
            {
                renderer.register(filter);
            }
        }
    }

    /**
     * Returns a channel of a color.
     *
     * @param argb The color.
     * @param rank The channel, from the blue.
     * @return The value.
     */
    private static int channel(int argb, int rank)
    {
        return argb >>> rank * BITS & MOST;
    }

    /**
     * Returns the lightness of a color.
     *
     * @param argb The color.
     * @return The lightness, from {@code 0} to {@code 255}.
     */
    private static double lightness(int argb)
    {
        double sum = 0.0;
        for (int rank = 0; rank < LIGHTNESS.length; rank++)
        {
            sum += channel(argb, rank) * LIGHTNESS[rank];
        }
        return sum;
    }

    /**
     * Returns a color from a lightness.
     *
     * @param light The lightness, from {@code 0} to {@code 255}.
     * @param paper The part of each channel, from the blue.
     * @return The color.
     */
    private static int color(double light, double... paper)
    {
        int color = OPAQUE;
        for (int rank = 0; rank < paper.length; rank++)
        {
            color |= (int) Math.round(Math.min(MOST, light * paper[rank])) << rank * BITS;
        }
        return color;
    }

    /**
     * Shows one pixel of each square over the whole of it.
     *
     * @param source The picture.
     * @param width The width.
     * @param height The height.
     * @param x The pixel.
     * @param y The pixel.
     * @return The color.
     */
    private static int mosaic(int[] source, int width, int height, int x, int y)
    {
        final int column = Math.min(width - 1, x / CELL * CELL + CELL / 2);
        final int row = Math.min(height - 1, y / CELL * CELL + CELL / 2);
        return source[row * width + column];
    }

    /**
     * Keeps the lightness in the color of an old paper.
     *
     * @param source The picture.
     * @param width The width.
     * @param height The height.
     * @param x The pixel.
     * @param y The pixel.
     * @return The color.
     */
    private static int sepia(int[] source, int width, int height, int x, int y)
    {
        return color(lightness(source[y * width + x]), PAPER);
    }

    /**
     * Shows how much the lightness changes toward the right and the bottom.
     *
     * @param source The picture.
     * @param width The width.
     * @param height The height.
     * @param x The pixel.
     * @param y The pixel.
     * @return The color.
     */
    private static int edges(int[] source, int width, int height, int x, int y)
    {
        final double here = lightness(source[y * width + x]);
        final double right = lightness(source[y * width + Math.min(width - 1, x + 1)]);
        final double under = lightness(source[Math.min(height - 1, y + 1) * width + x]);
        final double edge = (Math.abs(right - here) + Math.abs(under - here)) * EDGE;
        return color(edge, 1.0, 1.0, 1.0);
    }

    /** The name of its text in the strings files. */
    private final String word = name().toLowerCase(Locale.ROOT);
    /** The filter as the frame names it. */
    private final OutputFilter filter;
    /** The shader. */
    private final ResourceKey file;
    /** The color of each pixel. */
    private final Pixel pixel;

    /**
     * Creates a filter.
     *
     * @param pixel The color of each pixel.
     */
    LayerFilter(Pixel pixel)
    {
        final String id = name().toLowerCase(Locale.ROOT);
        filter = new OutputFilter("demos:" + id, FilterKind.POST);
        file = new ResourceKey("shaders/" + id + ".frag");
        this.pixel = pixel;
    }

    /**
     * Returns the key of the word that names the filter.
     *
     * @return The key.
     */
    String getWord()
    {
        return word;
    }

    @Override
    public OutputFilter getFilter()
    {
        return filter;
    }

    @Override
    public ResourceKey getFragmentShader()
    {
        return file;
    }

    @Override
    public CpuFilter getCpuFilter()
    {
        return (source, width, height, target, targetWidth, targetHeight) ->
        {
            for (int y = 0; y < targetHeight; y++)
            {
                for (int x = 0; x < targetWidth; x++)
                {
                    target[y * targetWidth + x] = pixel.get(source, width, height, x, y);
                }
            }
        };
    }

    /**
     * Gives the color of a pixel.
     */
    @FunctionalInterface
    private interface Pixel
    {
        /**
         * Returns the color.
         *
         * @param source The picture, row by row.
         * @param width The width.
         * @param height The height.
         * @param x The pixel.
         * @param y The pixel.
         * @return The color, opaque.
         */
        int get(int[] source, int width, int height, int x, int y);
    }
}
