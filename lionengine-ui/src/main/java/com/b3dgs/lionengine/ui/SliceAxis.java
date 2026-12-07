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
package com.b3dgs.lionengine.ui;

/**
 * The cut of a nine-slice along one axis: three spans of the image (the first border, the middle, the last border)
 * and the three spans of the rectangle they are drawn over, computed again for each widget drawn, without allocation
 * (ADR-0222).
 */
final class SliceAxis
{
    /** Number of spans of an axis. */
    static final int SPANS = 3;

    /** The start of each span in the image, in pixels. */
    private final int[] sourceStart = new int[SPANS];
    /** The size of each span in the image, in pixels; {@code 0} for none. */
    private final int[] sourceSize = new int[SPANS];
    /** The start of each span in the frame, in pixels. */
    private final int[] start = new int[SPANS];
    /** The size of each span in the frame, in pixels; {@code 0} for none. */
    private final int[] size = new int[SPANS];

    /**
     * Creates an axis without cut.
     */
    SliceAxis()
    {
        super();
    }

    /**
     * Cuts the axis: the borders drawn at their size times the scale, the middle stretched over what is left; when the
     * borders times the scale are larger than the rectangle, they share it in proportion to their sizes and the middle
     * has no size.
     *
     * @param origin The start of the rectangle in the frame.
     * @param length The size of the rectangle (at least {@code 1}).
     * @param first The size of the first border in the image.
     * @param last The size of the last border in the image.
     * @param imageLength The size of the image, larger than {@code first + last}.
     * @param scale The scale of the borders (at least {@code 1}).
     */
    void cut(int origin, int length, int first, int last, int imageLength, int scale)
    {
        int firstLength = first * scale;
        int lastLength = last * scale;
        if (firstLength + lastLength > length)
        {
            firstLength = (int) ((long) length * first / (first + last));
            lastLength = length - firstLength;
        }
        sourceStart[0] = 0;
        sourceSize[0] = first;
        sourceStart[1] = first;
        sourceSize[1] = imageLength - first - last;
        sourceStart[2] = imageLength - last;
        sourceSize[2] = last;
        start[0] = origin;
        size[0] = firstLength;
        start[1] = origin + firstLength;
        size[1] = length - firstLength - lastLength;
        start[2] = origin + length - lastLength;
        size[2] = lastLength;
    }

    /**
     * Tells whether a span is drawn.
     *
     * @param span The span, from {@code 0} to {@code 2}.
     * @return {@code true} if it has a size in the image and in the frame.
     */
    boolean isDrawn(int span)
    {
        return sourceSize[span] > 0 && size[span] > 0;
    }

    /**
     * Returns the start of a span in the image.
     *
     * @param span The span, from {@code 0} to {@code 2}.
     * @return The start, in pixels of the image.
     */
    int getSourceStart(int span)
    {
        return sourceStart[span];
    }

    /**
     * Returns the size of a span in the image.
     *
     * @param span The span, from {@code 0} to {@code 2}.
     * @return The size, in pixels of the image.
     */
    int getSourceSize(int span)
    {
        return sourceSize[span];
    }

    /**
     * Returns the start of a span in the frame.
     *
     * @param span The span, from {@code 0} to {@code 2}.
     * @return The start, in pixels of the frame.
     */
    int getStart(int span)
    {
        return start[span];
    }

    /**
     * Returns the scale of a span: its size in the frame over its size in the image.
     *
     * @param span The span, from {@code 0} to {@code 2}, drawn.
     * @return The scale.
     */
    double getScale(int span)
    {
        return size[span] / (double) sourceSize[span];
    }
}
