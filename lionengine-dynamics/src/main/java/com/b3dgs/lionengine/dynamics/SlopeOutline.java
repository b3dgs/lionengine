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
package com.b3dgs.lionengine.dynamics;

import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.Slope;

/**
 * The solid part of a slope as a convex polygon: what its box holds under its surface (REQ-DYN-007, ADR-0591).
 *
 * <p>
 * The surface is clipped to the box as {@link Slope} clips it: the part above the top is level with the top, the part
 * under the bottom holds nothing. So the polygon has 3 to 5 corners. Allocates nothing once created.
 * </p>
 */
final class SlopeOutline
{
    /** The smallest height or width kept, a fraction of the box: a thinner piece holds nothing. */
    private static final double THIN = 1.0E-6;
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** The most corners. */
    private static final int MAX_CORNERS = 5;

    /** The polygon. */
    private final ConvexPolygon polygon = new ConvexPolygon(new double[]
    {
        0.0, 0.0, 1.0, 0.0, 0.0, 1.0
    });
    /** The coordinates for each number of corners, from three. */
    private final double[][] coordinates = new double[MAX_CORNERS - ConvexPolygon.MIN_VERTICES + 1][];
    /** The corners under construction. */
    private final double[] corners = new double[MAX_CORNERS * 2];
    /** The number of values of the corners. */
    private int length;

    /**
     * Creates the polygon.
     */
    SlopeOutline()
    {
        super();

        for (int i = 0; i < coordinates.length; i++)
        {
            coordinates[i] = new double[(ConvexPolygon.MIN_VERTICES + i) * 2];
        }
    }

    /**
     * Places the solid part of a slope.
     *
     * @param slope The slope, of which only the size and the surface are read.
     * @param x The horizontal coordinate of the center of its box, in meters.
     * @param y The vertical coordinate of the center of its box, in meters.
     * @return The polygon, {@code null} if nothing is under the surface.
     */
    ConvexPolygon place(Slope slope, double x, double y)
    {
        final double left = slope.getLeft();
        final double right = slope.getRight();
        final double from = left < 0.0 && right > 0.0 ? -left / (right - left) : 0.0;
        final double to = right < 0.0 && left > 0.0 ? left / (left - right) : 1.0;
        length = 0;
        if (to - from > THIN && Math.max(left, right) > THIN)
        {
            addCorners(left, right, from, to);
        }
        return length == 0 ? null : place(slope.getWidth(), slope.getHeight(), x, y);
    }

    /**
     * Adds the corners, counter-clockwise from the lower left one.
     *
     * @param left The height of the surface at the left of the box, a fraction, not clipped.
     * @param right The height of the surface at the right of the box, a fraction, not clipped.
     * @param from The left edge of the solid part, a fraction of the width.
     * @param to The right edge of the solid part, a fraction of the width.
     */
    private void addCorners(double left, double right, double from, double to)
    {
        add(from, 0.0);
        add(to, 0.0);
        if (right > THIN)
        {
            add(to, Math.min(right, 1.0));
        }
        if (Math.min(left, right) < 1.0 - THIN && Math.max(left, right) > 1.0 + THIN)
        {
            addTop((1.0 - left) / (right - left), from, to);
        }
        if (left > THIN)
        {
            add(from, Math.min(left, 1.0));
        }
    }

    /**
     * Adds the corner where the surface reaches the top of the box, unless it is at an edge.
     *
     * @param at The place on the width, a fraction.
     * @param from The left edge of the solid part.
     * @param to The right edge of the solid part.
     */
    private void addTop(double at, double from, double to)
    {
        if (at > from + THIN && at < to - THIN)
        {
            add(at, 1.0);
        }
    }

    /**
     * Adds a corner.
     *
     * @param atX The place on the width, a fraction.
     * @param atY The place on the height, a fraction.
     */
    private void add(double atX, double atY)
    {
        corners[length] = atX - HALF;
        corners[length + 1] = atY - HALF;
        length += 2;
    }

    /**
     * Sets the polygon from the corners.
     *
     * @param width The width of the box, in meters.
     * @param height The height of the box, in meters.
     * @param x The horizontal coordinate of the center of the box.
     * @param y The vertical coordinate of the center of the box.
     * @return The polygon.
     */
    private ConvexPolygon place(double width, double height, double x, double y)
    {
        final double[] vertices = coordinates[length / 2 - ConvexPolygon.MIN_VERTICES];
        for (int i = 0; i < length; i += 2)
        {
            vertices[i] = corners[i] * width;
            vertices[i + 1] = corners[i + 1] * height;
        }
        polygon.setPose(x, y, 0.0);
        polygon.setVertices(vertices);
        return polygon;
    }
}
