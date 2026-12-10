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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Test {@link Board} and {@link Mark}: every line wins, a full board without a line is a draw, a taken cell and a move
 * after the end are refused, the players take turns, and a reset starts a new round.
 */
final class BoardTest
{
    /**
     * Returns the eight winning lines.
     *
     * @return The cells of each line, from the lowest.
     */
    static Stream<Arguments> lines()
    {
        return Stream.of(Arguments.of((Object) new int[]
        {
            0, 1, 2
        }), Arguments.of((Object) new int[]
        {
            3, 4, 5
        }), Arguments.of((Object) new int[]
        {
            6, 7, 8
        }), Arguments.of((Object) new int[]
        {
            0, 3, 6
        }), Arguments.of((Object) new int[]
        {
            1, 4, 7
        }), Arguments.of((Object) new int[]
        {
            2, 5, 8
        }), Arguments.of((Object) new int[]
        {
            0, 4, 8
        }), Arguments.of((Object) new int[]
        {
            2, 4, 6
        }));
    }

    /**
     * Returns the first cells not on a line, for the moves of the other player.
     *
     * @param line The cells of the line.
     * @return Two free cells off the line.
     */
    private static int[] offLine(int[] line)
    {
        final int[] cells = new int[2];
        int found = 0;
        for (int cell = 0; cell < Board.CELLS && found < cells.length; cell++)
        {
            if (cell != line[0] && cell != line[1] && cell != line[2])
            {
                cells[found] = cell;
                found++;
            }
        }
        return cells;
    }

    /**
     * Creates the test.
     */
    BoardTest()
    {
        // Created by JUnit.
    }

    /**
     * Each row, column and diagonal of {@link Mark#X} wins the round, and is the winning line.
     *
     * @param line The cells of the line.
     */
    @ParameterizedTest
    @MethodSource("lines")
    void testLineWins(int[] line)
    {
        final Board board = new Board();
        final int[] other = offLine(line);

        assertTrue(board.place(line[0]));
        assertTrue(board.place(other[0]));
        assertTrue(board.place(line[1]));
        assertTrue(board.place(other[1]));
        assertEquals(Mark.NONE, board.getWinner());
        assertTrue(board.place(line[2]));

        assertEquals(Mark.X, board.getWinner());
        assertArrayEquals(line, board.getWinningLine());
        assertTrue(board.isOver());
        assertFalse(board.isDraw());
        for (final int cell : line)
        {
            assertTrue(board.isOnWinningLine(cell));
        }
        assertFalse(board.isOnWinningLine(other[0]));
    }

    /**
     * The second player wins with a line of {@link Mark#O}.
     */
    @Test
    void testSecondPlayerWins()
    {
        final Board board = new Board();
        for (final int cell : new int[]
        {
            0, 3, 1, 4, 8, 5
        })
        {
            assertTrue(board.place(cell));
        }

        assertEquals(Mark.O, board.getWinner());
        assertArrayEquals(new int[]
        {
            3, 4, 5
        }, board.getWinningLine());
    }

    /**
     * A full board without a line is a draw, with no winner and no winning line.
     */
    @Test
    void testDraw()
    {
        final Board board = new Board();
        for (final int cell : new int[]
        {
            0, 4, 8, 1, 7, 6, 2, 5
        })
        {
            assertTrue(board.place(cell));
            assertFalse(board.isOver());
        }
        assertTrue(board.place(3));

        assertTrue(board.isDraw());
        assertTrue(board.isOver());
        assertEquals(Mark.NONE, board.getWinner());
        assertEquals(0, board.getWinningLine().length);
        assertFalse(board.isOnWinningLine(4));
    }

    /**
     * A taken cell is refused, without passing the turn; after the end every move is refused.
     */
    @Test
    void testRefusedMoves()
    {
        final Board board = new Board();
        assertTrue(board.place(4));

        assertFalse(board.place(4));
        assertEquals(Mark.O, board.getTurn());
        assertEquals(Mark.X, board.get(4));

        for (final int cell : new int[]
        {
            0, 8, 1, 3, 2
        })
        {
            board.place(cell);
        }
        assertEquals(Mark.O, board.getWinner());
        assertFalse(board.place(6));
        assertEquals(Mark.NONE, board.get(6));
    }

    /**
     * {@link Mark#X} opens, then the players take turns.
     */
    @Test
    void testTurns()
    {
        final Board board = new Board();
        assertEquals(Mark.X, board.getTurn());

        board.place(0);
        assertEquals(Mark.O, board.getTurn());
        assertEquals(Mark.X, board.get(0));

        board.place(1);
        assertEquals(Mark.X, board.getTurn());
        assertEquals(Mark.O, board.get(1));
        assertEquals(Mark.NONE, board.get(2));
    }

    /**
     * A reset empties the board, clears the winner and gives the turn back to {@link Mark#X}.
     */
    @Test
    void testReset()
    {
        final Board board = new Board();
        for (final int cell : new int[]
        {
            0, 3, 1, 4, 2
        })
        {
            board.place(cell);
        }
        assertEquals(Mark.X, board.getWinner());

        board.reset();

        assertEquals(Mark.NONE, board.getWinner());
        assertEquals(Mark.X, board.getTurn());
        assertFalse(board.isOver());
        assertEquals(0, board.getWinningLine().length);
        for (int cell = 0; cell < Board.CELLS; cell++)
        {
            assertEquals(Mark.NONE, board.get(cell));
        }
    }

    /**
     * A cell outside the board is refused with an exception.
     */
    @Test
    void testOutOfBoard()
    {
        final Board board = new Board();

        assertThrows(IllegalArgumentException.class, () -> board.place(Board.CELLS));
        assertThrows(IllegalArgumentException.class, () -> board.get(-1));
        assertThrows(IllegalArgumentException.class, () -> board.isOnWinningLine(Board.CELLS));
    }

    /**
     * A cell is numbered row by row; the marks pass the turn to each other.
     */
    @Test
    void testCellsAndMarks()
    {
        assertEquals(5, Board.cellAt(2, 1));
        assertEquals(2, Board.columnOf(5));
        assertEquals(1, Board.rowOf(5));

        assertEquals(Mark.O, Mark.X.other());
        assertEquals(Mark.X, Mark.O.other());
        assertEquals(Mark.NONE, Mark.NONE.other());
    }
}
