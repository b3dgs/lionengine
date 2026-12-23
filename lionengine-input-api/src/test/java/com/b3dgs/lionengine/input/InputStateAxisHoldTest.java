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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.InboxSpy;

/**
 * Test the sticks and triggers bound to digital actions of an {@link InputState}: the threshold, its lower release, the
 * halves, several devices, rebinding and the axis pushed in the step (REQ-IN-001, REQ-IN-004, ADR-0472).
 */
final class InputStateAxisHoldTest
{
    /** Steps of the allocation test. */
    private static final int STEPS = 10_000;
    /** Bytes tolerated for the allocation measurement itself: far below one allocation per step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Action on the right trigger, with a button too. */
    private static final Action FIRE = Action.digital(0, "fire");
    /** Action on the upper half of the left stick. */
    private static final Action UP = Action.digital(1, "up");
    /** Action on the lower half of the left stick. */
    private static final Action DOWN = Action.digital(2, "down");
    /** Analog action on the same axis. */
    private static final Action CLIMB = Action.analog(3, "climb");
    /** Bindings of the tests. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(FIRE, GamepadButton.A)
                                                                  .bindThreshold(FIRE,
                                                                                 GamepadAxis.RIGHT_TRIGGER,
                                                                                 1,
                                                                                 0.75)
                                                                  .bindNegative(UP, GamepadAxis.LEFT_Y)
                                                                  .bind(DOWN, GamepadAxis.LEFT_Y)
                                                                  .bind(CLIMB, GamepadAxis.LEFT_Y)
                                                                  .build();

    /** State under test. */
    private final InputState state = new InputState(BINDINGS);

    /**
     * Sets an axis, advances one step and gives the state of an action.
     *
     * @param axis The axis.
     * @param value The raw value.
     * @param action The action.
     * @return The state, as {@link InputStateTest#state(InputState, Action)}.
     */
    private String step(int axis, double value, Action action)
    {
        state.setAxis(axis, value);
        state.advance();
        return InputStateTest.state(state, action);
    }

    /**
     * An axis holds the action from its threshold on and releases it only under a lower value.
     */
    @Test
    void testThreshold()
    {
        assertEquals("-", step(GamepadAxis.RIGHT_TRIGGER, 0.74, FIRE));
        assertEquals("DP", step(GamepadAxis.RIGHT_TRIGGER, 0.75, FIRE));
        assertEquals("D", step(GamepadAxis.RIGHT_TRIGGER, 0.61, FIRE));
        assertEquals("R", step(GamepadAxis.RIGHT_TRIGGER, 0.59, FIRE));
        assertEquals("-", step(GamepadAxis.RIGHT_TRIGGER, 0.74, FIRE));
    }

    /**
     * Each half of a stick axis holds its own action, and the analog action keeps its value.
     */
    @Test
    void testHalves()
    {
        assertEquals("DP", step(GamepadAxis.LEFT_Y, -0.5, UP));
        assertEquals("-", InputStateTest.state(state, DOWN));
        assertTrue(state.getValue(CLIMB) < 0.0);

        assertEquals("R", step(GamepadAxis.LEFT_Y, 1.0, UP));
        assertEquals("DP", InputStateTest.state(state, DOWN));
        assertEquals(1.0, state.getValue(CLIMB));
    }

    /**
     * An axis counts as a code: with a button held too the action has one press, and is released by the last of both. A
     * push let go before the step gives both edges.
     */
    @Test
    void testWithButton()
    {
        state.press(GamepadButton.A);
        state.advance();
        assertEquals("D", step(GamepadAxis.RIGHT_TRIGGER, 1.0, FIRE));
        state.release(GamepadButton.A);
        assertEquals("D", step(GamepadAxis.RIGHT_TRIGGER, 0.9, FIRE));
        assertEquals("R", step(GamepadAxis.RIGHT_TRIGGER, 0.0, FIRE));

        state.setAxis(GamepadAxis.RIGHT_TRIGGER, 1.0);
        assertEquals("PR", step(GamepadAxis.RIGHT_TRIGGER, 0.0, FIRE));
    }

    /**
     * Of two gamepads the one that pushes the axis the furthest counts, and unplugging it releases the action.
     */
    @Test
    void testTwoDevices()
    {
        final InboxSpy inbox = new InboxSpy();
        final FakeDevice first = new FakeDevice(inbox, state, 1, true);
        final FakeDevice second = new FakeDevice(inbox, state, 2, true);
        first.axis(GamepadAxis.LEFT_Y, 0.9);
        second.axis(GamepadAxis.LEFT_Y, 0.01);
        inbox.deliverAll();
        state.advance();
        assertEquals("DP", InputStateTest.state(state, DOWN));

        first.disconnect();
        inbox.deliverAll();
        state.advance();
        assertEquals("R", InputStateTest.state(state, DOWN));
    }

    /**
     * New bindings keep an axis held between its release value and its threshold when it stays bound to the action,
     * hold a new action from the threshold on, and release an action that lost its axis.
     */
    @Test
    void testRebind()
    {
        step(GamepadAxis.LEFT_Y, 0.6, DOWN);
        step(GamepadAxis.LEFT_Y, 0.45, DOWN);
        state.setBindings(new BindingsBuilder(BINDINGS).bind(FIRE, GamepadAxis.LEFT_Y).build());
        state.advance();
        assertEquals("D", InputStateTest.state(state, DOWN));
        assertEquals("-", InputStateTest.state(state, FIRE));

        assertEquals("DP", step(GamepadAxis.LEFT_Y, 0.5, FIRE));
        state.setBindings(new BindingsBuilder(BINDINGS).clear(DOWN).bindNegative(DOWN, GamepadAxis.LEFT_Y).build());
        state.advance();
        assertEquals("R", InputStateTest.state(state, DOWN));
        assertEquals("R", InputStateTest.state(state, FIRE));
    }

    /**
     * The first axis pushed is told once with its half, whatever is bound to it, and again only after it was let go.
     */
    @Test
    void testPushedAxis()
    {
        state.advance();
        assertEquals(InputState.NO_CODE, state.getPushedAxis());
        assertEquals(0, state.getPushedSign());

        state.setAxis(GamepadAxis.RIGHT_X, -0.6);
        state.setAxis(GamepadAxis.LEFT_TRIGGER, 1.0);
        state.advance();
        assertEquals(GamepadAxis.RIGHT_X, state.getPushedAxis());
        assertEquals(-1, state.getPushedSign());
        assertEquals(InputState.NO_CODE, state.getPressedCode());

        state.setAxis(GamepadAxis.RIGHT_X, -0.45);
        state.setAxis(GamepadAxis.RIGHT_X, -0.6);
        state.advance();
        assertEquals(InputState.NO_CODE, state.getPushedAxis());

        state.setAxis(GamepadAxis.RIGHT_X, 1.0);
        state.advance();
        assertEquals(GamepadAxis.RIGHT_X, state.getPushedAxis());
        assertEquals(1, state.getPushedSign());
    }

    /**
     * Pushing and letting go an axis at each step allocates nothing.
     */
    @Test
    void testNoAllocation()
    {
        final int[] presses = new int[1];
        final Runnable round = () -> presses[0] = play();

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(STEPS, presses[0]);
    }

    /**
     * Pushes and lets go the trigger, many times.
     *
     * @return The number of presses seen.
     */
    private int play()
    {
        int presses = 0;
        for (int i = 0; i < STEPS; i++)
        {
            state.setAxis(GamepadAxis.RIGHT_TRIGGER, 1.0);
            state.advance();
            state.setAxis(GamepadAxis.RIGHT_TRIGGER, 0.0);
            presses += state.wasPressed(FIRE) ? 1 : 0;
        }
        return presses;
    }
}
