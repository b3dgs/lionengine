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

import com.b3dgs.lionengine.graphics.PixelBuffer;

/**
 * Places the pictures of the glyphs in one image, in rows of glyphs of decreasing height, a transparent pixel between
 * two of them. The image is the smallest square of a power of two that holds them, cut at the last row.
 */
final class GlyphPage
{
    /** Largest side of the image: the textures every device has. */
    static final int MAX_SIZE = 2048;

    /** Least side of the image. */
    private static final int MIN_SIZE = 32;
    /** Shift of the height in a sorting key. */
    private static final int HEIGHT_SHIFT = 32;
    /** Color of the pixels without glyph: white, transparent. */
    private static final int EMPTY = 0x00FF_FFFF;

    /** The widths of the glyphs. */
    private final int[] widths;
    /** The heights of the glyphs. */
    private final int[] heights;
    /** The glyphs, the highest first. */
    private final int[] order;
    /** The left edges of the glyphs. */
    private final int[] lefts;
    /** The top edges of the glyphs. */
    private final int[] tops;
    /** The width of the image. */
    private int size = MIN_SIZE;
    /** The height of the image. */
    private int height;
    /** {@code true} once every glyph fits in the image. */
    private boolean placed;

    /**
     * Places the glyphs.
     *
     * @param widths The widths of the glyphs, {@code 0} for a glyph without picture.
     * @param heights The heights of the glyphs.
     */
    GlyphPage(int[] widths, int[] heights)
    {
        super();

        this.widths = widths.clone();
        this.heights = heights.clone();
        lefts = new int[widths.length];
        tops = new int[widths.length];
        order = sort(heights);
        placed = place();
        while (!placed && size < MAX_SIZE)
        {
            size *= 2;
            placed = place();
        }
    }

    /**
     * Sorts the glyphs by decreasing height, then in their order.
     *
     * @param heights The heights.
     * @return The glyphs.
     */
    private static int[] sort(int[] heights)
    {
        final long[] keys = new long[heights.length];
        for (int i = 0; i < keys.length; i++)
        {
            keys[i] = ((long) -heights[i] << HEIGHT_SHIFT) + i;
        }
        Arrays.sort(keys);
        final int[] sorted = new int[keys.length];
        for (int i = 0; i < keys.length; i++)
        {
            sorted[i] = (int) keys[i];
        }
        return sorted;
    }

    /**
     * Places the glyphs in an image of the current width.
     *
     * @return {@code true} if they all fit in a square.
     */
    private boolean place()
    {
        int x = 0;
        int y = 0;
        int row = 0;
        boolean fits = true;
        for (final int glyph : order)
        {
            if (x > 0 && x + widths[glyph] > size)
            {
                x = 0;
                y += row + 1;
                row = 0;
            }
            fits &= widths[glyph] <= size;
            lefts[glyph] = x;
            tops[glyph] = y;
            x += widths[glyph] + 1;
            row = Math.max(row, heights[glyph]);
        }
        height = Math.max(1, y + row);
        return fits && height <= size;
    }

    /**
     * Tells whether the glyphs fit in the largest image.
     *
     * @return {@code true} if they do.
     */
    boolean isPlaced()
    {
        return placed;
    }

    /**
     * Returns the left edge of a glyph.
     *
     * @param glyph The glyph.
     * @return The position in the image, in pixels.
     */
    int getLeft(int glyph)
    {
        return lefts[glyph];
    }

    /**
     * Returns the top edge of a glyph.
     *
     * @param glyph The glyph.
     * @return The position in the image, in pixels.
     */
    int getTop(int glyph)
    {
        return tops[glyph];
    }

    /**
     * Draws the glyphs into the image.
     *
     * @param pictures The pixels of each glyph.
     * @return The image.
     */
    PixelBuffer draw(int[][] pictures)
    {
        final PixelBuffer image = new PixelBuffer(size, height);
        final int[] pixels = new int[size * height];
        Arrays.fill(pixels, EMPTY);
        for (int glyph = 0; glyph < pictures.length; glyph++)
        {
            for (int row = 0; row < heights[glyph]; row++)
            {
                final int target = (tops[glyph] + row) * size + lefts[glyph];
                System.arraycopy(pictures[glyph], row * widths[glyph], pixels, target, widths[glyph]);
            }
        }
        image.setPixels(pixels);
        return image;
    }
}
