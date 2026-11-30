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

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Test {@link DeviceEvents} focus loss and hot-plug: index, initial connection, drops, what a disconnected device
 * posts, pointers at the disconnection, and allocation (REQ-IN-005, ADR-0099).
 */
final class DeviceEventsFocusTest
{
    /** Cycles of the allocation test. */
    private static final int CYCLES = 5_000;
    /** Bytes tolerated for the allocation measurement itself: far below one allocation per event. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Action bound to space and to the A button. */
    private static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Action bound to the right trigger. */
    private static final Action THROTTLE = new Action(1, "throttle", ActionKind.ANALOG);
    /** Bindings of the tests. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(JUMP, Key.SPACE)
                                                                  .bind(JUMP, GamepadButton.A)
                                                                  .bind(THROTTLE, GamepadAxis.RIGHT_TRIGGER, 1, 0.0)
                                                                  .build();
    /** Index of the gamepad slot of the tests. */
    private static final int SLOT = 3;
    /** Identity conversion. */
    private static final PointerConversion IDENTITY = new PointerConversion()
    {
        @Override
        public boolean contains(double deviceX, double deviceY)
        {
            return true;
        }

        @Override
        public double toLogicalX(double deviceX)
        {
            return deviceX;
        }

        @Override
        public double toLogicalY(double deviceY)
        {
            return deviceY;
        }
    };

    /**
     * Creates a gamepad slot.
     *
     * @param inbox The inbox.
     * @param connected The initial connection.
     * @return The device.
     */
    private static DeviceEvents slot(Inbox inbox, boolean connected)
    {
        return new DeviceEvents(inbox, DeviceEvents.DEFAULT_CAPACITY, IDENTITY, SLOT, connected);
    }

    /**
     * Index and initial connection; an index out of range is refused.
     */
    @Test
    void testIndexAndConnection()
    {
        final InboxSpy inbox = new InboxSpy();

        assertEquals(0, new DeviceEvents(inbox, 1).getIndex());
        assertTrue(new DeviceEvents(inbox, 1).isConnected());
        assertEquals(SLOT, slot(inbox, false).getIndex());
        assertFalse(slot(inbox, false).isConnected());
        assertTrue(slot(inbox, true).isConnected());
        assertThrows(IllegalArgumentException.class, () -> new DeviceEvents(inbox, 1, IDENTITY, -1, true));
        assertThrows(IllegalArgumentException.class,
                     () -> new DeviceEvents(inbox, 1, IDENTITY, InputState.DEVICES, true));
    }

    /**
     * A disconnected device posts no press, release, axis, move or exit, and reports them accepted.
     */
    @Test
    void testDisconnectedPostsNothing()
    {
        final InboxSpy inbox = new InboxSpy();
        final DeviceEvents events = slot(inbox, false);

        assertTrue(events.press(GamepadButton.A));
        assertTrue(events.release(GamepadButton.A));
        assertTrue(events.axis(GamepadAxis.RIGHT_TRIGGER, 0.5));
        assertTrue(events.move(0, 1.0, 1.0));
        assertTrue(events.exit(0));
        assertTrue(events.disconnect());
        assertTrue(inbox.getPosted().isEmpty());
        assertEquals(0L, events.getDroppedCount());
    }

    /**
     * A dropped focus loss, connection or disconnection keeps the posted state, so the next one is posted.
     */
    @Test
    void testDropped()
    {
        final InboxSpy inbox = new InboxSpy(1);
        final DeviceEvents events = slot(inbox, true);
        final InputState state = new InputState(BINDINGS);
        events.attach(state);

        assertTrue(events.press(GamepadButton.A));
        assertFalse(events.releaseAll());
        assertFalse(events.disconnect());
        assertEquals(2L, events.getDroppedCount());
        inbox.deliverAll();
        state.advance();
        assertTrue(state.isDown(JUMP));

        assertTrue(events.disconnect());
        assertFalse(events.connect());
        inbox.deliverAll();
        state.advance();
        assertTrue(state.wasReleased(JUMP));
        assertTrue(state.wasDisconnected(SLOT));
        assertFalse(events.isConnected());

        assertTrue(events.connect());
        inbox.deliverAll();
        state.advance();
        assertTrue(state.wasConnected(SLOT));
        assertTrue(events.isConnected());
        assertEquals(3L, events.getDroppedCount());
    }

    /**
     * A disconnection resets the axes, flags the pointers outside, and a press after the next connection is posted
     * again even though the code was posted as pressed before.
     */
    @Test
    void testDisconnectResets()
    {
        final InboxSpy inbox = new InboxSpy();
        final DeviceEvents events = slot(inbox, true);
        final InputState state = new InputState(BINDINGS);
        events.attach(state);

        events.press(GamepadButton.A);
        events.axis(GamepadAxis.RIGHT_TRIGGER, 0.5);
        events.move(0, 10.0, 20.0);
        inbox.deliverAll();
        state.advance();
        assertTrue(state.isDown(JUMP));
        assertEquals(0.5, state.getValue(THROTTLE));
        assertTrue(state.isPointerInside(0));

        events.disconnect();
        events.connect();
        events.press(GamepadButton.A);
        events.axis(GamepadAxis.RIGHT_TRIGGER, 0.5);
        assertEquals(7, inbox.getPosted().size());
        inbox.deliverAll();
        state.advance();
        assertTrue(state.wasReleased(JUMP));
        assertTrue(state.wasPressed(JUMP));
        assertTrue(state.isDown(JUMP));
        assertEquals(0.5, state.getValue(THROTTLE));
        assertFalse(state.isPointerInside(0));
        assertEquals(10.0, state.getPointerX(0));
    }

    /**
     * A focus loss posted while detached, then delivered after an attachment, releases nothing in the new state.
     */
    @Test
    void testReleaseAllAfterAttach()
    {
        final InboxSpy inbox = new InboxSpy();
        final DeviceEvents events = new DeviceEvents(inbox, DeviceEvents.DEFAULT_CAPACITY);
        final InputState state = new InputState(BINDINGS);
        state.press(Key.SPACE);
        state.advance();

        events.releaseAll();
        events.attach(state);
        inbox.deliverAll();
        state.advance();
        assertTrue(state.isDown(JUMP));
        assertFalse(state.wasReleased(JUMP));
    }

    /**
     * Posting and delivering focus losses, connections and disconnections through the inbox of a game loop allocates
     * nothing, measured in steady state by {@link AllocationMeasure}.
     */
    @Test
    void testNoAllocation()
    {
        final Inbox inbox = new GameLoop(LoopConfig.DEFAULT, new ControllableClock(), new Log(), step ->
        {
            // No step in this test.
        }, (alpha, delta) ->
        {
            // No rendering in this test.
        }).getInbox();
        final DeviceEvents events = slot(inbox, true);
        final InputState state = new InputState(BINDINGS);
        events.attach(state);
        final int[] released = new int[1];
        final int[] plugged = new int[1];
        final Runnable round = () -> play(events, inbox, state, released, plugged);

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(CYCLES, released[0]);
        assertEquals(CYCLES, plugged[0]);
    }

    /**
     * Runs {@value #CYCLES} cycles and counts the steps that saw the release of the action and the connection of the
     * device.
     *
     * @param events The device.
     * @param inbox The inbox.
     * @param state The state.
     * @param released The number of steps that saw the release, reset then counted.
     * @param plugged The number of steps that saw the connection, reset then counted.
     */
    private static void play(DeviceEvents events, Inbox inbox, InputState state, int[] released, int[] plugged)
    {
        released[0] = 0;
        plugged[0] = 0;
        for (int i = 0; i < CYCLES; i++)
        {
            released[0] += cycle(events, inbox, state);
            plugged[0] += state.wasConnected(SLOT) ? 1 : 0;
        }
    }

    /**
     * Runs one cycle: press, focus loss, press, disconnection, connection, then one step.
     *
     * @param events The device.
     * @param inbox The inbox.
     * @param state The state.
     * @return {@code 1} if the step saw the release of the action.
     */
    private static int cycle(DeviceEvents events, Inbox inbox, InputState state)
    {
        events.press(GamepadButton.A);
        events.releaseAll();
        events.press(GamepadButton.A);
        events.disconnect();
        events.connect();
        inbox.deliverAll();
        state.advance();
        return state.wasReleased(JUMP) && !state.isDown(JUMP) ? 1 : 0;
    }
}
