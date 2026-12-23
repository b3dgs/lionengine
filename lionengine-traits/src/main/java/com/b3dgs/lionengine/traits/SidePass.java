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
 * of the left edge of the cell for {@link TileSides#LEFT}, at or right of its right edge for {@link TileSides#RIGHT},
 * at or under its bottom edge for {@link TileSides#BOTTOM}, and with its bottom at or above the top of the cell for
 * {@link TileSides#TOP} (the one-way rule, as for a platform), each within {@value #TOLERANCE} m (ADR-0489), and when
 * its box at the end position overlaps the cell strictly. A mover already inside a cell is not pushed by a side it was
 * not beyond.
 * </p>
 *
 * <p>
 * The cells that stop the mover are given as {@link FoundBoxes}, like the solid shapes and the objects, so that the
 * bound and the shape to report are asked the same way of each (ADR-0476). Allocates nothing per step once its buffers
 * fit (a warm-up cost). Runtime thread only.
 * </p>
 */
final class SidePass
{
    /** The margin of the side tests, in meters. */
    static final double TOLERANCE = SolidPass.TOLERANCE;

    /** The cells found. */
    private final SideBuffer cells = new SideBuffer();
    /** The boxes of the cells that stop the mover. */
    private final FoundBoxes blocking = new FoundBoxes();
    /** The sided cells, {@code null} for none. */
    private SideQuery query;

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
     * Finds the cells whose solid side stops a mover: those that overlap its box, whose side is solid and that it was
     * beyond at its previous position.
     *
     * @param end The box of the mover at its end position: its rows on X ({@link TilePushOut#toRows(Box, Box)}),
     *            its columns on Y ({@link TilePushOut#toColumns(Box, Box)}), extended down by its snap reach for a
     *            floor.
     * @param side The side met, one of the sides of {@link TileSides}.
     * @param previous The bound of the box that meets this side, at its previous X or at its vertical reference, in
     *            meters: its right for {@link TileSides#LEFT}, its left for {@link TileSides#RIGHT}, its top for {@link
     *            TileSides#BOTTOM}, its bottom for {@link TileSides#TOP}.
     * @return The boxes of the cells, owned by the pass, in the order of the query: the bound and the cell to report
     *         are asked of them as of the solid shapes.
     */
    FoundBoxes block(Box end, int side, double previous)
    {
        final int count = find(end);
        blocking.clear();
        blocking.reserve(count);
        for (int i = 0; i < count; i++)
        {
            final SidedBox cell = cells.get(i);
            if (cell.has(side) && isBeyond(cell, side, previous))
            {
                cell.toBox(blocking.getFree());
                blocking.add();
            }
        }
        return blocking;
    }

    /**
     * Returns the cells of the last {@link #block(Box, int, double)}.
     *
     * @return The boxes of the cells, owned by the pass.
     */
    FoundBoxes getBlocking()
    {
        return blocking;
    }

    /**
     * Tells whether a mover was beyond a side of a cell.
     *
     * @param cell The cell.
     * @param side The side, one of the sides of {@link TileSides}.
     * @param previous The bound of the mover that meets this side, in meters.
     * @return {@code true} if the mover comes from outside, within {@value #TOLERANCE} m.
     */
    private static boolean isBeyond(SidedBox cell, int side, double previous)
    {
        return switch (side)
        {
            case TileSides.LEFT -> previous <= cell.getMinX() + TOLERANCE;
            case TileSides.RIGHT -> previous >= cell.getMaxX() - TOLERANCE;
            case TileSides.BOTTOM -> previous <= cell.getMinY() + TOLERANCE;
            default -> previous >= cell.getMaxY() - TOLERANCE;
        };
    }

    /**
     * Finds the sided cells overlapping an area.
     *
     * @param area The area.
     * @return The number of cells found, {@code 0} without sided cells.
     */
    int find(Box area)
    {
        return cells.query(query, area);
    }

    /**
     * Returns a cell of the last {@link #find(Box)}.
     *
     * @param index The index, under the count found.
     * @return The cell, owned by the pass.
     */
    SidedBox get(int index)
    {
        return cells.get(index);
    }
}
