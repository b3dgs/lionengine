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
package com.b3dgs.lionengine.input;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * Test the per-step edges of {@link InputState} driven directly (REQ-IN-001, REQ-IN-003, ADR-0035, ADR-0096).
 *
 * <p>
 * The state of an action in a step is written {@code "D"} (down), {@code "P"} (pressed), {@code "R"} (released) in
 * this order, {@code "-"} when nothing is set.
 * </p>
 */
final class InputStateTest
{
    /** Digital action bound to space and W. */
    private static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Digital action bound to space and the left pointer button. */
    private static final Action FIRE = new Action(1, "fire", ActionKind.DIGITAL);
    /** Analog action. */
    private static final Action MOVE = new Action(3, "move", ActionKind.ANALOG);
    /** Bindings of the tests. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(JUMP, Key.SPACE)
                                                                  .bind(JUMP, Key.W)
                                                                  .bind(FIRE, Key.SPACE)
                                                                  .bind(FIRE, PointerButton.LEFT)
                                                                  .declare(MOVE)
                                                                  .build();

    /**
     * Returns the state of an action in the current step.
     *
     * @param state The input state.
     * @param action The action.
     * @return The state, such as {@code "DP"}.
     */
    static String state(InputState state, Action action)
    {
        final StringBuilder text = new StringBuilder();
        if (state.isDown(action))
        {
            text.append('D');
        }
        if (state.wasPressed(action))
        {
            text.append('P');
        }
        if (state.wasReleased(action))
        {
            text.append('R');
        }
        return text.isEmpty() ? "-" : text.toString();
    }

    /**
     * Advances one step and returns the state of an action.
     *
     * @param state The input state.
     * @param action The action.
     * @return The state in the new step.
     */
    private static String step(InputState state, Action action)
    {
        state.advance();
        return state(state, action);
    }

    /**
     * A press is seen by the next step only, the down state lasts until the release, which is seen by one step.
     */
    @Test
    void testPressHoldRelease()
    {
        final InputState state = new InputState(BINDINGS);

        assertEquals("-", state(state, JUMP));
        state.press(Key.W);
        assertEquals("-", state(state, JUMP));
        assertEquals("DP", step(state, JUMP));
        assertEquals("D", step(state, JUMP));
        assertEquals("D", step(state, JUMP));
        state.release(Key.W);
        assertEquals("D", state(state, JUMP));
        assertEquals("R", step(state, JUMP));
        assertEquals("-", step(state, JUMP));
    }

    /**
     * A press and a release before the same step report both edges in that step, the action up.
     */
    @Test
    void testTap()
    {
        final InputState state = new InputState(BINDINGS);
        state.press(Key.W);
        state.release(Key.W);

        assertEquals("PR", step(state, JUMP));
        assertEquals("-", step(state, JUMP));
    }

    /**
     * A release and a press before the same step, the action held before: both edges, the action down.
     */
    @Test
    void testReleaseAndPressAgain()
    {
        final InputState state = new InputState(BINDINGS);
        state.press(Key.W);
        state.advance();
        state.release(Key.W);
        state.press(Key.W);

        assertEquals("DPR", step(state, JUMP));
        assertEquals("D", step(state, JUMP));
    }

    /**
     * Without a step, the edges wait.
     */
    @Test
    void testEdgesWait()
    {
        final InputState state = new InputState(BINDINGS);
        state.press(Key.W);
        state.release(Key.W);
        state.press(Key.SPACE);

        assertEquals("-", state(state, JUMP));
        assertEquals("DPR", step(state, JUMP));
        assertEquals("DP", state(state, FIRE));
    }

    /**
     * An action with several codes is down while any of them is held; edges only on its first press and last
     * release.
     */
    @Test
    void testSeveralCodes()
    {
        final InputState state = new InputState(BINDINGS);
        state.press(Key.SPACE);
        assertEquals("DP", step(state, JUMP));
        state.press(Key.W);
        assertEquals("D", step(state, JUMP));
        state.release(Key.SPACE);
        assertEquals("D", step(state, JUMP));
        state.release(Key.W);
        assertEquals("R", step(state, JUMP));
    }

    /**
     * One code serves every action bound to it.
     */
    @Test
    void testSharedCode()
    {
        final InputState state = new InputState(BINDINGS);
        state.press(PointerButton.LEFT);
        state.advance();
        state.press(Key.SPACE);
        state.advance();

        assertEquals("DP", state(state, JUMP));
        assertEquals("D", state(state, FIRE));
    }

    /**
     * Key repeat and the release of a code not held are ignored; unbound codes change nothing.
     */
    @Test
    void testRepeatAndUnheld()
    {
        final InputState state = new InputState(BINDINGS);
        state.release(Key.W);
        assertEquals("-", step(state, JUMP));
        state.press(Key.W);
        state.advance();
        state.press(Key.W);
        state.press(Key.W);
        assertEquals("D", step(state, JUMP));
        state.release(Key.W);
        state.release(Key.W);
        assertEquals("R", step(state, JUMP));
        state.press(Key.A);
        assertEquals("-", step(state, JUMP));
    }

    /**
     * Rebinding keeps the held codes: an action that becomes held is pressed, one that is no longer held is
     * released, pending edges and the current step are kept.
     */
    @Test
    void testRebinding()
    {
        final InputState state = new InputState(BINDINGS);
        state.press(Key.W);
        state.advance();
        state.press(PointerButton.LEFT);

        final Action menu = new Action(5, "menu", ActionKind.DIGITAL);
        final Bindings swapped = new BindingsBuilder().bind(JUMP, Key.SPACE)
                                                      .bind(FIRE, PointerButton.LEFT)
                                                      .bind(FIRE, Key.W)
                                                      .bind(menu, Key.W)
                                                      .build();
        state.setBindings(swapped);

        assertSame(swapped, state.getBindings());
        assertEquals("DP", state(state, JUMP));
        assertEquals("-", state(state, FIRE));
        assertEquals("-", state(state, menu));
        state.advance();
        assertEquals("R", state(state, JUMP));
        assertEquals("DP", state(state, FIRE));
        assertEquals("DP", state(state, menu));
        state.release(Key.W);
        assertEquals("D", step(state, FIRE));
        assertEquals("R", state(state, menu));
    }

    /**
     * An action whose id changes owner is a new action: its previous state is not carried.
     */
    @Test
    void testRebindingOtherAction()
    {
        final InputState state = new InputState(BINDINGS);
        state.press(Key.W);
        state.advance();
        final Action other = new Action(0, "other", ActionKind.DIGITAL);
        state.setBindings(new BindingsBuilder().bind(other, Key.A).build());

        assertEquals("-", state(state, other));
        assertEquals("-", step(state, other));
        assertThrows(IllegalArgumentException.class, () -> state.isDown(JUMP));
        state.press(Key.A);
        assertEquals("DP", step(state, other));
    }

    /**
     * Undeclared and analog actions, unknown codes and missing bindings are refused.
     */
    @Test
    void testInvalid()
    {
        final InputState state = new InputState(BINDINGS);
        final Action undeclared = new Action(2, "undeclared", ActionKind.DIGITAL);
        final Action outside = new Action(200, "outside", ActionKind.DIGITAL);

        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                            () -> state.isDown(undeclared));
        assertEquals(InputState.ERROR_UNDECLARED + undeclared, error.getMessage());
        assertThrows(IllegalArgumentException.class, () -> state.wasPressed(outside));
        assertThrows(IllegalArgumentException.class, () -> state.wasReleased(null));
        final IllegalArgumentException analog = assertThrows(IllegalArgumentException.class,
                                                             () -> state.isDown(MOVE));
        assertEquals(InputState.ERROR_NOT_DIGITAL + MOVE, analog.getMessage());
        assertThrows(IllegalArgumentException.class, () -> state.press(0));
        assertThrows(IllegalArgumentException.class, () -> state.release(0x0400));
        assertThrows(IllegalArgumentException.class, () -> state.setBindings(null));
        assertThrows(IllegalArgumentException.class, () -> new InputState(null));
    }
}
