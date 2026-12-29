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
 * The steps of the moves of a search, by cell: the same from every cell of a square grid, those of its row or column on
 * a hexagonal one (REQ-PATH-002, REQ-PATH-006, ADR-0611).
 *
 * <p>
 * The straight moves come first: four of a square grid, the six of a hexagonal one, which has no other.
 * </p>
 */
final class MoveSteps
{
    /** The number of moves from a cell of a hexagonal grid. */
    private static final int HEXAGON = 6;
    /** The column steps from a row or column that is not shifted, the rows shifted to the right. */
    private static final int[] ROWS_X =
    {
        -1, 1, -1, 0, -1, 0
    };
    /** The column steps from a shifted row. */
    private static final int[] SHIFTED_ROWS_X =
    {
        -1, 1, 0, 1, 0, 1
    };
    /** The row steps, shifted or not, with shifted rows. */
    private static final int[] ROWS_Y =
    {
        0, 0, -1, -1, 1, 1
    };
    /** The column steps, shifted or not, with shifted columns. */
    private static final int[] COLUMNS_X =
    {
        0, 0, -1, 1, -1, 1
    };
    /** The row steps from a column that is not shifted, the columns shifted up. */
    private static final int[] COLUMNS_Y =
    {
        -1, 1, -1, -1, 0, 0
    };
    /** The row steps from a shifted column. */
    private static final int[] SHIFTED_COLUMNS_Y =
    {
        -1, 1, 0, 0, 1, 1
    };

    /** The moves. */
    private final GridMoves moves;
    /** The number of moves from a cell. */
    private final int count;
    /** The number of straight moves, first. */
    private final int straight;
    /** The column steps of a cell that is not shifted. */
    private final int[] stepX;
    /** The row steps of a cell that is not shifted. */
    private final int[] stepY;
    /** The column steps of a shifted cell. */
    private final int[] shiftedX;
    /** The row steps of a shifted cell. */
    private final int[] shiftedY;

    /**
     * Creates the steps.
     *
     * @param moves The moves (never {@code null}).
     */
    MoveSteps(GridMoves moves)
    {
        super();

        this.moves = moves;
        if (moves.isHexagonal())
        {
            final boolean rows = moves.isRows();
            count = HEXAGON;
            straight = HEXAGON;
            stepX = rows ? ROWS_X : COLUMNS_X;
            stepY = rows ? ROWS_Y : COLUMNS_Y;
            shiftedX = rows ? SHIFTED_ROWS_X : COLUMNS_X;
            shiftedY = rows ? ROWS_Y : SHIFTED_COLUMNS_Y;
        }
        else
        {
            count = moves == GridMoves.EIGHT ? GridCells.STEP_X.length : GridCells.STRAIGHT;
            straight = GridCells.STRAIGHT;
            stepX = GridCells.STEP_X;
            stepY = GridCells.STEP_Y;
            shiftedX = GridCells.STEP_X;
            shiftedY = GridCells.STEP_Y;
        }
    }

    /**
     * Returns the number of moves from a cell.
     *
     * @return The number of moves, in the order they are tried.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the number of straight moves.
     *
     * @return The number of moves that cost one cell and cut no corner, the first ones.
     */
    int getStraight()
    {
        return straight;
    }

    /**
     * Returns the column steps of the moves from a cell.
     *
     * @param x The column.
     * @param y The row.
     * @return The steps, shared and never changed.
     */
    int[] getStepX(int x, int y)
    {
        return moves.isShifted(x, y) ? shiftedX : stepX;
    }

    /**
     * Returns the row steps of the moves from a cell.
     *
     * @param x The column.
     * @param y The row.
     * @return The steps, shared and never changed.
     */
    int[] getStepY(int x, int y)
    {
        return moves.isShifted(x, y) ? shiftedY : stepY;
    }

    /**
     * Checks that a hexagonal grid can wrap around: across the shifted rows or columns, only an even number of them
     * meets at the edge.
     *
     * @param width The number of columns.
     * @param height The number of rows.
     * @param wrapX {@code true} if the columns wrap around.
     * @param wrapY {@code true} if the rows wrap around.
     * @throws IllegalArgumentException If an odd number of shifted rows or columns wraps around.
     */
    void checkWrap(int width, int height, boolean wrapX, boolean wrapY)
    {
        if (moves.isHexagonal())
        {
            final int size = moves.isRows() ? height : width;
            final boolean wrap = moves.isRows() ? wrapY : wrapX;
            if (wrap && (size & 1) != 0)
            {
                throw new IllegalArgumentException("Wrap-around of an odd number of shifted rows or columns: " + size);
            }
        }
    }
}
