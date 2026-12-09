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
 * {@link #texels(int, int[], int)} their texels, computed as {@link #locate(int, int)} computes them (ADR-0301). A
 * frame allocates nothing. Runtime thread only.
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
        bounds();
        startX = Math.max(startX, Math.max(command.getViewportX(), 0));
        startY = Math.max(startY, Math.max(command.getViewportY(), 0));
        endX = (int) Math.min(endX, Math.min((long) command.getViewportX() + command.getViewportWidth(), frameWidth));
        endY = (int) Math.min(endY, Math.min((long) command.getViewportY() + command.getViewportHeight(), frameHeight));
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
        final boolean inside = u >= left && u < right && v >= top && v < bottom;
        if (inside)
        {
            texelX = Math.min(sourceX + (int) Math.floor(u), sourceX + (int) right - 1);
            texelY = Math.min(sourceY + (int) Math.floor(v), sourceY + (int) bottom - 1);
        }
        return inside;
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
        limit(inverseXX, inverseXY * y, left, right);
        limit(inverseYX, inverseYY * y, top, bottom);
        final double offset = matrix[M02] - HALF;
        int start = (int) Math.max(startX, Math.min(endX, Math.ceil(low + offset)));
        int end = (int) Math.max(start, Math.min(endX, Math.floor(high + offset) + 1.0));
        while (start < end && !locate(start, j))
        {
            start++;
        }
        while (start > startX && locate(start - 1, j))
        {
            start--;
        }
        while (end > start && !locate(end - 1, j))
        {
            end--;
        }
        while (end < endX && locate(end, j))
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
     * @param factor The inverse coefficient from the frame {@code x} to the source coordinate.
     * @param base The part of the source coordinate given by the row.
     * @param min The edge where the source rectangle starts, included.
     * @param max The edge where the source rectangle ends, excluded.
     */
    private void limit(double factor, double base, double min, double max)
    {
        if (Double.compare(factor, 0.0) == 0)
        {
            if (base < min || base >= max)
            {
                low = Double.POSITIVE_INFINITY;
                high = Double.NEGATIVE_INFINITY;
            }
        }
        else
        {
            final double first = (min - base) / factor;
            final double second = (max - base) / factor;
            low = Math.max(low, Math.min(first, second));
            high = Math.min(high, Math.max(first, second));
        }
    }

    /**
     * Computes the texels of the pixels of the row spanned last, as {@link #locate(int, int)} computes them, each
     * kept inside the source rectangle inside its texture: a center that the rounding of a coordinate puts just
     * outside an edge between the two ends of the row takes the texel of that edge.
     *
     * @param j The row spanned last by {@link #span(int)}.
     * @param target The index of each texel in the texture, from the first pixel of the span.
     * @param textureWidth The width of the texture in pixels.
     */
    void texels(int j, int[] target, int textureWidth)
    {
        final double y = j + HALF - matrix[M12];
        final double baseU = inverseXY * y;
        final double baseV = inverseYY * y;
        final double translation = matrix[M02];
        final double xx = inverseXX;
        final double yx = inverseYX;
        final int firstX = sourceX + (int) left;
        final int lastX = sourceX + (int) right - 1;
        final int firstY = sourceY + (int) top;
        final int lastY = sourceY + (int) bottom - 1;
        final int start = spanStart;
        final int end = spanEnd;
        for (int i = start; i < end; i++)
        {
            final double x = i + HALF - translation;
            final int column = Math.max(firstX, Math.min(lastX, sourceX + (int) Math.floor(xx * x + baseU)));
            final int line = Math.max(firstY, Math.min(lastY, sourceY + (int) Math.floor(yx * x + baseV)));
            target[i - start] = line * textureWidth + column;
        }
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
