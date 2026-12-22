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
package com.b3dgs.lionengine.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;

/**
 * Tests of {@link UiActions}: the input of a step filled from the actions of a game (KIT-8, USE-7, ADR-0467).
 */
final class UiActionsTest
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
    /** The primary button. */
    private static final Action CLICK = new Action(6, "click", ActionKind.DIGITAL);
    /** The seven actions. */
    private static final UiActions ACTIONS = new UiActions(UP, DOWN, LEFT, RIGHT, CONFIRM, BACK, CLICK);
    /** Steps of a round of the allocation test. */
    private static final int STEPS = 1000;
    /** Bytes tolerated for the measurement itself: far below one allocation per step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The input state. */
    private InputState state;
    /** The input of the screen. */
    private UiInput input;

    /**
     * Creates the input state with the actions bound to keys, and the input of the screen.
     */
    @BeforeEach
    void setUp()
    {
        state = new InputState(new BindingsBuilder().bind(UP, Key.UP)
                                                    .bind(DOWN, Key.DOWN)
                                                    .bind(LEFT, Key.LEFT)
                                                    .bind(RIGHT, Key.RIGHT)
                                                    .bind(CONFIRM, Key.ENTER)
                                                    .bind(BACK, Key.ESCAPE)
                                                    .bind(CLICK, PointerButton.LEFT)
                                                    .build());
        input = new UiInput();
    }

    /**
     * Each direction is held while its key is, and for the step of a tap shorter than a step; confirm and back are
     * pressed for one step.
     */
    @Test
    void testKeys()
    {
        state.press(Key.UP);
        state.press(Key.LEFT);
        state.press(Key.DOWN);
        state.release(Key.DOWN);
        state.press(Key.ENTER);
        state.press(Key.ESCAPE);
        state.advance();
        ACTIONS.fill(state, input, true);
        assertTrue(input.isHeld(Direction.UP));
        assertTrue(input.isHeld(Direction.LEFT));
        assertTrue(input.isHeld(Direction.DOWN));
        assertFalse(input.isHeld(Direction.RIGHT));
        assertTrue(input.isConfirmPressed());
        assertTrue(input.isBackPressed());

        state.release(Key.LEFT);
        state.advance();
        ACTIONS.fill(state, input, true);
        assertTrue(input.isHeld(Direction.UP));
        assertFalse(input.isHeld(Direction.LEFT));
        assertFalse(input.isHeld(Direction.DOWN));
        assertFalse(input.isConfirmPressed());
        assertFalse(input.isBackPressed());
    }

    /**
     * The pointer is given as the input has it, outside at the step where a finger is lifted; the shortcut codes of the
     * step before are removed.
     */
    @Test
    void testPointer()
    {
        input.addShortcut('M');
        state.setPointer(0, 12.0, 34.0, true);
        state.press(PointerButton.LEFT);
        state.advance();
        ACTIONS.fill(state, input, false);
        assertEquals(12.0, input.getPointerX());
        assertEquals(34.0, input.getPointerY());
        assertTrue(input.isPointerInside());
        assertFalse(input.isPointerHover());
        assertTrue(input.isPrimaryPressed());
        assertTrue(input.isPrimaryHeld());
        assertEquals(0, input.getShortcutCount());

        state.release(PointerButton.LEFT);
        state.setPointer(0, 12.0, 34.0, false);
        state.advance();
        ACTIONS.fill(state, input, true);
        assertFalse(input.isPointerInside());
        assertTrue(input.isPointerHover());
        assertFalse(input.isPrimaryHeld());
        assertTrue(input.isPrimaryReleased());
    }

    /**
     * An action not given is never heard: the pointer only, or no pointer button.
     */
    @Test
    void testMissingActions()
    {
        state.press(Key.UP);
        state.press(Key.ENTER);
        state.press(PointerButton.LEFT);
        state.advance();

        UiActions.pointer(CLICK).fill(state, input, true);
        assertFalse(input.isHeld(Direction.UP));
        assertFalse(input.isConfirmPressed());
        assertTrue(input.isPrimaryPressed());

        new UiActions(UP, null, null, null, null, null, null).fill(state, input, true);
        assertTrue(input.isHeld(Direction.UP));
        assertFalse(input.isPrimaryPressed());
        assertFalse(input.isPrimaryHeld());
        assertThrows(IllegalArgumentException.class, () -> ACTIONS.fill(null, input, true));
        assertThrows(IllegalArgumentException.class, () -> ACTIONS.fill(state, null, true));
    }

    /**
     * Filling the input of a step allocates nothing.
     */
    @Test
    void testAllocatesNothing()
    {
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < STEPS; i++)
            {
                state.advance();
                ACTIONS.fill(state, input, true);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
