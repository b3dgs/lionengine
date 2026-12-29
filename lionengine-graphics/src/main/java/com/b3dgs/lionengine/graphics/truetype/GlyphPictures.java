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

import java.util.BitSet;

import com.b3dgs.lionengine.graphics.FontGlyph;
import com.b3dgs.lionengine.graphics.PixelBuffer;

/**
 * The pixels of the glyphs of a font at a size, each with its place in one image.
 */
final class GlyphPictures
{
    /** Half, to round to the nearest. */
    private static final double HALF = 0.5;

    /**
     * Rounds a measure to the nearest whole pixel.
     *
     * @param value The measure.
     * @return The pixels.
     */
    static int round(double value)
    {
        return (int) Math.floor(value + HALF);
    }

    /** The font. */
    private final TrueTypeFont font;
    /** The pixels per unit of the font. */
    private final double scale;
    /** The glyphs of the file, by number. */
    private final int[] glyphs;
    /** The pixels of each glyph. */
    private final int[][] pictures;
    /** The left edge of each glyph, in pixels from the pen. */
    private final int[] lefts;
    /** The top edge of each glyph, in pixels over the base line. */
    private final int[] tops;
    /** The width of each glyph. */
    private final int[] widths;
    /** The height of each glyph. */
    private final int[] heights;
    /** The places of the glyphs in the image. */
    private final GlyphPage page;

    /**
     * Draws the glyphs.
     *
     * @param font The font.
     * @param glyphs The glyphs of the file, by number.
     * @param joined The glyphs that may touch their neighbours, whose width is made a whole number of pixels.
     * @param scale The pixels per unit of the font.
     * @param smooth {@code true} for smooth edges.
     */
    GlyphPictures(TrueTypeFont font, int[] glyphs, BitSet joined, double scale, boolean smooth)
    {
        super();

        this.font = font;
        this.scale = scale;
        this.glyphs = glyphs.clone();
        final int count = glyphs.length;
        pictures = new int[count][];
        lefts = new int[count];
        tops = new int[count];
        widths = new int[count];
        heights = new int[count];
        final GlyphRaster raster = new GlyphRaster(scale, smooth);
        final GlyphPath path = new GlyphPath();
        for (int i = 0; i < count; i++)
        {
            font.readOutline(glyphs[i], path);
            pictures[i] = raster.draw(path, joined.get(glyphs[i]) ? getStretch(glyphs[i]) : 1.0);
            lefts[i] = raster.getLeft();
            tops[i] = raster.getTop();
            widths[i] = raster.getWidth();
            heights[i] = raster.getHeight();
        }
        page = new GlyphPage(widths, heights);
    }

    /**
     * Returns the factor that makes the advance of a glyph a whole number of pixels, so that joined letters touch.
     *
     * @param glyph The glyph of the file.
     * @return The factor.
     */
    private double getStretch(int glyph)
    {
        final double advance = font.getAdvance(glyph) * scale;
        final int rounded = round(advance);
        return rounded > 0 ? rounded / advance : 1.0;
    }

    /**
     * Tells whether the glyphs fit in the image.
     *
     * @return {@code true} if they do.
     */
    boolean isPlaced()
    {
        return page.isPlaced();
    }

    /**
     * Creates the image of the glyphs.
     *
     * @return The image.
     */
    PixelBuffer createImage()
    {
        return page.draw(pictures);
    }

    /**
     * Creates the glyph of a font over the image.
     *
     * @param number The number of the glyph.
     * @param base The height of the base line under the top of a line, in pixels.
     * @return The glyph.
     */
    FontGlyph createGlyph(int number, int base)
    {
        return new FontGlyph(page.getLeft(number),
                             page.getTop(number),
                             widths[number],
                             heights[number],
                             lefts[number],
                             base - tops[number],
                             round(font.getAdvance(glyphs[number]) * scale));
    }
}
