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
 * A slope meets a point whose X is in its box, edges included, where the slope has a floor ({@link
 * Slope#hasFloor(double)}), and only from above: the point at the vertical reference of the mover must be at or above
 * the surface at its end X, less the steepness {@code k} of the slope times the horizontal move of the step and
 * {@value #TOLERANCE} m, so that a point that stood on any floor of slopes is never under that limit, across the seams
 * of the cells too. The steepness of a slope is {@code max(1, |rise / run|)} of its line in meters ({@link
 * #getSteepness(Slope)}): every allowance of a slope of 45 degrees or gentler is that of a 45 degrees slope, as before
 * the steep slopes (REQ-STD-023, ADR-0423).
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
    /** The steepness of the steepest slope, of heights {@code -1} and {@code 2}. */
    private static final double MAX_STEEPNESS = Slope.MAX_HEIGHT - Slope.MIN_HEIGHT;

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
    /** Half the width of the box of the mover plus its horizontal move, in meters. */
    private double span;
    /** {@code true} if the mover was grounded at the previous step, so it snaps down onto the slopes. */
    private boolean grounded;
    /** The steepness of the steepest slope the point of the last {@link #isOn(double, double, double)} is on. */
    private double steepness = 1.0;
    /** The horizontal start of the cast point, in meters. */
    private double castX;
    /** The vertical start of the cast point, in meters. */
    private double castY;
    /** The horizontal displacement of the cast, in meters. */
    private double castDx;
    /** The vertical displacement of the cast, in meters. */
    private double castDy;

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
     * climbing), or, for a mover grounded at the previous step, over it by at most the reach of the slope, its
     * steepness times half the width of its box plus its horizontal move, plus {@value #TOLERANCE} m (descending). The
     * steepness of each allowance is the larger of those of the slope met and of the slope the point stood on, so a
     * point crossing the seam between two slopes meets the second one. The slopes searched are those overlapping its
     * end box, extended down by the reach of the steepest slope for a grounded mover.
     *
     * @param end The box of the mover at its end position.
     * @param reference The bottom of its box at its vertical reference, in meters.
     * @param move The absolute horizontal move of the step, in meters.
     * @param grounded {@code true} if the mover was grounded at the previous step.
     * @param stood The steepness of the slope its point stood on at its reference, {@code 0} or {@code 1} if none.
     * @return The surface under the point, in meters, {@link Double#NEGATIVE_INFINITY} if none or without slopes.
     */
    double floor(Box end, double reference, double move, boolean grounded, double stood)
    {
        bottom = end.getMinY();
        this.reference = reference;
        moveX = move;
        this.grounded = grounded;
        span = end.getWidth() * HALF + move;
        final double low = grounded ? bottom - (MAX_STEEPNESS * span + TOLERANCE) : bottom;
        final double top = end.getMaxY();
        area.set(end.getX(), (low + top) * HALF, end.getWidth(), top - low);
        final int count = find();
        final double x = end.getX();
        double surface = Double.NEGATIVE_INFINITY;
        found = -1;
        for (int i = 0; i < count; i++)
        {
            final Slope slope = slopes[i];
            if (x >= slope.getMinX() && x <= slope.getMaxX() && slope.hasFloor(x))
            {
                final double height = slope.getSurfaceY(x);
                if (height > surface && isMet(height, Math.max(getSteepness(slope), stood)))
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
     * boolean, double)}.
     *
     * @param surface The surface under the end point, in meters.
     * @param slope The steepness of its slope, {@code 1} or more.
     * @return {@code true} if the point came from above it and ends under it, or over it within the reach.
     */
    private boolean isMet(double surface, double slope)
    {
        final boolean above = reference >= surface - slope * moveX - TOLERANCE;
        final boolean under = bottom < surface;
        final boolean near = grounded && bottom - surface <= slope * span + TOLERANCE;
        return above && (under || near);
    }

    /**
     * Tells whether a point stands on a slope: its X in the box of a slope having a floor there, its Y on the surface
     * there within {@value #TOLERANCE} m; the steepness of the steepest slope it stands on is kept ({@link
     * #getSteepness()}).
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
        steepness = 1.0;
        boolean on = false;
        for (int i = 0; i < count; i++)
        {
            final Slope slope = slopes[i];
            final boolean inside = x >= slope.getMinX() && x <= slope.getMaxX() && slope.hasFloor(x);
            if (inside && Math.abs(slope.getSurfaceY(x) - y) <= TOLERANCE)
            {
                on = true;
                steepness = Math.max(steepness, getSteepness(slope));
            }
        }
        return on;
    }

    /**
     * Returns the steepness of the steepest slope the point of the last {@link #isOn(double, double, double)} stands
     * on.
     *
     * @return The steepness, {@code 1} or more, {@code 1} if the point is on no slope.
     */
    double getSteepness()
    {
        return steepness;
    }

    /**
     * Returns the steepness of a slope: the absolute rise over the run of its line in meters, {@code 1} at least, so
     * that a slope of 45 degrees or gentler has the allowances of a slope of 45 degrees (REQ-STD-023, ADR-0423).
     *
     * @param slope The slope.
     * @return The steepness, in {@code [1, 3]} for a square box, {@code 1} for a box without width.
     */
    static double getSteepness(Slope slope)
    {
        final double width = slope.getWidth();
        double found = 1.0;
        if (width > 0.0)
        {
            found = Math.max(found, Math.abs(slope.getGradient()) * slope.getHeight() / width);
        }
        return found;
    }

    /**
     * Casts the point of a box, the middle of its bottom, along a displacement against the surfaces of the slopes its
     * path crosses: a surface is met from above only, the point at or above the line of the surface at the start
     * (within {@value #TOLERANCE} m) and moving down relative to it, at an X in the box of the slope where it has a
     * floor; the surface of a steep slope is its line inside the box and the top of the box where the line is above it
     * ({@link Slope#getSurfaceY(double)}).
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
        castX = start.getX();
        castY = start.getMinY();
        castDx = dx;
        castDy = dy;
        double first = Double.POSITIVE_INFINITY;
        found = -1;
        for (int i = 0; i < count; i++)
        {
            final double fraction = cast(slopes[i]);
            if (fraction < first)
            {
                first = fraction;
                found = i;
            }
        }
        return first;
    }

    /**
     * Casts the point of the last {@link #cast(Box, double, double)} against the surface of a slope: its sloped part,
     * where its line is in the box, and its flat part, the top of the box where its line is above it.
     *
     * @param slope The slope.
     * @return The fraction of the displacement in {@code [0, 1]} at the first contact, {@link Double#POSITIVE_INFINITY}
     *         if none.
     */
    private double cast(Slope slope)
    {
        final double fraction;
        if (slope.getWidth() > 0.0 && Double.compare(slope.getGradient(), 0.0) != 0)
        {
            fraction = castInclined(slope);
        }
        else if (slope.getLeft() >= 0.0)
        {
            final double minX = slope.getMinX();
            fraction = castLine(minX, slope.getSurfaceY(minX), 0.0, minX, slope.getMaxX());
        }
        else
        {
            fraction = Double.POSITIVE_INFINITY;
        }
        return fraction;
    }

    /**
     * Casts the point of the last {@link #cast(Box, double, double)} against the surface of an inclined slope of a box
     * with a width: the part of its line in the box, and the top of the box where its line is above it.
     *
     * @param slope The slope, its gradient not {@code 0}, its width positive.
     * @return The fraction of the displacement in {@code [0, 1]} at the first contact, {@link Double#POSITIVE_INFINITY}
     *         if none.
     */
    private double castInclined(Slope slope)
    {
        final double minX = slope.getMinX();
        final double maxX = slope.getMaxX();
        final double width = slope.getWidth();
        final double gradient = slope.getGradient();
        final double left = slope.getLeft();
        final double bottomU = -left / gradient;
        final double topU = (1.0 - left) / gradient;
        final double fromU = Math.clamp(Math.min(bottomU, topU), 0.0, 1.0);
        final double toU = Math.clamp(Math.max(bottomU, topU), 0.0, 1.0);
        final double from = fromU > 0.0 ? minX + fromU * width : minX;
        final double to = toU < 1.0 ? minX + toU * width : maxX;
        double fraction = Double.POSITIVE_INFINITY;
        if (to > from)
        {
            final double fromHeight = fromU > 0.0 ? left + gradient * fromU : left;
            final double toHeight = toU < 1.0 ? left + gradient * toU : slope.getRight();
            final double fromY = slope.getMinY() + fromHeight * slope.getHeight();
            final double toY = slope.getMinY() + toHeight * slope.getHeight();
            fraction = castLine(from, fromY, (toY - fromY) / (to - from), from, to);
        }
        if (gradient > 0.0 && toU < 1.0)
        {
            fraction = Math.min(fraction, castLine(to, slope.getMaxY(), 0.0, to, maxX));
        }
        else if (gradient < 0.0 && fromU > 0.0)
        {
            fraction = Math.min(fraction, castLine(minX, slope.getMaxY(), 0.0, minX, from));
        }
        return fraction;
    }

    /**
     * Casts the point of the last {@link #cast(Box, double, double)} against a segment of a surface.
     *
     * @param x The horizontal coordinate of a point of the line of the segment, in meters.
     * @param y The vertical coordinate of that point, in meters.
     * @param rise The rise of the line over its run.
     * @param from The left end of the segment, in meters.
     * @param to The right end of the segment, in meters.
     * @return The fraction of the displacement in {@code [0, 1]} at the contact, {@link Double#POSITIVE_INFINITY} if
     *         none.
     */
    private double castLine(double x, double y, double rise, double from, double to)
    {
        final double gap = castY - (y + rise * (castX - x));
        final double rate = castDy - rise * castDx;
        double fraction = Double.POSITIVE_INFINITY;
        if (gap >= -TOLERANCE && rate < 0.0)
        {
            final double contact = Math.max(gap, 0.0) / -rate;
            final double at = castX + contact * castDx;
            if (contact <= 1.0 && at >= from && at <= to)
            {
                fraction = contact;
            }
        }
        return fraction;
    }

    /**
     * Returns the surface of the slope of the last {@link #floor(Box, double, double, boolean, double)} or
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
     * Writes the box of the slope of the last {@link #floor(Box, double, double, boolean, double)} or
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
