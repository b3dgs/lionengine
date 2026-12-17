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
import com.b3dgs.lionengine.physics.SideQuery;
import com.b3dgs.lionengine.physics.SidedBox;
import com.b3dgs.lionengine.physics.TileSides;

/**
 * The sided cells of the push-out of {@link CollisionSystem}: finds the solid sides a mover crosses from outside
 * between its previous and its end position (REQ-MAP-021, REQ-STD-023, ADR-0424).
 *
 * <p>
 * A side of a cell blocks a mover only when the box of the mover was beyond it at its previous position: at or left
 * of the left edge of the cell (within {@value #TOLERANCE} m) for {@link TileSides#LEFT}, at or right of its right
 * edge for {@link TileSides#RIGHT}, at or under its bottom edge for {@link TileSides#BOTTOM}, and with its bottom at or
 * above the top of the cell for {@link TileSides#TOP} (the one-way rule, without tolerance, as for a platform), and
 * when its box at the end position overlaps the cell strictly. A mover already inside a cell is not pushed by a side
 * it was not beyond.
 * </p>
 *
 * <p>
 * Allocates nothing per step: the result buffer starts empty and grows to {@code max(count, 2 * length)} cells when a
 * query returns more cells than it holds (a warm-up cost), then the query is repeated. Runtime thread only.
 * </p>
 */
final class SidePass
{
    /** The margin of the side tests, in meters. */
    static final double TOLERANCE = SolidPass.TOLERANCE;
    /** No cell. */
    private static final SidedBox[] NO_CELLS = new SidedBox[0];

    /** The cells found. */
    private SidedBox[] cells = NO_CELLS;
    /** The sided cells, {@code null} for none. */
    private SideQuery query;
    /** The cell of the last limit found, {@code -1} if none. */
    private int found = -1;
    /** The last limit found, in meters. */
    private double last;

    /**
     * Creates the pass, without sided cells.
     */
    SidePass()
    {
        super();
    }

    /**
     * Returns the sided cells.
     *
     * @return The side query, {@code null} for none.
     */
    SideQuery getQuery()
    {
        return query;
    }

    /**
     * Sets the sided cells.
     *
     * @param query The side query, {@code null} for none.
     */
    void setQuery(SideQuery query)
    {
        this.query = query;
    }

    /**
     * Tells whether sided cells are set.
     *
     * @return {@code true} if a side query is set.
     */
    boolean isSet()
    {
        return query != null;
    }

    /**
     * Returns the side a mover meets on X: for a mover moving right, the lowest left edge of the cells whose left side
     * is solid and that its previous box was left of; for a mover moving left, the highest right edge of the cells
     * whose right side is solid and that its previous box was right of.
     *
     * @param end The box of the mover at its end X and its vertical reference.
     * @param previousMin The left edge of the box at its previous X, in meters.
     * @param previousMax The right edge of the box at its previous X, in meters.
     * @param right {@code true} for a mover moving right, {@code false} left.
     * @return The edge, in meters, {@link Double#POSITIVE_INFINITY} moving right or {@link Double#NEGATIVE_INFINITY}
     *         moving left if none.
     */
    double wall(Box end, double previousMin, double previousMax, boolean right)
    {
        final int count = find(end);
        double limit = right ? Double.POSITIVE_INFINITY : Double.NEGATIVE_INFINITY;
        found = -1;
        for (int i = 0; i < count; i++)
        {
            final SidedBox cell = cells[i];
            final double edge = right ? cell.getMinX() : cell.getMaxX();
            final boolean beyond = right ? previousMax <= edge + TOLERANCE : previousMin >= edge - TOLERANCE;
            final boolean nearer = right ? edge < limit : edge > limit;
            if (cell.has(right ? TileSides.LEFT : TileSides.RIGHT) && beyond && nearer)
            {
                limit = edge;
                found = i;
            }
        }
        last = limit;
        return limit;
    }

    /**
     * Returns the lowest bottom edge of the cells whose bottom side is solid and that the previous box of a mover
     * moving up was under.
     *
     * @param end The box of the mover at its end position.
     * @param previousTop The top of the box at its vertical reference, in meters.
     * @return The bottom edge, in meters, {@link Double#POSITIVE_INFINITY} if none.
     */
    double ceiling(Box end, double previousTop)
    {
        final int count = find(end);
        double limit = Double.POSITIVE_INFINITY;
        found = -1;
        for (int i = 0; i < count; i++)
        {
            final SidedBox cell = cells[i];
            final double edge = cell.getMinY();
            if (cell.has(TileSides.BOTTOM) && previousTop <= edge + TOLERANCE && edge < limit)
            {
                limit = edge;
                found = i;
            }
        }
        last = limit;
        return limit;
    }

    /**
     * Returns the highest top edge of the cells whose top side is solid and whose top is at or under the previous
     * bottom of a mover moving down, by the rule of the one-way platforms.
     *
     * @param end The box of the mover at its end position, extended down by its snap reach.
     * @param previousBottom The bottom of the box at its vertical reference, in meters.
     * @return The top edge, in meters, {@link Double#NEGATIVE_INFINITY} if none.
     */
    double floor(Box end, double previousBottom)
    {
        final int count = find(end);
        double limit = Double.NEGATIVE_INFINITY;
        found = -1;
        for (int i = 0; i < count; i++)
        {
            final SidedBox cell = cells[i];
            final double edge = cell.getMaxY();
            if (cell.has(TileSides.TOP) && edge <= previousBottom && edge > limit)
            {
                limit = edge;
                found = i;
            }
        }
        last = limit;
        return limit;
    }

    /**
     * Returns the shape a mover was put against: a solid shape when one was found, else the box of the cell of the last
     * limit found when that limit is the bound.
     *
     * @param shape The solid shape found, {@code null} for none.
     * @param box The box written with the cell.
     * @param limit The bound the mover was put against, in meters.
     * @return The shape, the box, or {@code null} if neither holds the bound.
     */
    Box or(Box shape, Box box, double limit)
    {
        Box written = shape;
        if (shape == null && found >= 0 && Double.compare(last, limit) == 0)
        {
            cells[found].toBox(box);
            written = box;
        }
        return written;
    }

    /**
     * Finds the sided cells overlapping an area, growing the buffer when they do not fit.
     *
     * @param area The area.
     * @return The number of cells found, all in the buffer, {@code 0} without sided cells.
     */
    int find(Box area)
    {
        int count = query == null ? 0 : query.query(area, cells);
        if (count > cells.length)
        {
            final SidedBox[] grown = new SidedBox[Math.max(count, cells.length * 2)];
            System.arraycopy(cells, 0, grown, 0, cells.length);
            for (int i = cells.length; i < grown.length; i++)
            {
                grown[i] = new SidedBox();
            }
            cells = grown;
            count = query.query(area, cells);
        }
        return count;
    }

    /**
     * Returns a cell of the last {@link #find(Box)}.
     *
     * @param index The index, under the count found.
     * @return The cell, owned by the pass.
     */
    SidedBox get(int index)
    {
        return cells[index];
    }
}
