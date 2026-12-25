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
package com.b3dgs.lionengine.examples.tilemap;

import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileMarks;
import com.b3dgs.lionengine.traits.HangKind;

/**
 * The hanging lines of {@link RopeExample}: the three kinds of the game and the marks of the cells of its map.
 */
final class RopeLines
{
    /** First column of the upper rope. */
    private static final int UPPER_COLUMN = 2;
    /** Cells of the upper rope. */
    private static final int UPPER_CELLS = 4;
    /** First column of the lower rope. */
    private static final int LOWER_COLUMN = 4;
    /** Cells of the lower rope. */
    private static final int LOWER_CELLS = 7;
    /** First column of the sloping rope. */
    private static final int SLOPE_COLUMN = 12;
    /** Cells of the sloping rope that go down, one row each, before its flat cell. */
    private static final int SLOPE_CELLS = 2;

    /**
     * Private constructor.
     */
    private RopeLines()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the kinds: the rope (kind {@code 0}, moved along, not climbed) and the edge (kind {@code 1}, climbed,
     * not moved along), both at the top of their cells, and the sloping rope (kind {@code 2}, moved along, not
     * climbed), which follows the slopes of its cells.
     *
     * @return The kinds, by index.
     */
    static HangKind[] createKinds()
    {
        return new HangKind[]
        {
            HangKind.rope(RopeExample.ROPE_MARK), HangKind.ledge(RopeExample.EDGE_MARK),
            HangKind.surface(RopeExample.SLOPE_MARK, true, false)
        };
    }

    /**
     * Creates the marks of the cells of the map: the two ropes, the edge of the ledge and the sloping rope.
     *
     * @param map The map.
     * @return The marks.
     */
    static TileMarks createMarks(TileMap map)
    {
        final TileMarks marks = new TileMarks(map);
        mark(marks, UPPER_COLUMN, (int) RopeExample.UPPER_ROPE - 1, UPPER_CELLS);
        mark(marks, LOWER_COLUMN, (int) RopeExample.LOWER_ROPE - 1, LOWER_CELLS);
        marks.set((int) RopeExample.LEDGE_LEFT, (int) RopeExample.LEDGE_TOP - 1, RopeExample.EDGE_MARK);
        for (int i = 0; i <= SLOPE_CELLS; i++)
        {
            marks.set(SLOPE_COLUMN + i, getSlopeRow(i), RopeExample.SLOPE_MARK);
        }
        return marks;
    }

    /**
     * Sets the tiles of the sloping rope: a slope of 45 degrees down to the right in each of its cells but the last
     * one, flat and without tile.
     *
     * @param map The map.
     */
    static void setSlopes(TileMap map)
    {
        map.getTileset().setSlope(RopeExample.SLOPE, 1.0, 0.0);
        for (int i = 0; i < SLOPE_CELLS; i++)
        {
            map.set(SLOPE_COLUMN + i, getSlopeRow(i), RopeExample.SLOPE);
        }
    }

    /**
     * Returns the row of a cell of the sloping rope.
     *
     * @param cell The index of the cell, from the left.
     * @return The row.
     */
    private static int getSlopeRow(int cell)
    {
        return (int) RopeExample.SLOPE_TOP - 1 - cell;
    }

    /**
     * Marks a rope over a run of cells of a row.
     *
     * @param marks The marks.
     * @param column The first column.
     * @param row The row.
     * @param cells The cells.
     */
    private static void mark(TileMarks marks, int column, int row, int cells)
    {
        for (int tx = column; tx < column + cells; tx++)
        {
            marks.set(tx, row, RopeExample.ROPE_MARK);
        }
    }
}
