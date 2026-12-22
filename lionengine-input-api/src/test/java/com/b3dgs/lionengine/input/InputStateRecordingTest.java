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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.InboxSpy;

/**
 * Test {@link InputState} recording and replay, and the device connection edges (REQ-IN-005, REQ-MP-001, ADR-0024,
 * ADR-0038, ADR-0099).
 */
final class InputStateRecordingTest
{
    /** Steps of the recorded run. */
    private static final int STEPS = 300;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Digital action. */
    private static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Digital action. */
    private static final Action FIRE = new Action(1, "fire", ActionKind.DIGITAL);
    /** Analog action. */
    private static final Action MOVE = new Action(2, "move", ActionKind.ANALOG);
    /** Bindings of the tests. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(JUMP, Key.SPACE)
                                                                  .bind(FIRE, PointerButton.LEFT)
                                                                  .bindNegative(MOVE, Key.LEFT)
                                                                  .bind(MOVE, Key.RIGHT)
                                                                  .bindAxis(MOVE, GamepadAxis.LEFT_X, 1, 0.2)
                                                                  .build();

    /**
     * Applies the scripted input of a step: a pseudo-random but fixed pattern of presses, releases, taps and stick
     * values.
     *
     * @param device The device.
     * @param step The step.
     */
    private static void script(FakeDevice device, int step)
    {
        final int[] codes =
        {
            Key.SPACE, PointerButton.LEFT, Key.LEFT, Key.RIGHT
        };
        final int code = codes[step * 7 % codes.length];
        switch (step % 5)
        {
            case 0 -> device.press(code);
            case 1 -> device.release(code);
            case 2 -> device.tap(code);
            case 3 -> device.axis(GamepadAxis.LEFT_X, (step % 11 - 5) / 5.0);
            default -> device.focusLost();
        }
    }

    /**
     * Describes the state of a step, for comparison.
     *
     * @param state The state.
     * @return The description.
     */
    private static String describe(InputState state)
    {
        return state.isDown(JUMP)
               + " " + state.wasPressed(JUMP)
               + " " + state.wasReleased(JUMP)
               + " " + state.isDown(FIRE)
               + " " + state.wasPressed(FIRE)
               + " " + state.wasReleased(FIRE)
               + " " + state.getValue(MOVE);
    }

    /**
     * A run recorded step by step and replayed into another state gives the same action states at every step.
     */
    @Test
    void testRecordAndReplay()
    {
        final InboxSpy inbox = new InboxSpy();
        final InputState live = new InputState(BINDINGS);
        final FakeDevice device = new FakeDevice(inbox, live);
        final ActionFrame[] frames = new ActionFrame[STEPS];
        final String[] seen = new String[STEPS];
        for (int step = 0; step < STEPS; step++)
        {
            script(device, step);
            inbox.deliverAll();
            live.advance();
            frames[step] = new ActionFrame(BINDINGS.getActions());
            live.capture(frames[step]);
            seen[step] = describe(live);
        }

        final InputState replay = new InputState(BINDINGS);
        final ActionFrame check = new ActionFrame(BINDINGS.getActions());
        int pressed = 0;
        for (int step = 0; step < STEPS; step++)
        {
            replay.advance(frames[step]);
            assertEquals(seen[step], describe(replay), "Step " + step);
            replay.capture(check);
            assertEquals(frames[step], check);
            pressed += replay.wasPressed(JUMP) ? 1 : 0;
        }
        assertTrue(pressed > 0);
    }

    /**
     * Driving from a frame consumes the pending edges and keeps the held codes for a later step from the devices.
     */
    @Test
    void testFrameThenDevices()
    {
        final InputState state = new InputState(BINDINGS);
        final ActionFrame frame = new ActionFrame(BINDINGS.getActions());
        frame.setDigital(FIRE, true, true, false);
        frame.setValue(MOVE, -0.5);

        state.press(Key.SPACE);
        state.setPointer(0, 1.0, 2.0, true);
        state.connect(1);
        state.advance(frame);
        assertFalse(state.isDown(JUMP));
        assertFalse(state.wasPressed(JUMP));
        assertTrue(state.wasPressed(FIRE));
        assertEquals(-0.5, state.getValue(MOVE));
        assertTrue(state.isPointerInside(0));
        assertTrue(state.wasConnected(1));

        state.advance();
        assertTrue(state.isDown(JUMP));
        assertFalse(state.wasPressed(JUMP));
        assertFalse(state.isDown(FIRE));
        assertEquals(0.0, state.getValue(MOVE));
        assertFalse(state.wasConnected(1));
    }

    /**
     * A frame of other actions, or none, is refused.
     */
    @Test
    void testFrameRefused()
    {
        final InputState state = new InputState(BINDINGS);
        final ActionFrame other = new ActionFrame(List.of(JUMP, FIRE));

        assertThrows(IllegalArgumentException.class, () -> state.advance(null));
        assertThrows(IllegalArgumentException.class, () -> state.advance(other));
        assertThrows(IllegalArgumentException.class, () -> state.capture(null));
        assertThrows(IllegalArgumentException.class, () -> state.capture(other));
    }

    /**
     * Connection edges: each seen by exactly one step, waiting for a step, both in one step; indices checked.
     */
    @Test
    void testConnectionEdges()
    {
        final InputState state = new InputState(BINDINGS);

        state.connect(0);
        state.connect(InputState.DEVICES - 1);
        assertFalse(state.wasConnected(0));
        state.advance();
        assertTrue(state.wasConnected(0));
        assertTrue(state.wasConnected(InputState.DEVICES - 1));
        assertFalse(state.wasConnected(1));
        assertFalse(state.wasDisconnected(0));

        state.disconnect(2);
        state.connect(2);
        state.advance();
        assertFalse(state.wasConnected(0));
        assertTrue(state.wasDisconnected(2));
        assertTrue(state.wasConnected(2));
        state.advance();
        assertFalse(state.wasDisconnected(2));

        assertThrows(IllegalArgumentException.class, () -> state.connect(-1));
        assertThrows(IllegalArgumentException.class, () -> state.disconnect(InputState.DEVICES));
        assertThrows(IllegalArgumentException.class, () -> state.wasConnected(InputState.DEVICES));
        assertThrows(IllegalArgumentException.class, () -> state.wasDisconnected(-1));
    }

    /**
     * Recording and replaying allocate nothing per step, measured in steady state by {@link AllocationMeasure}.
     */
    @Test
    void testNoAllocation()
    {
        final InputState state = new InputState(BINDINGS);
        final ActionFrame frame = new ActionFrame(BINDINGS.getActions());
        frame.setDigital(JUMP, true, true, false);

        final long allocated = AllocationMeasure.steadyState(() -> play(state, frame), ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * Replays a frame, captures it and advances without it, {@value #STEPS} times.
     *
     * @param state The state.
     * @param frame The frame.
     */
    private static void play(InputState state, ActionFrame frame)
    {
        for (int i = 0; i < STEPS; i++)
        {
            state.advance(frame);
            state.capture(frame);
            state.advance();
        }
    }
}
