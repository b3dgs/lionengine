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

import java.util.Arrays;

import com.b3dgs.lionengine.physics.Box;

/**
 * The outlines of the bodies of a step of {@link SolidObjects}, by body index (ADR-0307): the corners of the convex
 * shape of each body at the start and at the end of the step, as its {@link SolidBodies} gives them.
 *
 * <p>
 * The movers collide with an outline through the box it is seen as from a mover ({@link #toBox(int, boolean, Box, Box,
 * Box)}): on X, the extent of the outline within the rows of the mover box; on Y, its extent within the columns of the
 * mover box; an axis where the outline has no point within the band of the mover takes the extent of its corner or edge
 * nearest to the band. A side of that box is where the mover meets the outline moving along an axis, so the push-out of
 * the boxes applies to the outlines. The side of an outline a mover is on is decided by the separating axes of the two
 * shapes ({@link #side(int, boolean, Box, boolean)}). A body without an outline (a circle) is seen by its box. Nothing
 * is allocated once the arrays fit the busiest step. Runtime thread only.
 * </p>
 */
final class BodyOutlines
{
    /** A mover inside an outline by more than {@link MoverStarts#SLOP} along every separating axis: no side. */
    static final int INSIDE = 0;
    /** The bit of a mover on the left of an outline. */
    static final int LEFT = 1;
    /** The bit of a mover on the right of an outline. */
    static final int RIGHT = 2;
    /** The bit of a mover below an outline. */
    static final int BELOW = 4;
    /** The bit of a mover above an outline. */
    static final int ABOVE = 8;
    /**
     * The smallest component of the separating direction that puts a mover on a side along an axis: a direction
     * within about 6 degrees of an axis puts it on one side only.
     */
    private static final double COMPONENT = 0.1;

    /** Values of an outline: two per corner. */
    private static final int VALUES = 2 * SolidBodies.MAX_CORNERS;
    /** Fewest corners of an outline. */
    private static final int MIN_CORNERS = 3;
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The outlines at the start of the step, {@link #VALUES} values per body. */
    private double[] previous = new double[0];
    /** The outlines at the end of the step. */
    private double[] end = new double[0];
    /** The corners of each outline, {@code 0} for none. */
    private int[] corners = new int[0];
    /** The outline at the start read from a body. */
    private final double[] readPrevious = new double[VALUES];
    /** The outline at the end read from a body. */
    private final double[] readEnd = new double[VALUES];
    /** The lower bound of the last extent, in meters. */
    private double low;
    /** The upper bound of the last extent, in meters. */
    private double high;
    /** The largest separation found by {@link #side(int, boolean, Box, boolean)}, in meters. */
    private double separation;
    /** The side of the largest separation found by {@link #side(int, boolean, Box, boolean)}. */
    private int found;
    /** The side of the largest component of the direction of the last separation kept. */
    private int major;

    /**
     * Creates the outlines, none.
     */
    BodyOutlines()
    {
        super();
    }

    /**
     * Reads the outline of a body.
     *
     * @param bodies The bodies.
     * @param index The body index.
     * @throws IllegalStateException If the number of corners is not {@code 0} nor in {@code [3, MAX_CORNERS]}.
     */
    void read(SolidBodies bodies, int index)
    {
        if (index >= corners.length)
        {
            final int capacity = Math.max(index + 1, corners.length * 2);
            previous = Arrays.copyOf(previous, capacity * VALUES);
            end = Arrays.copyOf(end, capacity * VALUES);
            corners = Arrays.copyOf(corners, capacity);
        }
        final int count = bodies.getSolidOutline(index, readPrevious, readEnd);
        if (count != 0 && (count < MIN_CORNERS || count > SolidBodies.MAX_CORNERS))
        {
            throw new IllegalStateException("Outline of body " + bodies.getSolidId(index) + " has " + count
                                            + " corners");
        }
        corners[index] = count;
        System.arraycopy(readPrevious, 0, previous, index * VALUES, count * 2);
        System.arraycopy(readEnd, 0, end, index * VALUES, count * 2);
    }

    /**
     * Tells whether a body has an outline.
     *
     * @param index The body index, read.
     * @return {@code true} if the movers collide with its outline, {@code false} with its box.
     */
    boolean has(int index)
    {
        return corners[index] > 0;
    }

    /**
     * Tells whether the outline of a body moved during the step.
     *
     * @param index The body index, with an outline.
     * @return {@code true} if a corner differs between the start and the end of the step.
     */
    boolean isMoved(int index)
    {
        final int at = index * VALUES;
        for (int i = 0; i < corners[index] * 2; i++)
        {
            if (Double.compare(previous[at + i], end[at + i]) != 0)
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Writes the box of an outline seen from a mover: on X, the extent of the outline within the rows of the mover
     * box, on Y, its extent within the columns of the mover box; an axis where the outline has no point within the
     * band of the mover takes the extent of its corner or edge nearest to the band, the bounds of the box of the body
     * if none is found by rounding (the outline is then beyond the mover on the other axis).
     *
     * @param index The body index, with an outline.
     * @param atEnd {@code true} for the outline at the end of the step, {@code false} at the start.
     * @param mover The box of the mover.
     * @param bounds The box of the body at the same time.
     * @param seen The box seen from the mover, written.
     */
    void toBox(int index, boolean atEnd, Box mover, Box bounds, Box seen)
    {
        final double[] outline = atEnd ? end : previous;
        final double minX;
        final double maxX;
        final double rows = mover.getMinY();
        if (extent(outline, index, false, rows, mover.getMaxY()) || nearest(outline, index, false, rows))
        {
            minX = low;
            maxX = high;
        }
        else
        {
            minX = bounds.getMinX();
            maxX = bounds.getMaxX();
        }
        final double minY;
        final double maxY;
        final double columns = mover.getMinX();
        if (extent(outline, index, true, columns, mover.getMaxX()) || nearest(outline, index, true, columns))
        {
            minY = low;
            maxY = high;
        }
        else
        {
            minY = bounds.getMinY();
            maxY = bounds.getMaxY();
        }
        seen.set((minX + maxX) * HALF, (minY + maxY) * HALF, maxX - minX, maxY - minY);
    }

    /**
     * Returns the side of an outline a mover is on when it is beyond a side of the outline.
     *
     * @param vertical {@code true} for the top or bottom side, {@code false} for the left or right side.
     * @param positive {@code true} for the right or top side, {@code false} for the left or bottom side.
     * @return The bit {@link #RIGHT}, {@link #LEFT}, {@link #ABOVE} or {@link #BELOW}.
     */
    static int toSide(boolean vertical, boolean positive)
    {
        if (vertical)
        {
            return positive ? ABOVE : BELOW;
        }
        return positive ? RIGHT : LEFT;
    }

    /**
     * Returns the sides of an outline a mover box is on, by the separating axes of the two shapes: the axes X and Y and
     * the normals of the edges of the outline. The axis along which the mover is the most separated from the outline
     * (or the least deep in it) gives the direction from the outline to the mover; each component of that unit
     * direction of at least {@value #COMPONENT} puts the mover on a side: on the right for a positive horizontal one,
     * above for a positive vertical one, so a mover over a steep slope is both above it and beside it. The first axis
     * wins a tie, X before Y before the edges. A mover deeper than {@link MoverStarts#SLOP} along every axis is inside.
     *
     * @param index The body index, with an outline.
     * @param atEnd {@code true} for the outline at the end of the step, {@code false} at the start.
     * @param mover The box of the mover.
     * @param principal {@code true} to keep only the side of the largest component of the direction (X on a tie).
     * @return {@link #INSIDE}, or the bits of the sides among {@link #LEFT}, {@link #RIGHT}, {@link #BELOW} and
     *         {@link #ABOVE}.
     */
    int side(int index, boolean atEnd, Box mover, boolean principal)
    {
        final double[] outline = atEnd ? end : previous;
        final int count = corners[index];
        final int at = index * VALUES;
        separation = Double.NEGATIVE_INFINITY;
        found = INSIDE;
        separate(outline, index, mover, 1.0, 0.0);
        separate(outline, index, mover, 0.0, 1.0);
        for (int i = 0; i < count; i++)
        {
            final int a = at + 2 * i;
            final int b = at + 2 * ((i + 1) % count);
            final double edgeX = outline[b] - outline[a];
            final double edgeY = outline[b + 1] - outline[a + 1];
            final double length = Math.sqrt(edgeX * edgeX + edgeY * edgeY);
            if (length > 0.0)
            {
                separate(outline, index, mover, edgeY / length, -edgeX / length);
            }
        }
        if (separation < -MoverStarts.SLOP)
        {
            return INSIDE;
        }
        return principal ? major : found;
    }

    /**
     * Keeps the separation of a mover box from an outline along an axis, in both directions, if it is the largest.
     *
     * @param outline The outlines.
     * @param index The body index.
     * @param mover The box of the mover.
     * @param axisX The horizontal component of the unit axis.
     * @param axisY The vertical component of the unit axis.
     */
    private void separate(double[] outline, int index, Box mover, double axisX, double axisY)
    {
        final int count = corners[index];
        final int at = index * VALUES;
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < count; i++)
        {
            final double projection = outline[at + 2 * i] * axisX + outline[at + 2 * i + 1] * axisY;
            min = Math.min(min, projection);
            max = Math.max(max, projection);
        }
        final double center = mover.getX() * axisX + mover.getY() * axisY;
        final double radius = mover.getWidth() * HALF * Math.abs(axisX) + mover.getHeight() * HALF * Math.abs(axisY);
        keep(center - radius - max, axisX, axisY);
        keep(min - center - radius, -axisX, -axisY);
    }

    /**
     * Keeps a separation and its side if it is larger than the largest one.
     *
     * @param gap The separation, in meters, negative for a depth.
     * @param towardX The horizontal component of the direction from the outline to the mover.
     * @param towardY The vertical component of the direction from the outline to the mover.
     */
    private void keep(double gap, double towardX, double towardY)
    {
        if (gap > separation)
        {
            separation = gap;
            found = bit(towardX, RIGHT, LEFT) | bit(towardY, ABOVE, BELOW);
            if (Math.abs(towardX) >= Math.abs(towardY))
            {
                major = towardX > 0.0 ? RIGHT : LEFT;
            }
            else
            {
                major = towardY > 0.0 ? ABOVE : BELOW;
            }
        }
    }

    /**
     * Computes the extent of an outline on an axis at its extreme line across the axis nearest to a band it has no
     * point within: the corner or the edge of the outline closest to the band.
     *
     * @param outline The outlines.
     * @param index The body index.
     * @param vertical {@code true} for the extent on Y, {@code false} on X.
     * @param from The lower bound of the band, in meters.
     * @return {@code true} if the outline has a point on that line.
     */
    private boolean nearest(double[] outline, int index, boolean vertical, double from)
    {
        final int across = vertical ? 0 : 1;
        final int at = index * VALUES;
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < corners[index]; i++)
        {
            min = Math.min(min, outline[at + 2 * i + across]);
            max = Math.max(max, outline[at + 2 * i + across]);
        }
        final double line = from > max ? max : min;
        return extent(outline, index, vertical, line, line);
    }

    /**
     * Returns the side bit of a component of a direction.
     *
     * @param component The component of the unit direction.
     * @param positive The bit of a positive component.
     * @param negative The bit of a negative component.
     * @return The bit, {@code 0} for a component under {@value #COMPONENT}.
     */
    private static int bit(double component, int positive, int negative)
    {
        final int side;
        if (component >= COMPONENT)
        {
            side = positive;
        }
        else if (component <= -COMPONENT)
        {
            side = negative;
        }
        else
        {
            side = 0;
        }
        return side;
    }

    /**
     * Computes the extent of an outline on an axis within a band of the other axis, edges included, into
     * {@link #low} and {@link #high}.
     *
     * @param outline The outlines.
     * @param index The body index.
     * @param vertical {@code true} for the extent on Y within columns, {@code false} on X within rows.
     * @param from The lower bound of the band, in meters.
     * @param to The upper bound of the band, in meters.
     * @return {@code true} if the outline has a point within the band.
     */
    private boolean extent(double[] outline, int index, boolean vertical, double from, double to)
    {
        final int count = corners[index];
        final int at = index * VALUES;
        final int along = vertical ? 1 : 0;
        final int across = 1 - along;
        low = Double.POSITIVE_INFINITY;
        high = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < count; i++)
        {
            final int a = at + 2 * i;
            final int b = at + 2 * ((i + 1) % count);
            final double crossA = outline[a + across];
            final double crossB = outline[b + across];
            final double valueA = outline[a + along];
            final double valueB = outline[b + along];
            if (crossA >= from && crossA <= to)
            {
                include(valueA);
            }
            cross(crossA, valueA, crossB, valueB, from);
            cross(crossA, valueA, crossB, valueB, to);
        }
        return low <= high;
    }

    /**
     * Includes in the extent the point where an edge crosses a line of the band, if it crosses it.
     *
     * @param crossA The coordinate across the axis of the first corner.
     * @param valueA The coordinate along the axis of the first corner.
     * @param crossB The coordinate across the axis of the second corner.
     * @param valueB The coordinate along the axis of the second corner.
     * @param line The line, across the axis.
     */
    private void cross(double crossA, double valueA, double crossB, double valueB, double line)
    {
        final boolean up = crossA < line && crossB > line;
        if (up || crossA > line && crossB < line)
        {
            include(valueA + (valueB - valueA) * (line - crossA) / (crossB - crossA));
        }
    }

    /**
     * Includes a value in the extent.
     *
     * @param value The value, in meters.
     */
    private void include(double value)
    {
        low = Math.min(low, value);
        high = Math.max(high, value);
    }
}
