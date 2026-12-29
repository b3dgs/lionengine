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
package com.b3dgs.lionengine.pathfinding;

/**
 * The moves of a path search from a cell to its neighbours (REQ-PATH-002, REQ-PATH-006, ADR-0230, ADR-0611).
 *
 * <p>
 * Hexagonal moves go to the six neighbours of a cell of a hexagonal grid, each at the cost of a straight move. In such
 * a grid one row, or one column, out of two is shifted by half a cell, toward the greater columns or the greater rows:
 * the four staggers of a {@code TileStagger} of {@code tilemap}, whose name the constant bears.
 * </p>
 *
 * <p>
 * A diagonal move enters a cell only when both cells it passes beside, the one on its column and the one on its row,
 * are passable: a path never cuts the corner of a wall.
 * </p>
 *
 * @since 11.0.0
 */
public enum GridMoves
{
    /** Left, right, down and up. */
    FOUR,
    /** Left, right, down and up, and the four diagonals without cutting a corner. */
    EIGHT,
    /** The six neighbours of a hexagon, the rows {@code 1}, {@code 3} and so on shifted to the right. */
    HEXAGON_ODD_ROWS(true, 1),
    /** The six neighbours of a hexagon, the rows {@code 0}, {@code 2} and so on shifted to the right. */
    HEXAGON_EVEN_ROWS(true, 0),
    /** The six neighbours of a hexagon, the columns {@code 1}, {@code 3} and so on shifted up. */
    HEXAGON_ODD_COLUMNS(false, 1),
    /** The six neighbours of a hexagon, the columns {@code 0}, {@code 2} and so on shifted up. */
    HEXAGON_EVEN_COLUMNS(false, 0);

    /** Parity of the shifted rows of a square grid: none is. */
    private static final int NONE = -1;

    /** {@code true} if rows are shifted, {@code false} for columns. */
    private final boolean rows;
    /** The parity of the shifted ones, {@link #NONE} for a square grid. */
    private final int parity;

    /**
     * Creates the moves of a square grid.
     */
    GridMoves()
    {
        this(true, NONE);
    }

    /**
     * Creates moves.
     *
     * @param rows {@code true} if rows are shifted, {@code false} for columns.
     * @param parity The parity of the shifted ones, {@link #NONE} if none is.
     */
    GridMoves(boolean rows, int parity)
    {
        this.rows = rows;
        this.parity = parity;
    }

    /**
     * Tells whether the grid is hexagonal.
     *
     * @return {@code true} for six moves, {@code false} for a square grid.
     */
    public boolean isHexagonal()
    {
        return parity >= 0;
    }

    /**
     * Tells whether the rows are the shifted ones.
     *
     * @return {@code true} for rows, {@code false} for columns.
     */
    boolean isRows()
    {
        return rows;
    }

    /**
     * Tells whether a cell is in a shifted row or column.
     *
     * @param x The column.
     * @param y The row.
     * @return {@code true} if it is, never on a square grid.
     */
    boolean isShifted(int x, int y)
    {
        return ((rows ? y : x) & 1) == parity;
    }
}
