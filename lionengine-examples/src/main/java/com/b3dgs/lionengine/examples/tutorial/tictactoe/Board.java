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
package com.b3dgs.lionengine.examples.tutorial.tictactoe;

import java.util.Arrays;

/**
 * The rules of Tic Tac Toe, and nothing else: no image, no key, no sound, so that they can be read and tested alone.
 *
 * <p>
 * The board has {@link #CELLS} cells, numbered row by row from {@code 0} (top left) to {@code 8} (bottom right):
 * the cell of column {@code c} and row {@code r} is {@code r * 3 + c}. {@link Mark#X} opens each round, then the
 * players take turns. A mark on three cells of one row, column or diagonal wins the round; a full board without such
 * a line is a draw. Once the round is over, {@link #place(int)} refuses every move until {@link #reset()}.
 * </p>
 *
 * @since 11.0.0
 */
public final class Board
{
    /** Cells on a side of the board. */
    public static final int SIZE = 3;
    /** Cells of the board. */
    public static final int CELLS = SIZE * SIZE;
    /** No cell: what a search for a cell returns when there is none. */
    public static final int NO_CELL = -1;

    // #region board-lines
    /** The eight lines that win: three rows, three columns and two diagonals, each by its three cells. */
    private static final int[][] LINES =
    {
        {
            0, 1, 2
        },
        {
            3, 4, 5
        },
        {
            6, 7, 8
        },
        {
            0, 3, 6
        },
        {
            1, 4, 7
        },
        {
            2, 5, 8
        },
        {
            0, 4, 8
        },
        {
            2, 4, 6
        }
    };
    // #endregion board-lines

    /** No winning line. */
    private static final int NO_LINE = -1;

    /**
     * Returns the cell of a column and a row.
     *
     * @param column The column, from {@code 0} (left) to {@code 2}.
     * @param row The row, from {@code 0} (top) to {@code 2}.
     * @return The cell.
     */
    public static int cellAt(int column, int row)
    {
        return row * SIZE + column;
    }

    /**
     * Returns the column of a cell.
     *
     * @param cell The cell.
     * @return The column, from {@code 0} (left) to {@code 2}.
     */
    public static int columnOf(int cell)
    {
        return cell % SIZE;
    }

    /**
     * Returns the row of a cell.
     *
     * @param cell The cell.
     * @return The row, from {@code 0} (top) to {@code 2}.
     */
    public static int rowOf(int cell)
    {
        return cell / SIZE;
    }

    /**
     * Checks that a cell is on the board.
     *
     * @param cell The cell.
     * @throws IllegalArgumentException If the cell is not between {@code 0} and {@code 8}.
     */
    private static void checkCell(int cell)
    {
        if (cell < 0 || cell >= CELLS)
        {
            throw new IllegalArgumentException("Cell out of the board: " + cell);
        }
    }

    // #region board-state
    /** The mark of each cell, {@link Mark#NONE} where free. */
    private final Mark[] cells = new Mark[CELLS];
    /** The player who places the next mark. */
    private Mark turn;
    /** The winner of the round, {@link Mark#NONE} while nobody has won. */
    private Mark winner;
    /** The index in {@link #LINES} of the winning line, {@link #NO_LINE} while nobody has won. */
    private int line;
    /** The marks placed in the round. */
    private int placed;
    // #endregion board-state

    /**
     * Creates an empty board, {@link Mark#X} to play.
     */
    public Board()
    {
        super();

        reset();
    }

    // #region board-reset
    /**
     * Empties the board for a new round, {@link Mark#X} to play.
     */
    public void reset()
    {
        Arrays.fill(cells, Mark.NONE);
        turn = Mark.X;
        winner = Mark.NONE;
        line = NO_LINE;
        placed = 0;
    }
    // #endregion board-reset

    // #region board-place
    /**
     * Places the mark of the player to play on a cell, then passes the turn to the other player. The move is refused,
     * and nothing changes, when the cell is taken or the round is over.
     *
     * @param cell The cell, from {@code 0} to {@code 8}.
     * @return {@code true} if the mark was placed, {@code false} if the move was refused.
     * @throws IllegalArgumentException If the cell is not on the board.
     */
    public boolean place(int cell)
    {
        checkCell(cell);
        final boolean allowed = !isOver() && cells[cell] == Mark.NONE;
        if (allowed)
        {
            cells[cell] = turn;
            placed++;
            checkLines();
            turn = turn.other();
        }
        return allowed;
    }
    // #endregion board-place

    /**
     * Returns the mark of a cell.
     *
     * @param cell The cell, from {@code 0} to {@code 8}.
     * @return The mark, {@link Mark#NONE} if the cell is free.
     * @throws IllegalArgumentException If the cell is not on the board.
     */
    public Mark get(int cell)
    {
        checkCell(cell);
        return cells[cell];
    }

    /**
     * Returns the player who places the next mark. After the last move of a round it is the player who would have
     * played next.
     *
     * @return {@link Mark#X} or {@link Mark#O}.
     */
    public Mark getTurn()
    {
        return turn;
    }

    /**
     * Returns the winner of the round.
     *
     * @return {@link Mark#X} or {@link Mark#O}, {@link Mark#NONE} while nobody has won.
     */
    public Mark getWinner()
    {
        return winner;
    }

    /**
     * Returns the three cells of the winning line.
     *
     * @return A copy of the cells, from the lowest; empty while nobody has won.
     */
    public int[] getWinningLine()
    {
        final int[] cellsOfLine;
        if (line == NO_LINE)
        {
            cellsOfLine = new int[0];
        }
        else
        {
            cellsOfLine = Arrays.copyOf(LINES[line], SIZE);
        }
        return cellsOfLine;
    }

    /**
     * Tells whether a cell is on the winning line, for the view to highlight it.
     *
     * @param cell The cell, from {@code 0} to {@code 8}.
     * @return {@code true} if the round is won and the cell is on the winning line.
     * @throws IllegalArgumentException If the cell is not on the board.
     */
    public boolean isOnWinningLine(int cell)
    {
        checkCell(cell);
        boolean found = false;
        if (line != NO_LINE)
        {
            for (final int lineCell : LINES[line])
            {
                found |= lineCell == cell;
            }
        }
        return found;
    }

    /**
     * Tells whether the round ended in a draw: the board is full and nobody has won.
     *
     * @return {@code true} on a draw.
     */
    public boolean isDraw()
    {
        return winner == Mark.NONE && placed == CELLS;
    }

    /**
     * Tells whether the round is over, won or drawn.
     *
     * @return {@code true} if no more mark can be placed.
     */
    public boolean isOver()
    {
        return winner != Mark.NONE || placed == CELLS;
    }

    // #region board-winner
    /**
     * Looks for a line of three equal marks, after a mark was placed. Only the player who just played can complete a
     * line, so the first full line found is theirs.
     */
    private void checkLines()
    {
        for (int i = 0; i < LINES.length && line == NO_LINE; i++)
        {
            final int[] cellsOfLine = LINES[i];
            final Mark first = cells[cellsOfLine[0]];
            if (first != Mark.NONE && first == cells[cellsOfLine[1]] && first == cells[cellsOfLine[2]])
            {
                winner = first;
                line = i;
            }
        }
    }
    // #endregion board-winner
}
