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

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;

/**
 * Turns the keys and the mouse into the cell a player chooses, through the actions of the engine.
 *
 * <p>
 * The game never reads a key: it reads actions ({@link #LEFT}, {@link #PLACE}, ...), and {@link #bindings()} says
 * which keys and buttons trigger each one, so that a player could change them without touching the game. The arrows
 * (or {@code W}, {@code A}, {@code S}, {@code D}) move a cursor from cell to cell, wrapping at the edges; {@code ENTER}
 * or {@code SPACE} chooses the cell of the cursor; a click of the left mouse button chooses the cell under the mouse
 * and moves the cursor there. {@link #update()} is called once per update step: it advances the {@link InputState},
 * then reads the presses of the step, so a key held down chooses once.
 * </p>
 *
 * @since 11.0.0
 */
public final class BoardInput
{
    /** Moves the cursor one cell to the left. */
    public static final Action LEFT = new Action(0, "left", ActionKind.DIGITAL);
    /** Moves the cursor one cell to the right. */
    public static final Action RIGHT = new Action(1, "right", ActionKind.DIGITAL);
    /** Moves the cursor one cell up. */
    public static final Action UP = new Action(2, "up", ActionKind.DIGITAL);
    /** Moves the cursor one cell down. */
    public static final Action DOWN = new Action(3, "down", ActionKind.DIGITAL);
    /** Chooses the cell of the cursor. */
    public static final Action PLACE = new Action(4, "place", ActionKind.DIGITAL);
    /** Chooses the cell under the mouse. */
    public static final Action CLICK = new Action(5, "click", ActionKind.DIGITAL);
    /** The cell of the cursor at the start: the center. */
    public static final int START = Board.cellAt(1, 1);

    /** The mouse: pointer {@code 0} of the input state. */
    private static final int MOUSE = 0;

    // #region input-bindings
    /**
     * Returns the bindings of the game: which keys and buttons trigger each action.
     *
     * @return The bindings, to create the {@link InputState} given to {@link #BoardInput(InputState)}.
     */
    public static Bindings bindings()
    {
        return new BindingsBuilder().bind(LEFT, Key.LEFT)
                                    .bind(LEFT, Key.A)
                                    .bind(RIGHT, Key.RIGHT)
                                    .bind(RIGHT, Key.D)
                                    .bind(UP, Key.UP)
                                    .bind(UP, Key.W)
                                    .bind(DOWN, Key.DOWN)
                                    .bind(DOWN, Key.S)
                                    .bind(PLACE, Key.ENTER)
                                    .bind(PLACE, Key.SPACE)
                                    .bind(CLICK, PointerButton.LEFT)
                                    .build();
    }
    // #endregion input-bindings

    /** The state of the actions, fed by the input adapter of the platform. */
    private final InputState input;
    /** The cell of the cursor. */
    private int cursor = START;

    /**
     * Creates the input of the game.
     *
     * @param input The state of the actions, created with {@link #bindings()} and fed by the input adapter of the
     *            platform; advanced by {@link #update()}.
     */
    public BoardInput(InputState input)
    {
        super();

        this.input = input;
    }

    // #region input-update
    /**
     * Reads the actions of an update step: moves the cursor, then returns the cell chosen in the step, if any.
     *
     * @return The cell chosen by a click or by {@link #PLACE}, {@link Board#NO_CELL} if none.
     */
    public int update()
    {
        input.advance();
        final int column = Math.floorMod(Board.columnOf(cursor) + direction(LEFT, RIGHT), Board.SIZE);
        final int row = Math.floorMod(Board.rowOf(cursor) + direction(UP, DOWN), Board.SIZE);
        cursor = Board.cellAt(column, row);

        int chosen = Board.NO_CELL;
        if (input.wasPressed(CLICK) && input.isPointerInside(MOUSE))
        {
            chosen = BoardView.cellAt(input.getPointerX(MOUSE), input.getPointerY(MOUSE));
            if (chosen != Board.NO_CELL)
            {
                cursor = chosen;
            }
        }
        else if (input.wasPressed(PLACE))
        {
            chosen = cursor;
        }
        return chosen;
    }
    // #endregion input-update

    /**
     * Returns the cell of the cursor.
     *
     * @return The cell.
     */
    public int getCursor()
    {
        return cursor;
    }

    /**
     * Puts the cursor back on {@link #START}.
     */
    public void resetCursor()
    {
        cursor = START;
    }

    /**
     * Returns the move of an axis in this step, from two opposite actions.
     *
     * @param back The action moving back (left or up).
     * @param forward The action moving forward (right or down).
     * @return {@code -1}, {@code 0} or {@code 1}: {@code 0} when both or neither were pressed.
     */
    private int direction(Action back, Action forward)
    {
        int move = 0;
        if (input.wasPressed(back))
        {
            move--;
        }
        if (input.wasPressed(forward))
        {
            move++;
        }
        return move;
    }
}
