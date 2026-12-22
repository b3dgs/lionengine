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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.InboxSpy;

/**
 * Test several devices attached to one {@link InputState}: a code is held while one of them holds it, and an axis takes
 * the largest magnitude among them after the dead zone (REQ-IN-004, REQ-IN-005, ADR-0465).
 */
final class InputStateDevicesTest
{
    /** Steps of the allocation test. */
    private static final int STEPS = 10_000;
    /** Bytes tolerated for the allocation measurement itself: far below one allocation per step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Action bound to the A button. */
    private static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Action bound to the left stick, with the default dead zone. */
    private static final Action MOVE = new Action(1, "move", ActionKind.ANALOG);
    /** Action bound to the A button by a second table. */
    private static final Action FIRE = new Action(2, "fire", ActionKind.DIGITAL);
    /** Bindings of the tests. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(JUMP, GamepadButton.A)
                                                                  .bind(MOVE, GamepadAxis.LEFT_X)
                                                                  .build();

    /** Inbox of the devices. */
    private final InboxSpy inbox = new InboxSpy();
    /** State of the two gamepads. */
    private final InputState state = new InputState(BINDINGS);
    /** First gamepad. */
    private final FakeDevice first = new FakeDevice(inbox, state, 1, true);
    /** Second gamepad. */
    private final FakeDevice second = new FakeDevice(inbox, state, 2, true);

    /**
     * Delivers the inbox and runs one step.
     */
    private void step()
    {
        inbox.deliverAll();
        state.advance();
    }

    /**
     * The release of a button by one gamepad does not release it while the other holds it, and the press of a button
     * already held gives no new edge.
     */
    @Test
    void testButtonHeldByTwo()
    {
        first.press(GamepadButton.A);
        step();
        assertEquals("DP", InputStateTest.state(state, JUMP));
        assertEquals(GamepadButton.A, state.getPressedCode());

        second.press(GamepadButton.A);
        step();
        assertEquals("D", InputStateTest.state(state, JUMP));
        assertEquals(InputState.NO_CODE, state.getPressedCode());

        second.release(GamepadButton.A);
        step();
        assertEquals("D", InputStateTest.state(state, JUMP));

        first.release(GamepadButton.A);
        step();
        assertEquals("R", InputStateTest.state(state, JUMP));
    }

    /**
     * The noise of an idle gamepad, inside the dead zone, leaves the stick the other one holds; the larger magnitude
     * wins above it, whichever moved last.
     */
    @Test
    void testIdleNoise()
    {
        first.axis(GamepadAxis.LEFT_X, 1.0);
        second.axis(GamepadAxis.LEFT_X, 0.01);
        step();
        assertEquals(1.0, state.getValue(MOVE));

        second.axis(GamepadAxis.LEFT_X, -0.5);
        step();
        assertEquals(1.0, state.getValue(MOVE));

        first.axis(GamepadAxis.LEFT_X, 0.0);
        step();
        assertTrue(state.getValue(MOVE) < 0.0);
    }

    /**
     * The vertical axis of one gamepad does not count in the radial dead zone of the other.
     */
    @Test
    void testDeadZonePerDevice()
    {
        first.axis(GamepadAxis.LEFT_X, 0.1);
        second.axis(GamepadAxis.LEFT_Y, 1.0);
        step();

        assertEquals(0.0, state.getValue(MOVE));
    }

    /**
     * Unplugging one gamepad releases what it held alone: the button and the stick the other holds stay.
     */
    @Test
    void testUnplug()
    {
        first.press(GamepadButton.A);
        first.axis(GamepadAxis.LEFT_X, 1.0);
        second.press(GamepadButton.A);
        second.axis(GamepadAxis.LEFT_X, 0.5);
        step();

        second.disconnect();
        step();
        assertTrue(state.wasDisconnected(2));
        assertEquals("D", InputStateTest.state(state, JUMP));
        assertEquals(1.0, state.getValue(MOVE));

        first.detach();
        state.advance();
        assertEquals("R", InputStateTest.state(state, JUMP));
        assertEquals(0.0, state.getValue(MOVE));
    }

    /**
     * A direct press and a direct axis value count as one more source beside the devices, and new bindings see a button
     * two sources hold once.
     */
    @Test
    void testDirectCalls()
    {
        state.press(GamepadButton.A);
        state.press(GamepadButton.A);
        state.setAxis(GamepadAxis.LEFT_X, 1.0);
        first.press(GamepadButton.A);
        first.axis(GamepadAxis.LEFT_X, 0.2);
        step();
        assertEquals(1.0, state.getValue(MOVE));

        state.setBindings(new BindingsBuilder().bind(FIRE, GamepadButton.A).build());
        state.release(GamepadButton.A);
        step();
        assertEquals("DP", InputStateTest.state(state, FIRE));

        first.release(GamepadButton.A);
        step();
        assertEquals("R", InputStateTest.state(state, FIRE));
        assertFalse(state.isDown(FIRE));
    }

    /**
     * Steps of a state fed by two gamepads allocate nothing.
     */
    @Test
    void testNoAllocation()
    {
        first.axis(GamepadAxis.LEFT_X, 0.5);
        second.axis(GamepadAxis.LEFT_X, -0.75);
        step();
        final double[] sum = new double[1];
        final Runnable round = () -> sum[0] = play(state);

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(sum[0] < 0.0);
    }

    /**
     * Presses and releases a button of a third device and advances, many times.
     *
     * @param state The state.
     * @return The sum of the values of the stick action.
     */
    private static double play(InputState state)
    {
        double sum = 0.0;
        for (int i = 0; i < STEPS; i++)
        {
            state.press(GamepadButton.A);
            state.advance();
            state.release(GamepadButton.A);
            sum += state.getValue(MOVE);
        }
        return sum;
    }
}
