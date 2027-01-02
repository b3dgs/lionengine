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
package com.b3dgs.lionengine.render.awt;

import java.awt.geom.AffineTransform;

import com.b3dgs.lionengine.render.RenderCommand;

/**
 * Inverse mapping of an entry of the AWT renderer: from a pixel of the logical frame to the texel of its source
 * rectangle drawn there, nearest-neighbor, by the inverse of the transform of its colors (ADR-0209, REQ-SPRITE-017).
 *
 * <p>
 * {@link #prepare(RenderCommand, AffineTransform, int, int, int, int)} reads the entry and gives the bounds of the
 * pixels it may cover: the bounding box of its source rectangle inside its texture, transformed, clipped to its
 * viewport and to the frame; {@link #locate(int, int)} then maps the center of a pixel and gives its texel when it
 * falls inside that rectangle. For an entry that is rotated, {@link #span(int)} gives the pixels a row covers, from
 * the first to the last whose center {@link #locate(int, int)} maps inside, and
 * {@link #texels(int, int[], int)} their texels, stepped in fixed point from the first one (ADR-0302). A frame
 * allocates nothing. Runtime thread only.
 * </p>
 */
final class AwtSampler
{
    /** Values of a transform matrix. */
    private static final int MATRIX_VALUES = 6;
    /** Index of the {@code m01} value of the matrix. */
    private static final int M01 = 2;
    /** Index of the {@code m11} value of the matrix. */
    private static final int M11 = 3;
    /** Index of the {@code m02} value of the matrix. */
    private static final int M02 = 4;
    /** Index of the {@code m12} value of the matrix. */
    private static final int M12 = 5;
    /** Corners of a rectangle. */
    private static final int CORNERS = 4;
    /** Half a pixel: the center of a pixel. */
    private static final double HALF = 0.5;
    /** Bits of fraction of the fixed-point source coordinates of a row. */
    private static final int FRACTION_BITS = 32;
    /** One texel in fixed point. */
    private static final double ONE = 0x1p32;
    /** Bits of the largest step of a row computed without clamping. */
    private static final int MAX_STEP_BITS = 40;
    /** Largest step of a row computed without clamping, so that the coordinates of its last pixel cannot overflow. */
    private static final long MAX_STEP = 1L << MAX_STEP_BITS;
    /** Largest source coordinate converted to fixed point, far beyond any texture, so that it cannot overflow. */
    private static final double LIMIT = 0x1p28;

    /** Matrix of the transform: {@code m00, m10, m01, m11, m02, m12}. */
    private final double[] matrix = new double[MATRIX_VALUES];
    /** Inverse coefficient from the frame {@code x} to the source {@code x}. */
    private double inverseXX;
    /** Inverse coefficient from the frame {@code y} to the source {@code x}. */
    private double inverseXY;
    /** Inverse coefficient from the frame {@code x} to the source {@code y}. */
    private double inverseYX;
    /** Inverse coefficient from the frame {@code y} to the source {@code y}. */
    private double inverseYY;
    /** Reciprocal of {@link #inverseXX}, infinite when it is zero: the frame {@code x} per source {@code x}. */
    private double reciprocalX;
    /** Reciprocal of {@link #inverseYX}, infinite when it is zero: the frame {@code x} per source {@code y}. */
    private double reciprocalY;
    /** Left edge of the source rectangle inside its texture, in its own coordinates. */
    private double left;
    /** Top edge of the source rectangle inside its texture, in its own coordinates. */
    private double top;
    /** Right edge of the source rectangle inside its texture, in its own coordinates. */
    private double right;
    /** Bottom edge of the source rectangle inside its texture, in its own coordinates. */
    private double bottom;
    /** Left edge of the source rectangle in its texture. */
    private int sourceX;
    /** Top edge of the source rectangle in its texture. */
    private int sourceY;
    /** First column of the pixels the entry may cover. */
    private int startX;
    /** Column after the last of the pixels the entry may cover. */
    private int endX;
    /** First row of the pixels the entry may cover. */
    private int startY;
    /** Row after the last of the pixels the entry may cover. */
    private int endY;
    /** Horizontal position in the texture of the last pixel located. */
    private double pointX;
    /** Vertical position in the texture of the last pixel located. */
    private double pointY;
    /** Column of the texel of the last pixel located. */
    private int texelX;
    /** Row of the texel of the last pixel located. */
    private int texelY;
    /** Lowest offset from the matrix translation of a pixel center inside the row spanned, while it is spanned. */
    private double low;
    /** Highest offset from the matrix translation of a pixel center inside the row spanned, while it is spanned. */
    private double high;
    /** First column of the pixels covered on the row spanned. */
    private int spanStart;
    /** Column after the last of the pixels covered on the row spanned. */
    private int spanEnd;

    /**
     * Creates the mapping.
     */
    AwtSampler()
    {
        super();
    }

    /**
     * Reads an entry and computes the bounds of the pixels it may cover.
     *
     * @param command The entry.
     * @param transform The transform of its colors, from its source rectangle to the frame.
     * @param textureWidth The width of its texture in pixels.
     * @param textureHeight The height of its texture in pixels.
     * @param frameWidth The logical frame width in pixels.
     * @param frameHeight The logical frame height in pixels.
     * @return {@code true} if the entry may cover a pixel, {@code false} if its transform is degenerate, its source
     *         rectangle outside its texture or its bounds empty.
     */
    boolean prepare(RenderCommand command,
                    AffineTransform transform,
                    int textureWidth,
                    int textureHeight,
                    int frameWidth,
                    int frameHeight)
    {
        transform.getMatrix(matrix);
        final double determinant = matrix[0] * matrix[M11] - matrix[M01] * matrix[1];
        sourceX = command.getSourceX();
        sourceY = command.getSourceY();
        left = Math.max(sourceX, 0) - (double) sourceX;
        top = Math.max(sourceY, 0) - (double) sourceY;
        right = Math.min((long) sourceX + command.getSourceWidth(), textureWidth) - (double) sourceX;
        bottom = Math.min((long) sourceY + command.getSourceHeight(), textureHeight) - (double) sourceY;
        final boolean inside = left < right && top < bottom;
        if (Double.compare(determinant, 0.0) == 0 || !inside)
        {
            return false;
        }
        inverseXX = matrix[M11] / determinant;
        inverseXY = -matrix[M01] / determinant;
        inverseYX = -matrix[1] / determinant;
        inverseYY = matrix[0] / determinant;
        reciprocalX = 1.0 / inverseXX;
        reciprocalY = 1.0 / inverseYX;
        bounds();
        startX = Math.max(startX, command.getClipLeft(frameWidth));
        startY = Math.max(startY, command.getClipTop(frameHeight));
        endX = Math.min(endX, command.getClipRight(frameWidth));
        endY = Math.min(endY, command.getClipBottom(frameHeight));
        return startX < endX && startY < endY;
    }

    /**
     * Computes the bounding box of the transformed corners of the source rectangle inside its texture, in pixels.
     */
    private void bounds()
    {
        double minX = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        for (int corner = 0; corner < CORNERS; corner++)
        {
            final double u = corner == 1 || corner == 2 ? right : left;
            final double v = corner < 2 ? top : bottom;
            final double x = matrix[0] * u + matrix[M01] * v + matrix[M02];
            final double y = matrix[1] * u + matrix[M11] * v + matrix[M12];
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
        }
        startX = (int) Math.floor(minX);
        endX = (int) Math.ceil(maxX);
        startY = (int) Math.floor(minY);
        endY = (int) Math.ceil(maxY);
    }

    /**
     * Maps the center of a pixel to the source rectangle of the entry prepared.
     *
     * @param i The column of the pixel.
     * @param j The row of the pixel.
     * @return {@code true} if it falls inside the source rectangle inside its texture; its texel is then given by
     *         {@link #getTexelX()} and {@link #getTexelY()}.
     */
    boolean locate(int i, int j)
    {
        final double x = i + HALF - matrix[M02];
        final double y = j + HALF - matrix[M12];
        final double u = inverseXX * x + inverseXY * y;
        final double v = inverseYX * x + inverseYY * y;
        final boolean inside = isInside(u, v);
        if (inside)
        {
            pointX = sourceX + Math.clamp(u, left + HALF, right - HALF);
            pointY = sourceY + Math.clamp(v, top + HALF, bottom - HALF);
            texelX = Math.min(sourceX + (int) Math.floor(u), sourceX + (int) right - 1);
            texelY = Math.min(sourceY + (int) Math.floor(v), sourceY + (int) bottom - 1);
        }
        return inside;
    }

    /**
     * Returns the horizontal position in the texture of the last pixel located, kept half a texel inside the source
     * rectangle, for a smooth texture (ADR-0643).
     *
     * @return The position in texels.
     */
    double getPointX()
    {
        return pointX;
    }

    /**
     * Returns the vertical position in the texture of the last pixel located, as {@link #getPointX()}.
     *
     * @return The position in texels.
     */
    double getPointY()
    {
        return pointY;
    }

    /**
     * Returns how reduced the texture of the entry prepared is, for a smooth texture (ADR-0643).
     *
     * @return The value {@link AwtSmooth#read(double, double, double)} takes.
     */
    double getReduction()
    {
        return AwtSmooth.reduction(inverseXX, inverseYX, inverseXY, inverseYY);
    }

    /**
     * Tells whether the center of a pixel maps inside the source rectangle inside its texture, as
     * {@link #locate(int, int)} does, without computing its texel.
     *
     * @param i The column of the pixel.
     * @param j The row of the pixel.
     * @return {@code true} if it does.
     */
    private boolean contains(int i, int j)
    {
        final double x = i + HALF - matrix[M02];
        final double y = j + HALF - matrix[M12];
        return isInside(inverseXX * x + inverseXY * y, inverseYX * x + inverseYY * y);
    }

    /**
     * Tells whether source coordinates fall inside the source rectangle inside its texture.
     *
     * @param u The source {@code x}.
     * @param v The source {@code y}.
     * @return {@code true} if they do.
     */
    private boolean isInside(double u, double v)
    {
        final boolean column = u >= left && u < right;
        return column && v >= top && v < bottom;
    }

    /**
     * Maps the center of the pixels of a column to the source rectangle of the entry prepared, which is not rotated:
     * the texel column is then the same on every row, and the one {@link #locate(int, int)} gives.
     *
     * @param i The column of the pixels.
     * @return The column of their texel in the texture, {@code -1} if their center falls outside the source rectangle
     *         inside its texture.
     */
    int column(int i)
    {
        final double u = inverseXX * (i + HALF - matrix[M02]);
        return u >= left && u < right ? Math.min(sourceX + (int) Math.floor(u), sourceX + (int) right - 1) : -1;
    }

    /**
     * Maps the center of the pixels of a row to the source rectangle of the entry prepared, which is not rotated: the
     * texel row is then the same on every column, and the one {@link #locate(int, int)} gives.
     *
     * @param j The row of the pixels.
     * @return The row of their texel in the texture, {@code -1} if their center falls outside the source rectangle
     *         inside its texture.
     */
    int row(int j)
    {
        final double v = inverseYY * (j + HALF - matrix[M12]);
        return v >= top && v < bottom ? Math.min(sourceY + (int) Math.floor(v), sourceY + (int) bottom - 1) : -1;
    }

    /**
     * Finds the pixels of a row covered by the entry prepared: from the first to the last whose center
     * {@link #locate(int, int)} maps inside its source rectangle inside its texture. The row is solved for the
     * columns whose center maps inside, then each end is moved to the first and the last pixel located inside; the
     * pixels between them are covered, the source rectangle being convex.
     *
     * @param j The row of the pixels, in {@code [getStartY(), getEndY())}.
     * @return {@code true} if the row covers a pixel, its columns then in {@code [getSpanStart(), getSpanEnd())}.
     */
    boolean span(int j)
    {
        final double y = j + HALF - matrix[M12];
        low = Double.NEGATIVE_INFINITY;
        high = Double.POSITIVE_INFINITY;
        limit(reciprocalX, inverseXY * y, left, right);
        limit(reciprocalY, inverseYY * y, top, bottom);
        final double offset = matrix[M02] - HALF;
        int start = (int) Math.clamp(Math.ceil(low + offset), startX, endX);
        int end = (int) Math.clamp(Math.floor(high + offset) + 1.0, start, endX);
        while (start < end && !contains(start, j))
        {
            start++;
        }
        while (start > startX && contains(start - 1, j))
        {
            start--;
        }
        while (end > start && !contains(end - 1, j))
        {
            end--;
        }
        while (end < endX && contains(end, j))
        {
            end++;
        }
        spanStart = start;
        spanEnd = end;
        return start < end;
    }

    /**
     * Narrows the offsets of the pixel centers of the row spanned to those whose source coordinate on one axis falls
     * between two edges.
     *
     * @param reciprocal The reciprocal of the inverse coefficient from the frame {@code x} to the source coordinate,
     *            infinite when it is zero.
     * @param base The part of the source coordinate given by the row.
     * @param min The edge where the source rectangle starts, included.
     * @param max The edge where the source rectangle ends, excluded.
     */
    private void limit(double reciprocal, double base, double min, double max)
    {
        if (Double.isInfinite(reciprocal))
        {
            if (base < min || base >= max)
            {
                low = Double.POSITIVE_INFINITY;
                high = Double.NEGATIVE_INFINITY;
            }
        }
        else
        {
            final double first = (min - base) * reciprocal;
            final double second = (max - base) * reciprocal;
            final double near = Math.min(first, second);
            final double far = Math.max(first, second);
            low = Math.max(low, near);
            high = Math.min(high, far);
        }
    }

    /**
     * Computes the texels of the pixels of the row spanned last, each kept inside the source rectangle inside its
     * texture. The source coordinates of the first pixel are those {@link #locate(int, int)} computes, in
     * {@code double}; they then advance from a pixel to the next by the inverse coefficients in fixed point, with
     * {@value #FRACTION_BITS} bits of fraction, as Java2D steps through a transformed image: a texel differs from the
     * one {@link #locate(int, int)} gives only where its center is within {@code 2^-32} texel per pixel of the row of a
     * texel boundary, a tie. A center that rounding puts just outside an edge between the two ends of the row takes
     * the texel of that edge.
     *
     * @param j The row spanned last by {@link #span(int)}.
     * @param target The index of each texel in the texture, from the first pixel of the span.
     * @param textureWidth The width of the texture in pixels.
     */
    void texels(int j, int[] target, int textureWidth)
    {
        final double y = j + HALF - matrix[M12];
        final double x = spanStart + HALF - matrix[M02];
        final long u = fixed(inverseXX * x + inverseXY * y);
        final long v = fixed(inverseYX * x + inverseYY * y);
        final long stepU = Math.round(inverseXX * ONE);
        final long stepV = Math.round(inverseYX * ONE);
        final int count = spanEnd - spanStart;
        final int origin = sourceY * textureWidth + sourceX;
        if (isLinear(stepU, stepV) && isWithin(u, stepU, count, left, right) && isWithin(v, stepV, count, top, bottom))
        {
            stepLinear(target, textureWidth, origin, u, v, stepU, stepV, count);
        }
        else
        {
            stepClamped(target, textureWidth, origin, u, v, stepU, stepV, count);
        }
    }

    /**
     * Tells whether the steps of a row are small enough to compute the coordinates of its last pixel without
     * overflow: below {@value #MAX_STEP_BITS} bits, a scale above {@code 1 / 256}.
     *
     * @param stepU The step of the source {@code x}, in fixed point.
     * @param stepV The step of the source {@code y}, in fixed point.
     * @return {@code true} if they are.
     */
    private static boolean isLinear(long stepU, long stepV)
    {
        return Math.abs(stepU) < MAX_STEP && Math.abs(stepV) < MAX_STEP;
    }

    /**
     * Tells whether the first and the last texel coordinate of a row fall between two edges: the coordinates of the
     * row being linear, every one between them then does.
     *
     * @param first The coordinate of the first pixel, in fixed point.
     * @param step The step from a pixel to the next, in fixed point.
     * @param count The number of pixels of the row.
     * @param min The edge where the source rectangle starts, included.
     * @param max The edge where the source rectangle ends, excluded.
     * @return {@code true} if they do.
     */
    private static boolean isWithin(long first, long step, int count, double min, double max)
    {
        final long last = first + step * (count - 1);
        final long low = (long) min << FRACTION_BITS;
        final long high = (long) max << FRACTION_BITS;
        return Math.min(first, last) >= low && Math.max(first, last) < high;
    }

    /**
     * Computes the texel indices of a row whose coordinates all fall inside the source rectangle.
     *
     * @param target The index of each texel in the texture.
     * @param textureWidth The width of the texture in pixels.
     * @param origin The index of the first texel of the source rectangle in the texture.
     * @param u The source {@code x} of the first pixel, in fixed point.
     * @param v The source {@code y} of the first pixel, in fixed point.
     * @param stepU The step of the source {@code x}, in fixed point.
     * @param stepV The step of the source {@code y}, in fixed point.
     * @param count The number of pixels of the row.
     */
    private static void stepLinear(int[] target,
                                   int textureWidth,
                                   int origin,
                                   long u,
                                   long v,
                                   long stepU,
                                   long stepV,
                                   int count)
    {
        long column = u;
        long line = v;
        for (int i = 0; i < count; i++)
        {
            target[i] = origin + (int) (line >> FRACTION_BITS) * textureWidth + (int) (column >> FRACTION_BITS);
            column += stepU;
            line += stepV;
        }
    }

    /**
     * Computes the texel indices of a row, each coordinate kept inside the source rectangle.
     *
     * @param target The index of each texel in the texture.
     * @param textureWidth The width of the texture in pixels.
     * @param origin The index of the first texel of the source rectangle in the texture.
     * @param u The source {@code x} of the first pixel, in fixed point.
     * @param v The source {@code y} of the first pixel, in fixed point.
     * @param stepU The step of the source {@code x}, in fixed point.
     * @param stepV The step of the source {@code y}, in fixed point.
     * @param count The number of pixels of the row.
     */
    private void stepClamped(int[] target,
                             int textureWidth,
                             int origin,
                             long u,
                             long v,
                             long stepU,
                             long stepV,
                             int count)
    {
        final int firstX = (int) left;
        final int lastX = (int) right - 1;
        final int firstY = (int) top;
        final int lastY = (int) bottom - 1;
        long column = u;
        long line = v;
        for (int i = 0; i < count; i++)
        {
            final int texelColumn = Math.clamp(column >> FRACTION_BITS, firstX, lastX);
            final int texelLine = Math.clamp(line >> FRACTION_BITS, firstY, lastY);
            target[i] = origin + texelLine * textureWidth + texelColumn;
            column += stepU;
            line += stepV;
        }
    }

    /**
     * Converts a source coordinate to fixed point, rounded down, kept within the range of the texture coordinates.
     *
     * @param value The source coordinate, relative to the source rectangle.
     * @return The coordinate with {@value #FRACTION_BITS} bits of fraction.
     */
    private static long fixed(double value)
    {
        return (long) Math.floor(Math.clamp(value, -LIMIT, LIMIT) * ONE);
    }

    /**
     * Returns the first column of the pixels covered on the row spanned last.
     *
     * @return The column.
     */
    int getSpanStart()
    {
        return spanStart;
    }

    /**
     * Returns the column after the last of the pixels covered on the row spanned last.
     *
     * @return The column.
     */
    int getSpanEnd()
    {
        return spanEnd;
    }

    /**
     * Returns the first column of the pixels the entry prepared may cover.
     *
     * @return The column.
     */
    int getStartX()
    {
        return startX;
    }

    /**
     * Returns the column after the last of the pixels the entry prepared may cover.
     *
     * @return The column.
     */
    int getEndX()
    {
        return endX;
    }

    /**
     * Returns the first row of the pixels the entry prepared may cover.
     *
     * @return The row.
     */
    int getStartY()
    {
        return startY;
    }

    /**
     * Returns the row after the last of the pixels the entry prepared may cover.
     *
     * @return The row.
     */
    int getEndY()
    {
        return endY;
    }

    /**
     * Returns the column of the texel of the last pixel located.
     *
     * @return The column in the texture.
     */
    int getTexelX()
    {
        return texelX;
    }

    /**
     * Returns the row of the texel of the last pixel located.
     *
     * @return The row in the texture.
     */
    int getTexelY()
    {
        return texelY;
    }
}
