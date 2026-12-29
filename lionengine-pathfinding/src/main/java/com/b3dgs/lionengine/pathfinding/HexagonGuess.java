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
 * The heuristic of a {@link GoalBounds} on a hexagonal grid (REQ-PATH-006, ADR-0611).
 *
 * <p>
 * Positions are counted in half cells across the shifted rows, {@code 2 * x + 1} on a shifted row and {@code 2 * x} on
 * another, and in rows along them; the columns take the part of the rows when they are the shifted ones. A move changes
 * the half cells by two, or by one with a change of row, so the moves to a cell {@code a} half cells and {@code r} rows
 * away are {@code max(r, (a + r) / 2)}: the exact number for one goal cell, never more than it for a rectangle.
 * </p>
 */
final class HexagonGuess
{
    /** Half. */
    private static final double HALF = 0.5;

    /** The moves. */
    private final GridMoves moves;
    /** Number of cells of a row, or of a column when columns are shifted. */
    private final int cells;
    /** Number of rows, or of columns when they are shifted. */
    private final int lines;
    /** First half cell of the goal rectangle. */
    private int lowHalf;
    /** Last half cell of the goal rectangle minus the first. */
    private int spanHalf;
    /** First row of the goal rectangle. */
    private int lowLine;
    /** Last row of the goal rectangle minus the first. */
    private int spanLine;
    /** {@code true} if the cells of a row wrap around. */
    private boolean wrapCells;
    /** {@code true} if the rows wrap around. */
    private boolean wrapLines;

    /**
     * Creates the heuristic.
     *
     * @param width The number of columns of the grid.
     * @param height The number of rows of the grid.
     * @param moves The moves, hexagonal.
     */
    HexagonGuess(int width, int height, GridMoves moves)
    {
        super();

        this.moves = moves;
        cells = moves.isRows() ? width : height;
        lines = moves.isRows() ? height : width;
    }

    /**
     * Sets the goal rectangle.
     *
     * @param x The first column.
     * @param y The first row.
     * @param columns The number of columns.
     * @param rows The number of rows.
     * @param wrapX {@code true} if the columns wrap around.
     * @param wrapY {@code true} if the rows wrap around.
     */
    void set(int x, int y, int columns, int rows, boolean wrapX, boolean wrapY)
    {
        if (moves.isRows())
        {
            setSpan(y, rows, x, columns);
            wrapCells = wrapX;
            wrapLines = wrapY;
        }
        else
        {
            setSpan(x, columns, y, rows);
            wrapCells = wrapY;
            wrapLines = wrapX;
        }
    }

    /**
     * Sets the bounds of the goal rectangle in half cells and in rows. Several rows hold shifted ones and others: their
     * half cells go from the first of a row that is not shifted to the last of a shifted one.
     *
     * @param line The first row.
     * @param lineCount The number of rows.
     * @param cell The first cell of a row.
     * @param cellCount The number of cells of a row.
     */
    private void setSpan(int line, int lineCount, int cell, int cellCount)
    {
        final boolean one = lineCount == 1;
        lowLine = line;
        spanLine = lineCount - 1;
        lowHalf = 2 * cell + (one ? getShift(line) : 0);
        spanHalf = 2 * (cellCount - 1) + (one ? 0 : 1);
    }

    /**
     * Returns the least number of moves from a cell to the goal rectangle.
     *
     * @param x The column.
     * @param y The row.
     * @return The number of moves, {@code 0} in the rectangle, possibly a half under it.
     */
    double guess(int x, int y)
    {
        final int line = moves.isRows() ? y : x;
        final int half = 2 * (moves.isRows() ? x : y) + getShift(line);
        final int across = GoalBounds.distance(half, lowHalf, spanHalf, 2 * cells, wrapCells);
        final int along = GoalBounds.distance(line, lowLine, spanLine, lines, wrapLines);
        return Math.max(along, (across + along) * HALF);
    }

    /**
     * Returns the shift of a row or column.
     *
     * @param line The row, or the column when columns are shifted.
     * @return {@code 1} half cell if it is shifted, else {@code 0}.
     */
    private int getShift(int line)
    {
        return moves.isShifted(line, line) ? 1 : 0;
    }
}
