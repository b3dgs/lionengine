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

import com.b3dgs.lionengine.InboxSpy;

/**
 * Test what {@link DeviceEvents} does when its ring or the inbox is full: the axis values are merged, and after a drop
 * the next event posted brings the state back in line with the device (REQ-IN-002, REQ-IN-004, REQ-IN-005, ADR-0465).
 */
final class DeviceEventsOverflowTest
{
    /** Index of the gamepad slot of the tests. */
    private static final int SLOT = 3;
    /** Action bound to the A button. */
    private static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Action bound to the B button. */
    private static final Action FIRE = new Action(1, "fire", ActionKind.DIGITAL);
    /** Action bound to the right trigger, without dead zone. */
    private static final Action THROTTLE = new Action(2, "throttle", ActionKind.ANALOG);
    /** Bindings of the tests. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(JUMP, GamepadButton.A)
                                                                  .bind(FIRE, GamepadButton.B)
                                                                  .bindAxis(THROTTLE, GamepadAxis.RIGHT_TRIGGER, 1, 0.0)
                                                                  .build();

    /** Inbox of the tests. */
    private final InboxSpy inbox = new InboxSpy();
    /** State of the device. */
    private final InputState state = new InputState(BINDINGS);

    /**
     * Creates a slot attached to the state.
     *
     * @param capacity The capacity of its ring.
     * @param connected The initial connection.
     * @return The events of the slot.
     */
    private DeviceEvents slot(int capacity, boolean connected)
    {
        final DeviceEvents events = new DeviceEvents(inbox, capacity, DeviceEvents.IDENTITY, SLOT, connected);
        events.attach(state);
        return events;
    }

    /**
     * Delivers the inbox and runs one step.
     */
    private void step()
    {
        inbox.deliverAll();
        state.advance();
    }

    /**
     * Any number of values of an axis between two frames take one event, the last value winning, so a press posted
     * after them is not dropped.
     */
    @Test
    void testAxisMerged()
    {
        final DeviceEvents events = slot(2, true);

        for (int i = 1; i <= 5_000; i++)
        {
            assertTrue(events.axis(GamepadAxis.RIGHT_TRIGGER, i / 5_000.0));
            assertTrue(events.axis(GamepadAxis.LEFT_X, -i / 5_000.0));
        }
        assertTrue(events.press(GamepadButton.A));
        assertEquals(3, inbox.getPendingCount());
        assertEquals(0L, events.getDroppedCount());

        step();
        assertEquals(1.0, state.getValue(THROTTLE));
        assertTrue(state.isDown(JUMP));
    }

    /**
     * An axis value posted after a release of everything or a connection change is delivered after it, never merged
     * into a value that waits from before.
     */
    @Test
    void testAxisAfterReleaseNotMerged()
    {
        final DeviceEvents events = slot(8, true);

        assertTrue(events.axis(GamepadAxis.RIGHT_TRIGGER, 0.25));
        assertTrue(events.releaseAll());
        assertTrue(events.axis(GamepadAxis.RIGHT_TRIGGER, 0.5));
        assertTrue(events.axis(GamepadAxis.RIGHT_TRIGGER, 0.75));
        step();
        assertEquals(0.75, state.getValue(THROTTLE));

        assertTrue(events.axis(GamepadAxis.RIGHT_TRIGGER, 0.1));
        assertTrue(events.disconnect());
        assertTrue(events.connect());
        assertTrue(events.axis(GamepadAxis.RIGHT_TRIGGER, 0.2));
        step();
        assertEquals(0.2, state.getValue(THROTTLE));
    }

    /**
     * A dropped release does not leave its code held: the next event posted releases everything first.
     */
    @Test
    void testDroppedRelease()
    {
        final DeviceEvents events = slot(1, true);

        assertTrue(events.press(GamepadButton.A));
        assertFalse(events.release(GamepadButton.A));
        step();
        assertTrue(state.isDown(JUMP));

        assertTrue(events.press(GamepadButton.B));
        step();
        assertTrue(state.wasReleased(JUMP));
        assertFalse(state.isDown(JUMP));
        assertTrue(state.isDown(FIRE));
        assertEquals(1L, events.getDroppedCount());
    }

    /**
     * A dropped press releases everything at the next event too: the codes still held on the platform count from their
     * next press, a key repeat included, and a release of one of them reaches the state.
     */
    @Test
    void testDroppedPress()
    {
        final DeviceEvents events = slot(1, true);

        assertTrue(events.press(GamepadButton.A));
        assertFalse(events.press(GamepadButton.B));
        step();
        assertTrue(state.isDown(JUMP));

        assertTrue(events.release(GamepadButton.A));
        step();
        assertFalse(state.isDown(JUMP));
        assertTrue(state.wasReleased(JUMP));

        assertTrue(events.press(GamepadButton.B));
        step();
        assertTrue(state.isDown(FIRE));
    }

    /**
     * A dropped release is caught up by a pointer move or an axis value as well.
     */
    @Test
    void testCaughtUpByLevel()
    {
        final DeviceEvents events = slot(1, true);

        events.press(GamepadButton.A);
        assertFalse(events.release(GamepadButton.A));
        step();
        assertTrue(events.move(0, 3.0, 4.0));
        step();
        assertFalse(state.isDown(JUMP));
        assertEquals(3.0, state.getPointerX(0));

        events.press(GamepadButton.A);
        assertFalse(events.release(GamepadButton.A));
        step();
        assertTrue(events.axis(GamepadAxis.RIGHT_TRIGGER, 0.5));
        step();
        assertFalse(state.isDown(JUMP));
        assertEquals(0.5, state.getValue(THROTTLE));
    }

    /**
     * A dropped focus loss releases everything at the next event.
     */
    @Test
    void testDroppedReleaseAll()
    {
        final DeviceEvents events = slot(1, true);

        events.press(GamepadButton.A);
        assertFalse(events.releaseAll());
        step();
        assertTrue(state.isDown(JUMP));

        assertTrue(events.press(GamepadButton.A));
        step();
        assertEquals("DPR", InputStateTest.state(state, JUMP));
    }

    /**
     * A dropped disconnection is delivered before the connection of the next gamepad of the slot: what the first one
     * held is released, and the step sees both edges.
     */
    @Test
    void testDroppedDisconnection()
    {
        final DeviceEvents events = slot(1, true);

        events.press(GamepadButton.A);
        assertFalse(events.disconnect());
        step();
        assertTrue(events.isConnected());

        assertTrue(events.connect());
        step();
        assertTrue(state.wasDisconnected(SLOT));
        assertTrue(state.wasConnected(SLOT));
        assertTrue(state.wasReleased(JUMP));
        assertFalse(state.isDown(JUMP));
        assertTrue(events.isConnected());
    }

    /**
     * A dropped connection is delivered before the first press of the gamepad; when the gamepad leaves before, the
     * state never hears of it.
     */
    @Test
    void testDroppedConnection()
    {
        final InboxSpy full = new InboxSpy(1);
        final DeviceEvents events = new DeviceEvents(full, 4, DeviceEvents.IDENTITY, SLOT, false);
        events.attach(state);
        final DeviceEvents other = new DeviceEvents(full, 1, DeviceEvents.IDENTITY, 0, true);

        other.press(Key.A);
        assertFalse(events.connect());
        full.deliverAll();
        assertTrue(events.press(GamepadButton.A));
        full.deliverAll();
        state.advance();
        assertTrue(state.wasConnected(SLOT));
        assertTrue(state.isDown(JUMP));
        assertTrue(events.isConnected());

        assertTrue(events.disconnect());
        assertFalse(events.connect());
        assertTrue(events.disconnect());
        full.deliverAll();
        state.advance();
        assertTrue(state.wasDisconnected(SLOT));
        assertFalse(state.wasConnected(SLOT));
        assertFalse(events.isConnected());
    }

    /**
     * A dropped exit of a pointer flags it outside at the next event.
     */
    @Test
    void testDroppedExit()
    {
        final DeviceEvents events = slot(1, true);

        assertTrue(events.move(0, 5.0, 6.0));
        assertTrue(events.press(GamepadButton.A));
        assertFalse(events.exit(0));
        step();
        assertTrue(state.isPointerInside(0));

        assertTrue(events.move(1, 1.0, 1.0));
        step();
        assertFalse(state.isPointerInside(0));
        assertTrue(state.isPointerInside(1));
        assertEquals(5.0, state.getPointerX(0));
    }
}
