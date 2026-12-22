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
package com.b3dgs.lionengine.showcase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.ui.Direction;
import com.b3dgs.lionengine.ui.UiActions;
import com.b3dgs.lionengine.ui.UiInput;

/**
 * Test the filling of the input of the menus from the actions of a game (REQ-UI-001 to REQ-UI-003, REQ-DOC-001,
 * ADR-0225).
 */
final class MenuUiTest
{
    /** Up. */
    private static final Action UP = new Action(0, "up", ActionKind.DIGITAL);
    /** Down. */
    private static final Action DOWN = new Action(1, "down", ActionKind.DIGITAL);
    /** Left. */
    private static final Action LEFT = new Action(2, "left", ActionKind.DIGITAL);
    /** Right. */
    private static final Action RIGHT = new Action(3, "right", ActionKind.DIGITAL);
    /** Confirm. */
    private static final Action CONFIRM = new Action(4, "confirm", ActionKind.DIGITAL);
    /** Back. */
    private static final Action BACK = new Action(5, "back", ActionKind.DIGITAL);
    /** Click. */
    private static final Action CLICK = new Action(6, "click", ActionKind.DIGITAL);

    /** The input of the game. */
    private final MenuInput input = new MenuInput(bindings());
    /** The filling under test. */
    private final MenuUi pad = new MenuUi(input, new UiActions(UP, DOWN, LEFT, RIGHT, CONFIRM, BACK, CLICK));

    /**
     * Creates the test.
     */
    MenuUiTest()
    {
        super();
    }

    /**
     * Returns the bindings of the seven actions.
     *
     * @return The bindings.
     */
    private static Bindings bindings()
    {
        return new BindingsBuilder().bind(UP, Key.UP)
                                    .bind(DOWN, Key.DOWN)
                                    .bind(LEFT, Key.LEFT)
                                    .bind(RIGHT, Key.RIGHT)
                                    .bind(CONFIRM, Key.ENTER)
                                    .bind(BACK, Key.ESCAPE)
                                    .bind(CLICK, PointerButton.LEFT)
                                    .build();
    }

    /**
     * Runs a step: advances the input and fills the input of the menus.
     *
     * @return The input of the menus.
     */
    private UiInput step()
    {
        input.advance();
        pad.fill();
        return pad.getInput();
    }

    /**
     * A direction is held while its key is down, and a tap shorter than a step moves once.
     */
    @Test
    void testDirections()
    {
        final InputState state = input.getState();
        state.press(Key.UP);
        assertTrue(step().isHeld(Direction.UP));
        assertTrue(step().isHeld(Direction.UP));
        assertFalse(pad.getInput().isHeld(Direction.DOWN));
        state.release(Key.UP);
        assertFalse(step().isHeld(Direction.UP));

        state.press(Key.LEFT);
        state.release(Key.LEFT);
        assertTrue(step().isHeld(Direction.LEFT));
        assertFalse(step().isHeld(Direction.LEFT));
    }

    /**
     * The confirmation and the way back are seen by one step only.
     */
    @Test
    void testConfirmAndBack()
    {
        final InputState state = input.getState();
        state.press(Key.ENTER);
        state.press(Key.ESCAPE);
        assertTrue(step().isConfirmPressed());
        assertTrue(pad.getInput().isBackPressed());
        assertFalse(step().isConfirmPressed());
        assertFalse(pad.getInput().isBackPressed());
    }

    /**
     * The pointer hovers and gives the edges of its button.
     */
    @Test
    void testPointer()
    {
        final InputState state = input.getState();
        state.setPointer(0, 12.0, 34.0, true);
        state.press(PointerButton.LEFT);
        final UiInput ui = step();
        assertEquals(12.0, ui.getPointerX(), 0.0);
        assertEquals(34.0, ui.getPointerY(), 0.0);
        assertTrue(ui.isPointerInside());
        assertTrue(ui.isPointerHover());
        assertTrue(ui.isPrimaryPressed());
        assertTrue(ui.isPrimaryHeld());
        assertFalse(ui.isPrimaryReleased());

        state.release(PointerButton.LEFT);
        assertTrue(step().isPrimaryReleased());
        assertFalse(pad.getInput().isPrimaryHeld());
    }

    /**
     * A finger that lifts leaves the frame in the step where its button is released, its position still where it
     * touched: the input is given as it is, the screen activating the option under it by itself (ADR-0467).
     */
    @Test
    void testFingerLift()
    {
        final InputState state = input.getState();
        state.setPointer(0, 12.0, 34.0, true);
        state.press(PointerButton.LEFT);
        step();

        state.setPointer(0, 12.0, 34.0, false);
        state.release(PointerButton.LEFT);
        final UiInput ui = step();
        assertTrue(ui.isPrimaryReleased());
        assertFalse(ui.isPointerInside());
        assertEquals(12.0, ui.getPointerX(), 0.0);
        assertFalse(step().isPointerInside());
    }

    /**
     * While a key is captured the menus read nothing: no direction, no confirmation, no pointer.
     */
    @Test
    void testCapture()
    {
        final InputState state = input.getState();
        input.startCapture();
        state.setPointer(0, 5.0, 6.0, true);
        state.press(Key.DOWN);
        state.press(Key.ENTER);
        state.press(PointerButton.LEFT);
        final UiInput ui = step();
        assertFalse(ui.isHeld(Direction.DOWN));
        assertFalse(ui.isConfirmPressed());
        assertFalse(ui.isPointerInside());
        assertFalse(ui.isPrimaryPressed());
        assertFalse(ui.isPrimaryHeld());
    }
}
