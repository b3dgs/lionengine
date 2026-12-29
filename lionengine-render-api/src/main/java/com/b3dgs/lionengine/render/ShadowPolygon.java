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
 * Convex polygon of the pixels an edge may hide a light from: a rectangle cut by lines, for {@link LightShadows}
 * (ADR-0603, REQ-SPRITE-023). The places are relative to the light. Cutting allocates nothing.
 */
final class ShadowPolygon
{
    /** Width of the band kept around the polygon of a shadow in pixels, for the rounding of its borders. */
    private static final double MARGIN = 1.0;
    /** Points of a rectangle. */
    private static final int RECTANGLE = 4;

    /** Horizontal places of the polygon. */
    private double[] pointsX = new double[LightShadows.MAX_POINTS + 1];
    /** Vertical places of the polygon. */
    private double[] pointsY = new double[LightShadows.MAX_POINTS + 1];
    /** Horizontal places of the polygon being cut. */
    private double[] cutX = new double[LightShadows.MAX_POINTS + 1];
    /** Vertical places of the polygon being cut. */
    private double[] cutY = new double[LightShadows.MAX_POINTS + 1];
    /** Number of points of the polygon. */
    private int pointCount;

    /**
     * Creates a polygon without point.
     */
    ShadowPolygon()
    {
        super();
    }

    /**
     * Starts again from a rectangle.
     *
     * @param left The left edge.
     * @param top The top edge.
     * @param right The right edge.
     * @param bottom The bottom edge.
     */
    void set(double left, double top, double right, double bottom)
    {
        for (int point = 0; point < RECTANGLE; point++)
        {
            pointsX[point] = point == 1 || point == 2 ? right : left;
            pointsY[point] = point < 2 ? top : bottom;
        }
        pointCount = RECTANGLE;
    }

    /**
     * Returns the number of points.
     *
     * @return The number of points, {@code 0} when nothing is left.
     */
    int getCount()
    {
        return pointCount;
    }

    /**
     * Returns the horizontal place of a point.
     *
     * @param point The point.
     * @return The place in pixels.
     */
    double getX(int point)
    {
        return pointsX[point];
    }

    /**
     * Returns the vertical place of a point.
     *
     * @param point The point.
     * @return The place in pixels.
     */
    double getY(int point)
    {
        return pointsY[point];
    }

    /**
     * Keeps the part of the polygon on one side of a line, with a band of {@value #MARGIN} pixel on the other side.
     *
     * @param normalX The horizontal part of the direction kept, of length one with the vertical one.
     * @param normalY The vertical part of the direction kept.
     * @param distance The distance from the light to the line in that direction.
     */
    void keep(double normalX, double normalY, double distance)
    {
        final double limit = distance - MARGIN;
        int kept = 0;
        for (int point = 0; point < pointCount; point++)
        {
            final int next = (point + 1) % pointCount;
            final double from = pointsX[point] * normalX + pointsY[point] * normalY - limit;
            final double to = pointsX[next] * normalX + pointsY[next] * normalY - limit;
            if (from >= 0.0)
            {
                cutX[kept] = pointsX[point];
                cutY[kept] = pointsY[point];
                kept++;
            }
            if (from >= 0.0 != to >= 0.0)
            {
                final double part = from / (from - to);
                cutX[kept] = pointsX[point] + (pointsX[next] - pointsX[point]) * part;
                cutY[kept] = pointsY[point] + (pointsY[next] - pointsY[point]) * part;
                kept++;
            }
        }
        final double[] oldX = pointsX;
        final double[] oldY = pointsY;
        pointsX = cutX;
        pointsY = cutY;
        cutX = oldX;
        cutY = oldY;
        pointCount = kept;
    }
}
