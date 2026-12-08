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
package com.b3dgs.lionengine.traits;

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.SlopeQuery;

/**
 * The slopes of the push-out of {@link CollisionSystem}: finds the surface a mover meets by its point, the middle of
 * the bottom of its box, at the end of its move, tells whether a mover stands on a slope, and casts the point of a
 * swept mover along its path (REQ-STD-018, ADR-0229 decision 3, ADR-0263).
 *
 * <p>
 * A slope meets a point whose X is in its box, edges included, and only from above: the point at the vertical
 * reference of the mover must be at or above the surface at its end X, less the rise of 45 degrees over the horizontal
 * move of the step and {@value #TOLERANCE} m (no slope is steeper, so a point that stood on any floor of slopes is
 * never under that limit, across the seams of the cells too).
 * </p>
 *
 * <p>
 * Allocates nothing per step: the result buffer starts empty and grows to {@code max(count, 2 * length)} slopes when
 * a query returns more slopes than it holds (a warm-up cost), then the query is repeated. Runtime thread only.
 * </p>
 */
final class SlopePass
{
    /** The margin of the slope tests, in meters. */
    static final double TOLERANCE = SolidPass.TOLERANCE;
    /** No slope. */
    private static final Slope[] NO_SLOPES = new Slope[0];
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The queried area. */
    private final Box area = new Box();
    /** The slopes found. */
    private Slope[] slopes = NO_SLOPES;
    /** The slopes, {@code null} for none. */
    private SlopeQuery query;
    /** The slope of the last surface or contact found, {@code -1} if none. */
    private int found = -1;
    /** The bottom of the mover at its end position, in meters. */
    private double bottom;
    /** The bottom of the mover at its vertical reference, in meters. */
    private double reference;
    /** The absolute horizontal move of the step, in meters. */
    private double moveX;
    /** The snap reach below the end bottom, in meters, {@link Double#NEGATIVE_INFINITY} for a mover not grounded. */
    private double reach;

    /**
     * Creates the pass, without slopes.
     */
    SlopePass()
    {
        super();
    }

    /**
     * Returns the slopes.
     *
     * @return The slope query, {@code null} for none.
     */
    SlopeQuery getQuery()
    {
        return query;
    }

    /**
     * Sets the slopes.
     *
     * @param query The slope query, {@code null} for none.
     */
    void setQuery(SlopeQuery query)
    {
        this.query = query;
    }

    /**
     * Tells whether slopes are set.
     *
     * @return {@code true} if a slope query is set.
     */
    boolean isSet()
    {
        return query != null;
    }

    /**
     * Returns the highest slope surface a mover is put on at the end of its move: under its point (landing and
     * climbing), or, for a mover grounded at the previous step, over it by at most the reach, half the width of its
     * box plus its horizontal move plus {@value #TOLERANCE} m (descending). The slopes searched are those overlapping
     * its end box, extended down by the reach for a grounded mover.
     *
     * @param end The box of the mover at its end position.
     * @param reference The bottom of its box at its vertical reference, in meters.
     * @param move The absolute horizontal move of the step, in meters.
     * @param grounded {@code true} if the mover was grounded at the previous step.
     * @return The surface under the point, in meters, {@link Double#NEGATIVE_INFINITY} if none or without slopes.
     */
    double floor(Box end, double reference, double move, boolean grounded)
    {
        bottom = end.getMinY();
        this.reference = reference;
        moveX = move;
        reach = grounded ? end.getWidth() * HALF + move + TOLERANCE : Double.NEGATIVE_INFINITY;
        final double low = bottom - Math.max(reach, 0.0);
        final double top = end.getMaxY();
        area.set(end.getX(), (low + top) * HALF, end.getWidth(), top - low);
        final int count = find();
        final double x = end.getX();
        double surface = Double.NEGATIVE_INFINITY;
        found = -1;
        for (int i = 0; i < count; i++)
        {
            final Slope slope = slopes[i];
            if (x >= slope.getMinX() && x <= slope.getMaxX())
            {
                final double height = slope.getSurfaceY(x);
                if (height > surface && isMet(height))
                {
                    surface = height;
                    found = i;
                }
            }
        }
        return surface;
    }

    /**
     * Tells whether a surface under the end point meets the mover of the last {@link #floor(Box, double, double,
     * boolean)}.
     *
     * @param surface The surface under the end point, in meters.
     * @return {@code true} if the point came from above it and ends under it, or over it within the reach.
     */
    private boolean isMet(double surface)
    {
        final boolean above = reference >= surface - moveX - TOLERANCE;
        final boolean under = bottom < surface;
        return above && (under || bottom - surface <= reach);
    }

    /**
     * Tells whether a point stands on a slope: its X in the box of a slope, its Y on the surface there within
     * {@value #TOLERANCE} m.
     *
     * @param x The horizontal position of the point, in meters.
     * @param y The vertical position of the point, in meters.
     * @param width The width of the box of the mover, in meters, positive.
     * @return {@code true} if the point is on a slope, {@code false} without slopes.
     */
    boolean isOn(double x, double y, double width)
    {
        area.set(x, y, width, 2 * TOLERANCE);
        final int count = find();
        boolean on = false;
        for (int i = 0; i < count && !on; i++)
        {
            final Slope slope = slopes[i];
            final boolean inside = x >= slope.getMinX() && x <= slope.getMaxX();
            on = inside && Math.abs(slope.getSurfaceY(x) - y) <= TOLERANCE;
        }
        return on;
    }

    /**
     * Casts the point of a box, the middle of its bottom, along a displacement against the surfaces of the slopes its
     * path crosses: a surface is met from above only, the point at or above the line of the surface at the start
     * (within {@value #TOLERANCE} m) and moving down relative to it, at an X in the box of the slope.
     *
     * @param start The box at the start of the displacement.
     * @param dx The horizontal displacement, in meters.
     * @param dy The vertical displacement, in meters.
     * @return The fraction of the displacement in {@code [0, 1]} at the first contact, the first slope found on a tie,
     *         {@link Double#POSITIVE_INFINITY} if none or without slopes.
     */
    double cast(Box start, double dx, double dy)
    {
        area.set(start.getX() + dx * HALF,
                 start.getY() + dy * HALF,
                 start.getWidth() + Math.abs(dx),
                 start.getHeight() + Math.abs(dy));
        final int count = find();
        final double x = start.getX();
        final double y = start.getMinY();
        double first = Double.POSITIVE_INFINITY;
        found = -1;
        for (int i = 0; i < count; i++)
        {
            final double fraction = cast(slopes[i], x, y, dx, dy);
            if (fraction < first)
            {
                first = fraction;
                found = i;
            }
        }
        return first;
    }

    /**
     * Casts a point along a displacement against the surface of a slope.
     *
     * @param slope The slope.
     * @param x The horizontal start of the point, in meters.
     * @param y The vertical start of the point, in meters.
     * @param dx The horizontal displacement, in meters.
     * @param dy The vertical displacement, in meters.
     * @return The fraction of the displacement in {@code [0, 1]} at the contact, {@link Double#POSITIVE_INFINITY} if
     *         none.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private static double cast(Slope slope, double x, double y, double dx, double dy)
    {
        final double minX = slope.getMinX();
        final double maxX = slope.getMaxX();
        final double left = slope.getSurfaceY(minX);
        final double rise = maxX > minX ? (slope.getSurfaceY(maxX) - left) / (maxX - minX) : 0.0;
        final double gap = y - (left + rise * (x - minX));
        final double rate = dy - rise * dx;
        double fraction = Double.POSITIVE_INFINITY;
        if (gap >= -TOLERANCE && rate < 0.0)
        {
            final double contact = Math.max(gap, 0.0) / -rate;
            final double at = x + contact * dx;
            if (contact <= 1.0 && at >= minX && at <= maxX)
            {
                fraction = contact;
            }
        }
        return fraction;
    }

    /**
     * Returns the surface of the slope of the last {@link #floor(Box, double, double, boolean)} or
     * {@link #cast(Box, double, double)} at a horizontal position.
     *
     * @param x The horizontal position, in meters.
     * @return The surface, in meters.
     */
    double getSurfaceY(double x)
    {
        return slopes[found].getSurfaceY(x);
    }

    /**
     * Writes the box of the slope of the last {@link #floor(Box, double, double, boolean)} or
     * {@link #cast(Box, double, double)} into a box.
     *
     * @param box The box written.
     */
    void toBox(Box box)
    {
        final Slope slope = slopes[found];
        box.set(slope.getX(), slope.getY(), slope.getWidth(), slope.getHeight());
    }

    /**
     * Keeps the shapes whose top is above a height, first in the buffer, in their order; the others follow them, so
     * every box of the buffer stays in it.
     *
     * @param shapes The found shapes.
     * @param count The number of found shapes.
     * @param top The highest top removed, in meters, {@link Double#NEGATIVE_INFINITY} to keep every shape.
     * @return The number of shapes kept.
     */
    static int keepAbove(Box[] shapes, int count, double top)
    {
        int kept = 0;
        for (int i = 0; i < count; i++)
        {
            final Box shape = shapes[i];
            if (shape.getMaxY() > top)
            {
                shapes[i] = shapes[kept];
                shapes[kept] = shape;
                kept++;
            }
        }
        return kept;
    }

    /**
     * Finds the slopes overlapping the area, growing the buffer when they do not fit.
     *
     * @return The number of slopes found, all in the buffer, {@code 0} without slopes.
     */
    private int find()
    {
        int count = query == null ? 0 : query.query(area, slopes);
        if (count > slopes.length)
        {
            final Slope[] grown = new Slope[Math.max(count, slopes.length * 2)];
            System.arraycopy(slopes, 0, grown, 0, slopes.length);
            for (int i = slopes.length; i < grown.length; i++)
            {
                grown[i] = new Slope();
            }
            slopes = grown;
            count = query.query(area, slopes);
        }
        return count;
    }
}
