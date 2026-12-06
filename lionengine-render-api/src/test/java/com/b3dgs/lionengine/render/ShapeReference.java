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

/**
 * The pixel-center rule of {@link Shapes}, written as plain predicates, independently of the entries {@link Shapes}
 * writes (ADR-0197, REQ-SPRITE-015): the pixel {@code (i, j)} is covered when its center {@code (i + 0.5, j + 0.5)}
 * lies inside the shape, the left and top edges in, the right and bottom edges out.
 */
final class ShapeReference
{
    /** Half of a pixel. */
    private static final double HALF = 0.5;
    /** Distance to an edge of a rotated line under which a pixel is a tie, covered or not by a backend. */
    private static final double TIE = 1.0E-3;

    /**
     * Tells whether a pixel center lies in a half-open interval.
     *
     * @param pixel The pixel.
     * @param start The start, included.
     * @param end The end, excluded.
     * @return {@code true} if inside.
     */
    private static boolean inside(int pixel, double start, double end)
    {
        final double center = pixel + HALF;
        return center >= start && center < end;
    }

    /**
     * Tells whether a pixel is covered by a filled rectangle.
     *
     * @param i The column.
     * @param j The row.
     * @param x The left edge.
     * @param y The top edge.
     * @param width The width.
     * @param height The height.
     * @return {@code true} if covered.
     */
    static boolean inRectangle(int i, int j, double x, double y, double width, double height)
    {
        return inside(i, x, x + width) && inside(j, y, y + height);
    }

    /**
     * Tells whether a pixel is covered by a rectangle outline, inside the rectangle.
     *
     * @param i The column.
     * @param j The row.
     * @param rectangle The rectangle: x, y, width, height, line width.
     * @return {@code true} if covered.
     */
    static boolean inOutline(int i, int j, double[] rectangle)
    {
        final double x = rectangle[0];
        final double y = rectangle[1];
        final double width = rectangle[2];
        final double height = rectangle[3];
        final double line = rectangle[4];
        return inRectangle(i, j, x, y, width, height)
               && !inRectangle(i, j, x + line, y + line, width - 2 * line, height - 2 * line);
    }

    /**
     * Tells whether a pixel is covered by a filled circle.
     *
     * @param i The column.
     * @param j The row.
     * @param x The horizontal position of the center.
     * @param y The vertical position of the center.
     * @param radius The radius.
     * @return {@code true} if covered.
     */
    static boolean inCircle(int i, int j, double x, double y, double radius)
    {
        final double dx = i + HALF - x;
        final double dy = j + HALF - y;
        return radius > 0.0 && dx * dx + dy * dy < radius * radius;
    }

    /**
     * Tells whether a pixel is covered by a circle outline, inside the circle.
     *
     * @param i The column.
     * @param j The row.
     * @param circle The circle: x, y, radius, line width.
     * @return {@code true} if covered.
     */
    static boolean inRing(int i, int j, double[] circle)
    {
        return inCircle(i, j, circle[0], circle[1], circle[2])
               && !inCircle(i, j, circle[0], circle[1], circle[2] - circle[3]);
    }

    /**
     * Returns where a pixel center lies across and along a line.
     *
     * @param i The column.
     * @param j The row.
     * @param line The line: x1, y1, x2, y2, width.
     * @return The distance along the segment from its first point, then the signed distance from the segment, then
     *         the length of the segment.
     */
    private static double[] locate(int i, int j, double[] line)
    {
        final double dx = line[2] - line[0];
        final double dy = line[3] - line[1];
        final double length = Math.hypot(dx, dy);
        final double px = i + HALF - line[0];
        final double py = j + HALF - line[1];
        return new double[]
        {
            (px * dx + py * dy) / length, (py * dx - px * dy) / length, length
        };
    }

    /**
     * Tells whether a pixel is covered by a line: its center inside the rectangle of the line width centered on the
     * segment, with flat ends.
     *
     * @param i The column.
     * @param j The row.
     * @param line The line: x1, y1, x2, y2, width.
     * @return {@code true} if covered.
     */
    static boolean inLine(int i, int j, double[] line)
    {
        final double[] place = locate(i, j, line);
        return place[0] >= 0.0 && place[0] < place[2] && Math.abs(place[1]) < line[4] / 2.0;
    }

    /**
     * Tells whether the center of a pixel lies so close to an edge of a rotated line that a backend may cover it or
     * not.
     *
     * @param i The column.
     * @param j The row.
     * @param line The line: x1, y1, x2, y2, width.
     * @return {@code true} for a tie.
     */
    static boolean isTie(int i, int j, double[] line)
    {
        final double[] place = locate(i, j, line);
        final boolean end = Math.abs(place[0]) < TIE || Math.abs(place[0] - place[2]) < TIE;
        return end || Math.abs(Math.abs(place[1]) - line[4] / 2.0) < TIE;
    }

    /**
     * Private constructor.
     */
    private ShapeReference()
    {
        throw new UnsupportedOperationException();
    }
}
