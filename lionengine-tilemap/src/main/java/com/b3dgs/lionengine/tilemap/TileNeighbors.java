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
package com.b3dgs.lionengine.tilemap;

/**
 * The neighbors of a cell by bit of the neighbor mask of {@link AutoTileRules}, north then clockwise: the 8 cells
 * around it on a grid of rows and columns, squares and diamonds alike, or the 6 cells around a hexagon, whose places
 * depend on the row or the column being shifted (REQ-MAP-029, ADR-0616). Shifted rows have no neighbor to the north nor
 * to the south, shifted columns none to the east nor to the west.
 */
final class TileNeighbors
{
    /** Number of bits of a mask. */
    static final int COUNT = 8;

    /** Offsets on a grid of rows and columns: the column then the row of each neighbor. */
    private static final int[] GRID =
    {
        0, 1, 1, 1, 1, 0, 1, -1, 0, -1, -1, -1, -1, 0, -1, 1
    };
    /** Offsets in a row shifted to the right, no offset for no neighbor. */
    private static final int[] ROW_SHIFTED =
    {
        0, 0, 1, 1, 1, 0, 1, -1, 0, 0, 0, -1, -1, 0, 0, 1
    };
    /** Offsets in a row that is not shifted while its neighbors are. */
    private static final int[] ROW =
    {
        0, 0, 0, 1, 1, 0, 0, -1, 0, 0, -1, -1, -1, 0, -1, 1
    };
    /** Offsets in a column shifted up. */
    private static final int[] COLUMN_SHIFTED =
    {
        0, 1, 1, 1, 0, 0, 1, 0, 0, -1, -1, 0, 0, 0, -1, 1
    };
    /** Offsets in a column that is not shifted while its neighbors are. */
    private static final int[] COLUMN =
    {
        0, 1, 1, 0, 0, 0, 1, -1, 0, -1, -1, -1, 0, 0, -1, 0
    };

    /**
     * Returns the offsets of the neighbors of a cell.
     *
     * @param stagger The shifted rows or columns of a hexagonal grid, {@code null} for rows and columns.
     * @param tx The column of the cell.
     * @param ty The row of the cell.
     * @return The offsets, shared, read by {@link #getX(int[], int)} and {@link #getY(int[], int)}.
     */
    static int[] of(TileStagger stagger, int tx, int ty)
    {
        final int[] offsets;
        if (stagger == null)
        {
            offsets = GRID;
        }
        else if (stagger.isRows())
        {
            offsets = stagger.isShifted(ty) ? ROW_SHIFTED : ROW;
        }
        else
        {
            offsets = stagger.isShifted(tx) ? COLUMN_SHIFTED : COLUMN;
        }
        return offsets;
    }

    /**
     * Returns the column of a neighbor, from the cell.
     *
     * @param offsets The offsets of the neighbors.
     * @param bit The bit of the neighbor.
     * @return The columns to the right.
     */
    static int getX(int[] offsets, int bit)
    {
        return offsets[bit * 2];
    }

    /**
     * Returns the row of a neighbor, from the cell.
     *
     * @param offsets The offsets of the neighbors.
     * @param bit The bit of the neighbor.
     * @return The rows up.
     */
    static int getY(int[] offsets, int bit)
    {
        return offsets[bit * 2 + 1];
    }

    /**
     * Tells whether a cell has a neighbor on a side.
     *
     * @param offsets The offsets of the neighbors.
     * @param bit The bit of the neighbor.
     * @return {@code false} for a side a hexagon does not have.
     */
    static boolean has(int[] offsets, int bit)
    {
        return offsets[bit * 2] != 0 || offsets[bit * 2 + 1] != 0;
    }

    /**
     * Private constructor.
     */
    private TileNeighbors()
    {
        throw new UnsupportedOperationException();
    }
}
