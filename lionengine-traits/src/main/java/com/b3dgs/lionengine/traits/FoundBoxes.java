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
import com.b3dgs.lionengine.physics.ShapeQuery;

/**
 * The boxes a mover overlaps, and the three questions a push-out asks about them: the lowest lower bound, the highest
 * upper bound, and the box at a bound (REQ-STD-010, ADR-0463).
 *
 * <p>
 * Filled with the shapes of a {@link ShapeQuery} by {@link #find(ShapeQuery, Box)}, as {@link TilePass} does, or box by
 * box by {@link #getFree()} and {@link #add()}, as {@link SolidPass} does with the objects it accepts. It grows as a
 * {@link com.b3dgs.lionengine.physics.BoxBuffer}, and also reorders its boxes to forget some; it holds them itself
 * rather than over such a buffer, which would copy a reference for each box found at each query of each mover.
 * Allocates nothing once the boxes fit (a warm-up cost). Runtime thread only.
 * </p>
 */
final class FoundBoxes
{
    /** No box. */
    static final int NONE = -1;

    /** The boxes: the found ones first, in the order they were found, then the free ones. */
    private Box[] boxes = new Box[0];
    /** The number of boxes found. */
    private int count;

    /**
     * Creates an empty set.
     */
    FoundBoxes()
    {
        super();
    }

    /**
     * Finds the shapes overlapping an area, in place of the boxes found before.
     *
     * @param query The shapes, {@code null} for none.
     * @param area The area.
     * @return The number of boxes found.
     */
    int find(ShapeQuery query, Box area)
    {
        count = query == null ? 0 : query.query(area, boxes);
        if (count > boxes.length)
        {
            reserve(count);
            count = query.query(area, boxes);
        }
        return count;
    }

    /**
     * Makes room for boxes added one by one, keeping those found.
     *
     * @param capacity The number of boxes that must fit.
     */
    void reserve(int capacity)
    {
        if (boxes.length < capacity)
        {
            final Box[] grown = new Box[Math.max(capacity, boxes.length * 2)];
            System.arraycopy(boxes, 0, grown, 0, boxes.length);
            for (int i = boxes.length; i < grown.length; i++)
            {
                grown[i] = new Box();
            }
            boxes = grown;
        }
    }

    /**
     * Forgets the boxes found.
     */
    void clear()
    {
        count = 0;
    }

    /**
     * Returns the box the next {@link #add()} adds, to write before it.
     *
     * @return The box, within the capacity reserved.
     */
    Box getFree()
    {
        return boxes[count];
    }

    /**
     * Adds the box of {@link #getFree()} after those found.
     */
    void add()
    {
        count++;
    }

    /**
     * Returns the number of boxes found.
     *
     * @return The number of boxes.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns a box found.
     *
     * @param index The index of the box, under {@link #getCount()}.
     * @return The box, valid until the next find.
     */
    Box get(int index)
    {
        return boxes[index];
    }

    /**
     * Moves a box found among the kept ones: it takes the place of the first box not kept, which takes its place.
     *
     * @param index The index of the box.
     * @param kept The number of boxes kept before it, at most the index.
     */
    void keep(int index, int kept)
    {
        final Box box = boxes[index];
        boxes[index] = boxes[kept];
        boxes[kept] = box;
    }

    /**
     * Forgets the boxes found after the first ones.
     *
     * @param kept The number of boxes kept, at most {@link #getCount()}.
     */
    void truncate(int kept)
    {
        count = kept;
    }

    /**
     * Keeps the boxes whose top is above a height, in their order.
     *
     * @param top The highest top forgotten, in meters, {@link Double#NEGATIVE_INFINITY} to keep every box.
     * @return The number of boxes kept.
     */
    int keepAbove(double top)
    {
        int kept = 0;
        for (int i = 0; i < count; i++)
        {
            if (boxes[i].getMaxY() > top)
            {
                keep(i, kept);
                kept++;
            }
        }
        count = kept;
        return kept;
    }

    /**
     * Returns the lowest lower bound on an axis, among the boxes whose lower bound is at or over a value.
     *
     * @param vertical {@code true} for Y, {@code false} for X.
     * @param over The lowest lower bound accepted, {@link Double#NEGATIVE_INFINITY} for every box.
     * @return The lowest lower bound, in meters, {@link Double#POSITIVE_INFINITY} if none.
     */
    double lowest(boolean vertical, double over)
    {
        double limit = Double.POSITIVE_INFINITY;
        for (int i = 0; i < count; i++)
        {
            final Box box = boxes[i];
            final double bound = vertical ? box.getMinY() : box.getMinX();
            if (bound >= over)
            {
                limit = Math.min(limit, bound);
            }
        }
        return limit;
    }

    /**
     * Returns the highest upper bound on an axis, among the boxes whose upper bound is at or under a value.
     *
     * @param vertical {@code true} for Y, {@code false} for X.
     * @param under The highest upper bound accepted, {@link Double#POSITIVE_INFINITY} for every box.
     * @return The highest upper bound, in meters, {@link Double#NEGATIVE_INFINITY} if none.
     */
    double highest(boolean vertical, double under)
    {
        double limit = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < count; i++)
        {
            final Box box = boxes[i];
            final double bound = vertical ? box.getMaxY() : box.getMaxX();
            if (bound <= under)
            {
                limit = Math.max(limit, bound);
            }
        }
        return limit;
    }

    /**
     * Returns the box one of whose bounds on an axis is a limit, the nearest to a center on the other axis, the first
     * found on a tie.
     *
     * @param vertical {@code true} for a bound on Y (a floor or a ceiling), {@code false} on X (a wall).
     * @param limit The bound the mover was put against, in meters.
     * @param center The center of the mover on the other axis, in meters.
     * @param under The highest top of an accepted box, in meters, {@link Double#POSITIVE_INFINITY} for every box.
     * @return The index of the box, {@link #NONE} if none.
     */
    int nearest(boolean vertical, double limit, double center, double under)
    {
        int nearest = NONE;
        double distance = Double.POSITIVE_INFINITY;
        for (int i = 0; i < count; i++)
        {
            final Box box = boxes[i];
            final double gap = Math.abs((vertical ? box.getX() : box.getY()) - center);
            if (isAt(box, vertical, limit) && box.getMaxY() <= under && gap < distance)
            {
                distance = gap;
                nearest = i;
            }
        }
        return nearest;
    }

    /**
     * Tells whether a bound of a box is a limit.
     *
     * @param box The box.
     * @param vertical {@code true} for the bounds on Y, {@code false} on X.
     * @param limit The limit.
     * @return {@code true} if its lower or its upper bound on the axis is the limit.
     */
    private static boolean isAt(Box box, boolean vertical, double limit)
    {
        final double min = vertical ? box.getMinY() : box.getMinX();
        final double max = vertical ? box.getMaxY() : box.getMaxX();
        return Double.compare(min, limit) == 0 || Double.compare(max, limit) == 0;
    }
}
