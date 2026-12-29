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

/**
 * Draws the outline of a glyph into pixels, each covered by the exact part of its area inside the outline.
 *
 * <p>
 * Each line of the outline adds, to the pixels of the rows it crosses, the area between it and the right edge of the
 * picture, positive or negative by its direction; the sum along a row, from the left, is then the part of each pixel
 * inside. Two contours of the same direction one over the other do not count twice. Only additions, multiplications,
 * divisions and square roots of {@code double} numbers: the same pixels on every platform.
 * </p>
 */
final class GlyphRaster
{
    /** Largest distance from a curve to the lines that replace it, in pixels. */
    private static final double TOLERANCE = 0.01;
    /** Distance from a curve of one line to its control point, as a part of the second difference of its points. */
    private static final double DEVIATION = 0.25;
    /** Most lines of a curve. */
    private static final double MAX_LINES = 64.0;
    /** Columns added to the picture: one on the left and two on the right, for the rounding of the positions. */
    private static final int MARGIN = 3;
    /** Half a pixel. */
    private static final double HALF = 0.5;
    /** Alpha of an opaque pixel. */
    private static final double OPAQUE = 255.0;
    /** Shift of the alpha. */
    private static final int ALPHA_SHIFT = 24;
    /** The color of the glyphs, white, without alpha. */
    private static final int WHITE = 0x00FF_FFFF;

    /** The pixels per unit of the font. */
    private final double scale;
    /** The pixels per unit of the font along the horizontal axis, for the last glyph. */
    private double scaleX;
    /** {@code true} for smooth edges. */
    private final boolean smooth;
    /** The left edge of the last glyph, in pixels from the pen. */
    private int left;
    /** The top edge of the last glyph, in pixels over the base line. */
    private int top;
    /** The width of the last glyph. */
    private int width;
    /** The height of the last glyph. */
    private int height;
    /** The columns of a row of areas. */
    private int stride;
    /** The areas of the last glyph. */
    private double[] areas;

    /**
     * Creates a raster.
     *
     * @param scale The pixels per unit of the font.
     * @param smooth {@code true} for smooth edges, {@code false} for hard ones.
     */
    GlyphRaster(double scale, boolean smooth)
    {
        super();

        this.scale = scale;
        this.smooth = smooth;
    }

    /**
     * Draws a glyph.
     *
     * @param path The outline.
     * @param stretch The factor of its width, {@code 1.0} for the outline as it is.
     * @return The pixels, packed {@code 0xAARRGGBB}, white, row-major; empty for an empty outline.
     */
    int[] draw(GlyphPath path, double stretch)
    {
        scaleX = scale * stretch;
        left = (int) Math.floor(path.getLeast(0) * scaleX);
        top = (int) Math.ceil(path.getGreatest(1) * scale);
        width = (int) Math.ceil(path.getGreatest(0) * scaleX) - left;
        height = top - (int) Math.floor(path.getLeast(1) * scale);
        if (width == 0 || height == 0)
        {
            width = 0;
            height = 0;
        }
        stride = width + MARGIN;
        areas = new double[stride * height];
        for (int i = 0; i < path.getLength() && height > 0; i += GlyphPath.CURVE)
        {
            addCurve(path, i);
        }
        return createPixels();
    }

    /**
     * Returns the left edge of the last glyph.
     *
     * @return The position, in pixels from the pen.
     */
    int getLeft()
    {
        return left;
    }

    /**
     * Returns the top edge of the last glyph.
     *
     * @return The position, in pixels over the base line, Y up.
     */
    int getTop()
    {
        return top;
    }

    /**
     * Returns the width of the last glyph.
     *
     * @return The width in pixels, {@code 0} for an empty outline.
     */
    int getWidth()
    {
        return width;
    }

    /**
     * Returns the height of the last glyph.
     *
     * @return The height in pixels, {@code 0} for an empty outline.
     */
    int getHeight()
    {
        return height;
    }

    /**
     * Creates the pixels from the areas.
     *
     * @return The pixels.
     */
    private int[] createPixels()
    {
        final int[] pixels = new int[width * height];
        for (int row = 0; row < height; row++)
        {
            double sum = areas[row * stride];
            for (int column = 0; column < width; column++)
            {
                sum += areas[row * stride + column + 1];
                pixels[row * width + column] = getPixel(Math.min(1.0, Math.abs(sum)));
            }
        }
        return pixels;
    }

    /**
     * Returns the pixel of a covered part.
     *
     * @param covered The part of the pixel covered, from {@code 0.0} to {@code 1.0}.
     * @return The pixel.
     */
    private int getPixel(double covered)
    {
        final int alpha;
        if (smooth)
        {
            alpha = (int) (covered * OPAQUE + HALF);
        }
        else
        {
            alpha = covered < HALF ? 0 : (int) OPAQUE;
        }
        return alpha << ALPHA_SHIFT | WHITE;
    }

    /**
     * Returns the column of a position, in the picture with its margin.
     *
     * @param x The horizontal position, in units of the font.
     * @return The column, in pixels.
     */
    private double toColumn(double x)
    {
        return x * scaleX - left + 1;
    }

    /**
     * Returns the row of a position.
     *
     * @param y The vertical position, in units of the font, Y up.
     * @return The row, in pixels, Y down.
     */
    private double toRow(double y)
    {
        return top - y * scale;
    }

    /**
     * Adds a curve, as lines.
     *
     * @param path The outline.
     * @param index The index of the curve.
     */
    private void addCurve(GlyphPath path, int index)
    {
        final double x0 = toColumn(path.get(index));
        final double y0 = toRow(path.get(index + 1));
        final double x1 = toColumn(path.get(index + GlyphPath.CONTROL));
        final double y1 = toRow(path.get(index + GlyphPath.CONTROL + 1));
        final double x2 = toColumn(path.get(index + GlyphPath.END));
        final double y2 = toRow(path.get(index + GlyphPath.END + 1));
        final double bend = Math.max(Math.abs(x0 - 2 * x1 + x2), Math.abs(y0 - 2 * y1 + y2));
        final double lines = Math.clamp(Math.ceil(Math.sqrt(bend * DEVIATION / TOLERANCE)), 1.0, MAX_LINES);
        double x = x0;
        double y = y0;
        for (int i = 1; i <= (int) lines; i++)
        {
            final double t = i / lines;
            final double u = 1.0 - t;
            final double nextX = u * u * x0 + 2 * u * t * x1 + t * t * x2;
            final double nextY = u * u * y0 + 2 * u * t * y1 + t * t * y2;
            addLine(x, y, nextX, nextY);
            x = nextX;
            y = nextY;
        }
    }

    /**
     * Adds a line, row by row.
     *
     * @param x0 The column of its start.
     * @param y0 The row of its start.
     * @param x1 The column of its end.
     * @param y1 The row of its end.
     */
    private void addLine(double x0, double y0, double x1, double y1)
    {
        final boolean down = y0 < y1;
        final double high = Math.max(0.0, down ? y0 : y1);
        final double low = Math.min(height, down ? y1 : y0);
        final double rise = y1 - y0;
        final double slope = Math.abs(rise) > 0.0 ? (x1 - x0) / rise : 0.0;
        final double limit = (double) stride - 2;
        for (int row = (int) high; row < low; row++)
        {
            final double from = Math.max(high, row);
            final double to = Math.min(low, row + 1.0);
            final double start = Math.clamp(x0 + (from - y0) * slope, 0.0, limit);
            final double end = Math.clamp(x0 + (to - y0) * slope, 0.0, limit);
            final double covered = down ? to - from : from - to;
            addSpan(row * stride, Math.min(start, end), Math.max(start, end), covered);
        }
    }

    /**
     * Adds the part of a line inside one row: each pixel gets what the area on its right grows by.
     *
     * @param base The index of the first area of the row.
     * @param start The least column of the part.
     * @param end The greatest column of the part.
     * @param covered The height of the part, negative for a line that goes up.
     */
    private void addSpan(int base, double start, double end, double covered)
    {
        final int first = (int) start;
        final int last = Math.max(first + 1, (int) Math.ceil(end));
        double before = 0.0;
        for (int column = first; column < last; column++)
        {
            final double area = (getReach(column + 1.0, start, end) - getReach(column, start, end)) * covered;
            areas[base + column] += area - before;
            before = area;
        }
        areas[base + last] += covered - before;
    }

    /**
     * Returns the area between a line one pixel high and a vertical edge on its right.
     *
     * @param edge The column of the edge.
     * @param start The least column of the line.
     * @param end The greatest column of the line.
     * @return The area, {@code 0.0} when the edge is on the left of the line.
     */
    private static double getReach(double edge, double start, double end)
    {
        final double reach;
        if (edge <= start)
        {
            reach = 0.0;
        }
        else if (edge >= end)
        {
            reach = edge - (start + end) * HALF;
        }
        else
        {
            reach = (edge - start) * (edge - start) * HALF / (end - start);
        }
        return reach;
    }
}
