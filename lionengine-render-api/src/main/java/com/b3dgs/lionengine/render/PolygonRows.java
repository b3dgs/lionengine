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
package com.b3dgs.lionengine.render;

import java.util.Arrays;

import com.b3dgs.lionengine.Checks;

/**
 * Pixels a polygon covers, row by row, for {@link Shapes}: whole columns whose center is inside by the even-odd rule,
 * or, for an outline, those of them near an edge.
 *
 * <p>
 * The place where an edge crosses a row does not depend on its direction, so two polygons that share an edge neither
 * overlap nor leave a gap. The arrays grow to the largest polygon read, then nothing allocates.
 * </p>
 */
final class PolygonRows
{
    /** Number of values of a point, and of a span. */
    private static final int PAIR = 2;

    /** The points read, {@code x} then {@code y} each. */
    private float[] points;
    /** Places where the edges cross the row, in pixels, ascending. */
    private double[] crossings = new double[0];
    /** Number of crossings. */
    private int crossingCount;
    /** Columns near each edge on the row: the first, then the one after the last. */
    private int[] bands = new int[0];
    /** Number of values of the bands. */
    private int bandCount;
    /** Columns covered on the row: the first, then the one after the last, of each span. */
    private int[] spans = new int[0];
    /** Number of values of the spans. */
    private int spanCount;
    /** Lowest place of the edge read on the row. */
    private double low;
    /** Highest place of the edge read on the row. */
    private double high;

    /**
     * Creates the rows, without a polygon.
     */
    PolygonRows()
    {
        super();
    }

    /**
     * Takes a polygon, read until {@link #clear()}.
     *
     * @param polygon The points, {@code x} then {@code y} each.
     * @throws IllegalArgumentException If the array is {@code null}, of an odd length, or holds a value not finite.
     */
    void read(float[] polygon)
    {
        Checks.notNull(polygon, "Polygon");
        if (polygon.length % PAIR != 0)
        {
            throw new IllegalArgumentException("Polygon of an odd number of values: " + polygon.length);
        }
        for (int i = 0; i < polygon.length; i += PAIR)
        {
            Checks.finite(polygon[i], polygon[i + 1], "Polygon point");
        }
        if (crossings.length < polygon.length)
        {
            crossings = new double[polygon.length];
            bands = new int[polygon.length];
            spans = new int[polygon.length * PAIR];
        }
        points = polygon;
    }

    /**
     * Forgets the polygon.
     */
    void clear()
    {
        points = null;
    }

    /**
     * Returns the lowest vertical position of the points.
     *
     * @return The position in pixels, infinite without a point.
     */
    double getTop()
    {
        double top = Double.POSITIVE_INFINITY;
        for (int i = 1; i < points.length; i += PAIR)
        {
            top = Math.min(top, points[i]);
        }
        return top;
    }

    /**
     * Returns the highest vertical position of the points.
     *
     * @return The position in pixels, negative infinite without a point.
     */
    double getBottom()
    {
        double bottom = Double.NEGATIVE_INFINITY;
        for (int i = 1; i < points.length; i += PAIR)
        {
            bottom = Math.max(bottom, points[i]);
        }
        return bottom;
    }

    /**
     * Computes the spans of a row inside the polygon.
     *
     * @param row The row.
     * @return The number of values of the spans, read with {@link #getSpan(int)}.
     */
    int fill(int row)
    {
        cross(Shapes.center(row));
        spanCount = 0;
        for (int i = 0; i + 1 < crossingCount; i += PAIR)
        {
            addSpan(Shapes.covered(crossings[i]), Shapes.covered(crossings[i + 1]));
        }
        return spanCount;
    }

    /**
     * Computes the spans of a row inside the polygon and closer to one of its edges than a width.
     *
     * @param row The row.
     * @param width The width in pixels (positive).
     * @return The number of values of the spans, read with {@link #getSpan(int)}.
     */
    int outline(int row, double width)
    {
        final double line = Shapes.center(row);
        cross(line);
        near(line, width);
        spanCount = 0;
        for (int i = 0; i + 1 < crossingCount; i += PAIR)
        {
            final int start = Shapes.covered(crossings[i]);
            final int end = Shapes.covered(crossings[i + 1]);
            for (int j = 0; j < bandCount; j += PAIR)
            {
                addSpan(Math.max(start, bands[j]), Math.min(end, bands[j + 1]));
            }
        }
        return spanCount;
    }

    /**
     * Returns a value of the spans of the last row.
     *
     * @param index The index: even for a first column, odd for the column after the last one.
     * @return The column.
     */
    int getSpan(int index)
    {
        return spans[index];
    }

    /**
     * Adds a span, unless it is empty.
     *
     * @param start The first column.
     * @param end The column after the last one.
     */
    private void addSpan(int start, int end)
    {
        if (end > start)
        {
            spans[spanCount] = start;
            spans[spanCount + 1] = end;
            spanCount += PAIR;
        }
    }

    /**
     * Computes the crossings of a line and of the edges, ascending.
     *
     * @param line The vertical position of the line.
     */
    private void cross(double line)
    {
        crossingCount = 0;
        int last = points.length - PAIR;
        for (int i = 0; i < points.length; i += PAIR)
        {
            if (isCrossed(line, points[last + 1], points[i + 1]))
            {
                crossings[crossingCount] = place(line, points[last], points[last + 1], points[i], points[i + 1]);
                crossingCount++;
            }
            last = i;
        }
        Arrays.sort(crossings, 0, crossingCount);
    }

    /**
     * Computes the columns near the edges on a line, ascending, those that touch or overlap joined.
     *
     * @param line The vertical position of the line.
     * @param width The distance to an edge under which a column is near it.
     */
    private void near(double line, double width)
    {
        bandCount = 0;
        int last = points.length - PAIR;
        for (int i = 0; i < points.length; i += PAIR)
        {
            low = Double.POSITIVE_INFINITY;
            high = Double.NEGATIVE_INFINITY;
            disc(line, points[last], points[last + 1], width);
            disc(line, points[i], points[i + 1], width);
            strip(line, last, i, width);
            final int start = Shapes.covered(low);
            final int end = Shapes.covered(high);
            if (end > start)
            {
                insert(start, end);
            }
            last = i;
        }
        join();
    }

    /**
     * Extends the places of the edge with those of a line inside the disc around one of its ends.
     *
     * @param line The vertical position of the line.
     * @param x The horizontal position of the end.
     * @param y The vertical position of the end.
     * @param radius The radius of the disc.
     */
    private void disc(double line, double x, double y, double radius)
    {
        final double distance = line - y;
        if (distance >= -radius && distance < radius)
        {
            final double half = Math.sqrt(radius * radius - distance * distance);
            extend(x - half);
            extend(x + half);
        }
    }

    /**
     * Extends the places of the edge with those of a line inside the rectangle of the width on each side of it.
     *
     * @param line The vertical position of the line.
     * @param from The index of the first end.
     * @param to The index of the second end.
     * @param width The width on each side.
     */
    private void strip(double line, int from, int to, double width)
    {
        final double ax = points[from];
        final double ay = points[from + 1];
        final double bx = points[to];
        final double by = points[to + 1];
        final double length = Math.hypot(bx - ax, by - ay);
        if (length > 0.0)
        {
            final double sideX = (by - ay) / length * width;
            final double sideY = (ax - bx) / length * width;
            side(line, ax + sideX, ay + sideY, bx + sideX, by + sideY);
            side(line, ax - sideX, ay - sideY, bx - sideX, by - sideY);
            side(line, ax - sideX, ay - sideY, ax + sideX, ay + sideY);
            side(line, bx - sideX, by - sideY, bx + sideX, by + sideY);
        }
    }

    /**
     * Extends the places of the edge with the one where a line crosses a segment, if it does.
     *
     * @param line The vertical position of the line.
     * @param ax The horizontal position of the first end.
     * @param ay The vertical position of the first end.
     * @param bx The horizontal position of the second end.
     * @param by The vertical position of the second end.
     */
    private void side(double line, double ax, double ay, double bx, double by)
    {
        if (isCrossed(line, ay, by))
        {
            extend(place(line, ax, ay, bx, by));
        }
    }

    /**
     * Extends the places of the edge.
     *
     * @param place The place on the row.
     */
    private void extend(double place)
    {
        low = Math.min(low, place);
        high = Math.max(high, place);
    }

    /**
     * Inserts a band at its rank, by its first column.
     *
     * @param start The first column.
     * @param end The column after the last one.
     */
    private void insert(int start, int end)
    {
        int rank = bandCount;
        while (rank > 0 && bands[rank - PAIR] > start)
        {
            bands[rank] = bands[rank - PAIR];
            bands[rank + 1] = bands[rank - 1];
            rank -= PAIR;
        }
        bands[rank] = start;
        bands[rank + 1] = end;
        bandCount += PAIR;
    }

    /**
     * Joins the bands that touch or overlap, so that no column is in two of them.
     */
    private void join()
    {
        int last = 0;
        for (int i = PAIR; i < bandCount; i += PAIR)
        {
            if (bands[i] <= bands[last + 1])
            {
                bands[last + 1] = Math.max(bands[last + 1], bands[i + 1]);
            }
            else
            {
                last += PAIR;
                bands[last] = bands[i];
                bands[last + 1] = bands[i + 1];
            }
        }
        bandCount = Math.min(bandCount, last + PAIR);
    }

    /**
     * Tells whether a line crosses a segment, its upper end in and its lower end out.
     *
     * @param line The vertical position of the line.
     * @param ay The vertical position of the first end.
     * @param by The vertical position of the second end.
     * @return {@code true} if it does, never for a horizontal segment.
     */
    private static boolean isCrossed(double line, double ay, double by)
    {
        return line >= Math.min(ay, by) && line < Math.max(ay, by);
    }

    /**
     * Returns the place where a line crosses a segment, computed from its upper end whatever its direction.
     *
     * @param line The vertical position of the line.
     * @param ax The horizontal position of the first end.
     * @param ay The vertical position of the first end.
     * @param bx The horizontal position of the second end.
     * @param by The vertical position of the second end.
     * @return The horizontal position.
     */
    private static double place(double line, double ax, double ay, double bx, double by)
    {
        final double place;
        if (ay < by)
        {
            place = ax + (line - ay) * (bx - ax) / (by - ay);
        }
        else
        {
            place = bx + (line - by) * (ax - bx) / (ay - by);
        }
        return place;
    }
}
