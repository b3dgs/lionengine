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

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;

/**
 * Test {@link BoardInput} and {@link BoardView#cellAt(double, double)}: the arrows move the cursor and wrap, a key
 * held down moves once, {@code ENTER} chooses the cursor, a click chooses the cell under the mouse and moves the cursor
 * there, a click off the board chooses nothing.
 */
final class BoardInputTest
{
    /** Offset of the middle of a cell from its corner, in pixels. */
    private static final double MIDDLE = BoardView.CELL / 2.0;

    /** The state of the actions, fed by the test as the input adapter would. */
    private final InputState state = new InputState(BoardInput.bindings());
    /** The input under test. */
    private final BoardInput input = new BoardInput(state);

    /**
     * Creates the test.
     */
    BoardInputTest()
    {
        // Created by JUnit.
    }

    /**
     * Taps a key, then reads the step.
     *
     * @param key The key code.
     * @return The cell chosen in the step.
     */
    private int tap(int key)
    {
        state.press(key);
        state.release(key);
        return input.update();
    }

    /**
     * Clicks at a point, then reads the step.
     *
     * @param x The horizontal position, in logical-frame pixels.
     * @param y The vertical position, in logical-frame pixels.
     * @return The cell chosen in the step.
     */
    private int click(double x, double y)
    {
        state.setPointer(0, x, y, true);
        return tap(PointerButton.LEFT);
    }

    /**
     * The cursor starts at the center, moves one cell per press, wraps at the edges, and {@code ENTER} or
     * {@code SPACE} chooses its cell.
     */
    @Test
    void testCursor()
    {
        assertEquals(BoardInput.START, input.getCursor());

        assertEquals(Board.NO_CELL, tap(Key.LEFT));
        assertEquals(3, input.getCursor());
        tap(Key.A);
        assertEquals(5, input.getCursor());
        tap(Key.UP);
        tap(Key.W);
        assertEquals(8, input.getCursor());
        tap(Key.DOWN);
        tap(Key.S);
        tap(Key.RIGHT);
        tap(Key.D);
        assertEquals(4, input.getCursor());

        assertEquals(4, tap(Key.ENTER));
        assertEquals(4, tap(Key.SPACE));

        tap(Key.LEFT);
        input.resetCursor();
        assertEquals(BoardInput.START, input.getCursor());
    }

    /**
     * A key held down moves the cursor once.
     */
    @Test
    void testHeldKey()
    {
        state.press(Key.RIGHT);
        input.update();
        input.update();
        input.update();

        assertEquals(5, input.getCursor());
    }

    /**
     * A click chooses the cell under the mouse and moves the cursor there; a click off the board or outside the
     * window chooses nothing.
     */
    @Test
    void testClick()
    {
        final double right = BoardView.BOARD_LEFT + 2 * BoardView.STEP + MIDDLE;
        final double top = BoardView.BOARD_TOP + MIDDLE;
        assertEquals(2, click(right, top));
        assertEquals(2, input.getCursor());

        assertEquals(Board.NO_CELL, click(1.0, 1.0));
        assertEquals(2, input.getCursor());

        state.setPointer(0, right, top, false);
        assertEquals(Board.NO_CELL, tap(PointerButton.LEFT));
    }

    /**
     * The cell under a point: the corners of the board, a grid line, and points off the board.
     */
    @Test
    void testCellAt()
    {
        final int left = BoardView.BOARD_LEFT;
        final int top = BoardView.BOARD_TOP;
        final int last = BoardView.BOARD_SIZE - 1;

        assertEquals(0, BoardView.cellAt(left, top));
        assertEquals(8, BoardView.cellAt(left + last, top + last));
        assertEquals(0, BoardView.cellAt(left + BoardView.CELL, top));
        assertEquals(1, BoardView.cellAt(left + BoardView.STEP, top));
        assertEquals(Board.NO_CELL, BoardView.cellAt(left - 1, top));
        assertEquals(Board.NO_CELL, BoardView.cellAt(left, top - 0.5));
        assertEquals(Board.NO_CELL, BoardView.cellAt(left + BoardView.BOARD_SIZE, top));
        assertEquals(Board.NO_CELL, BoardView.cellAt(left, top + BoardView.BOARD_SIZE));
    }
}
