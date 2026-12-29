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
 * The points of a glyph drawn by its own contours, read from its data and added to a path. A point off the curve is the
 * control point of a curve; between two of them, the middle is a point of the curve.
 */
final class GlyphPoints
{
    /** Offset of the last points of the contours. */
    private static final int HEADER = 10;
    /** Flag of a point on the curve. */
    private static final int ON_CURVE = 1;
    /** Flag of a horizontal move of one byte. */
    private static final int X_SHORT = 2;
    /** Flag of a vertical move of one byte. */
    private static final int Y_SHORT = 4;
    /** Flag of flags repeated. */
    private static final int REPEAT = 8;
    /** Flag of a horizontal move that is positive or, of two bytes, zero. */
    private static final int X_SAME = 16;
    /** Flag of a vertical move that is positive or, of two bytes, zero. */
    private static final int Y_SAME = 32;

    /**
     * Reads the moves of the points along an axis.
     *
     * @param data The data of the glyph.
     * @param start The offset of the first move.
     * @param flags The flags of the points.
     * @param little The flag of a move of one byte.
     * @param same The flag of a positive move of one byte, of no move otherwise.
     * @param positions The positions read.
     * @return The offset after the last move.
     */
    private static int readMoves(FontData data, int start, int[] flags, int little, int same, int[] positions)
    {
        int offset = start;
        int position = 0;
        for (int i = 0; i < flags.length; i++)
        {
            final boolean marked = (flags[i] & same) != 0;
            if ((flags[i] & little) != 0)
            {
                position += marked ? data.getByte(offset) : -data.getByte(offset);
                offset++;
            }
            else if (!marked)
            {
                position += data.getSigned(offset);
                offset += 2;
            }
            positions[i] = position;
        }
        return offset;
    }

    /** The data of the glyph. */
    private final FontData data;
    /** The last point of each contour. */
    private final int[] ends;
    /** The flags of the points. */
    private final int[] flags;
    /** The horizontal positions of the points. */
    private final int[] xs;
    /** The vertical positions of the points. */
    private final int[] ys;

    /**
     * Reads the points.
     *
     * @param data The data of the glyph.
     * @param contours The number of contours, zero or positive.
     */
    GlyphPoints(FontData data, int contours)
    {
        super();

        this.data = data;
        ends = new int[contours];
        int points = 0;
        for (int i = 0; i < contours; i++)
        {
            ends[i] = data.getUnsigned(HEADER + i * 2);
            if (ends[i] < points)
            {
                throw data.error("Contours out of order");
            }
            points = ends[i] + 1;
        }
        flags = new int[points];
        xs = new int[points];
        ys = new int[points];
        if (contours > 0)
        {
            final int code = HEADER + contours * 2;
            final int start = readFlags(code + 2 + data.getUnsigned(code));
            readMoves(data, readMoves(data, start, flags, X_SHORT, X_SAME, xs), flags, Y_SHORT, Y_SAME, ys);
        }
    }

    /**
     * Reads the flags of the points.
     *
     * @param start The offset of the first flag.
     * @return The offset after the last flag.
     */
    private int readFlags(int start)
    {
        int offset = start;
        int i = 0;
        while (i < flags.length)
        {
            final int flag = data.getByte(offset);
            int count = 1;
            offset++;
            if ((flag & REPEAT) != 0)
            {
                count += data.getByte(offset);
                offset++;
            }
            final int end = Math.min(flags.length, i + count);
            while (i < end)
            {
                flags[i] = flag;
                i++;
            }
        }
        return offset;
    }

    /**
     * Adds the contours to a path.
     *
     * @param path The path.
     * @param place The place of the points in the glyph drawn.
     */
    void addTo(GlyphPath path, GlyphPlace place)
    {
        int first = 0;
        for (int i = 0; i < ends.length; i++)
        {
            addContour(path, place, first, ends[i] - first + 1);
            first = ends[i] + 1;
        }
    }

    /**
     * Adds a closed contour to a path, from its first point on the curve, or from the middle of its last and first
     * points when all are off the curve.
     *
     * @param path The path.
     * @param place The place of the points.
     * @param first The first point.
     * @param count The number of points, positive.
     */
    private void addContour(GlyphPath path, GlyphPlace place, int first, int count)
    {
        int start = 0;
        while (start < count && !isOnCurve(first + start))
        {
            start++;
        }
        final boolean found = start < count;
        final int last = first + count - 1;
        final double startX = found ? getX(place, first + start) : (getX(place, last) + getX(place, first)) / 2;
        final double startY = found ? getY(place, first + start) : (getY(place, last) + getY(place, first)) / 2;
        final int next = found ? start + 1 : 0;
        final int following = found ? count - 1 : count;
        path.moveTo(startX, startY);
        int control = -1;
        for (int i = 0; i < following; i++)
        {
            control = addPoint(path, place, control, first + (next + i) % count);
        }
        if (control < 0)
        {
            path.lineTo(startX, startY);
        }
        else
        {
            path.curveTo(getX(place, control), getY(place, control), startX, startY);
        }
    }

    /**
     * Adds a point of a contour to a path.
     *
     * @param path The path.
     * @param place The place of the points.
     * @param control The control point waiting for the end of its curve, {@code -1} for none.
     * @param point The point.
     * @return The control point waiting for the end of its curve, {@code -1} for none.
     */
    private int addPoint(GlyphPath path, GlyphPlace place, int control, int point)
    {
        final double x = getX(place, point);
        final double y = getY(place, point);
        final boolean on = isOnCurve(point);
        if (control < 0)
        {
            if (on)
            {
                path.lineTo(x, y);
            }
        }
        else
        {
            final double controlX = getX(place, control);
            final double controlY = getY(place, control);
            path.curveTo(controlX, controlY, on ? x : (controlX + x) / 2, on ? y : (controlY + y) / 2);
        }
        return on ? -1 : point;
    }

    /**
     * Tells whether a point is on the curve.
     *
     * @param point The point.
     * @return {@code true} if on the curve, {@code false} for a control point.
     */
    private boolean isOnCurve(int point)
    {
        return (flags[point] & ON_CURVE) != 0;
    }

    /**
     * Returns the horizontal position of a point.
     *
     * @param place The place of the points.
     * @param point The point.
     * @return The position, in units of the font.
     */
    private double getX(GlyphPlace place, int point)
    {
        return place.getX(xs[point], ys[point]);
    }

    /**
     * Returns the vertical position of a point.
     *
     * @param place The place of the points.
     * @param point The point.
     * @return The position, in units of the font.
     */
    private double getY(GlyphPlace place, int point)
    {
        return place.getY(xs[point], ys[point]);
    }
}
