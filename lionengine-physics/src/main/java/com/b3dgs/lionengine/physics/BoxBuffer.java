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

package com.b3dgs.lionengine.physics;

/**
 * The boxes found by a {@link ShapeQuery} over an area, in a buffer that grows until they all fit (REQ-PHYS-001,
 * ADR-0083, ADR-0463).
 *
 * <p>
 * A {@link ShapeQuery} writes into the boxes of its caller and returns the number of shapes it found even when it
 * exceeds them; this buffer owns the boxes, grows and queries again when they do not fit. It starts empty, grows to
 * {@code max(count, 2 * capacity)} boxes and never shrinks, so a query allocates only while the buffer warms up. A
 * caller that needs the boxes of two queries at the same time owns two buffers.
 * </p>
 *
 * <p>
 * Not thread-safe: a buffer is owned by one caller, on the thread of the queries it is given (the runtime thread for
 * the shapes of a world).
 * </p>
 *
 * @since 11.0.0
 */
public final class BoxBuffer
{
    /** No box. */
    private static final Box[] NO_BOXES = new Box[0];

    /** The boxes, those of the last query first. */
    private Box[] boxes = NO_BOXES;
    /** The number of boxes of the last query. */
    private int count;

    /**
     * Creates an empty buffer.
     */
    public BoxBuffer()
    {
        super();
    }

    /**
     * Finds the shapes overlapping an area, in place of those of the last query. Allocates only when the buffer grows.
     *
     * @param query The shapes, not kept.
     * @param area The area, in meters, read only and not kept.
     * @return The number of shapes found, each one read by {@link #get(int)}, in the order of the query.
     * @throws IllegalArgumentException If an argument is {@code null}; the boxes of the last query are kept.
     */
    public int query(ShapeQuery query, Box area)
    {
        if (query == null || area == null)
        {
            throw new IllegalArgumentException("Shape query or area is null");
        }
        int found = query.query(area, boxes);
        if (found > boxes.length)
        {
            grow(found);
            found = query.query(area, boxes);
        }
        count = found;
        return found;
    }

    /**
     * Returns a box of the last query.
     *
     * @param index The index of the box, in the order of the query.
     * @return The box, owned by the buffer and written again by the next query: read it, copy it, do not keep it.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCount())}.
     */
    public Box get(int index)
    {
        if (index >= count)
        {
            throw new IndexOutOfBoundsException("Box " + index + " of " + count);
        }
        return boxes[index];
    }

    /**
     * Returns the number of boxes of the last query.
     *
     * @return The number of boxes, {@code 0} before the first query.
     */
    public int getCount()
    {
        return count;
    }

    /**
     * Grows the buffer, keeping its boxes.
     *
     * @param minimum The number of boxes that must fit, more than the buffer holds.
     */
    private void grow(int minimum)
    {
        final Box[] grown = new Box[Math.max(minimum, boxes.length * 2)];
        System.arraycopy(boxes, 0, grown, 0, boxes.length);
        for (int i = boxes.length; i < grown.length; i++)
        {
            grown[i] = new Box();
        }
        boxes = grown;
    }
}
