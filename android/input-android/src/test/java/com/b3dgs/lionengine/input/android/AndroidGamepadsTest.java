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
package com.b3dgs.lionengine.input.android;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;

/**
 * Test the gamepad slots on the JVM: one device per slot after the built-in device, the lowest free slot kept by a
 * gamepad while it stays connected, the connection and disconnection edges, the buttons, axes and hat, the focus loss
 * and the drops (REQ-IN-002, REQ-IN-004, REQ-IN-005, ADR-0098, ADR-0099, ADR-0122, ADR-0472).
 */
final class AndroidGamepadsTest
{
    /** Android device id of the first gamepad. */
    private static final int FIRST = 101;
    /** Android device id of the second gamepad. */
    private static final int SECOND = 102;

    /** Inbox of the tests. */
    private final InboxSpy inbox = new InboxSpy();
    /** Gamepads under test. */
    private final AndroidGamepads gamepads = new AndroidGamepads(inbox);
    /** State of the first slot. */
    private final InputState state = AndroidFixtures.state();

    /**
     * Creates the test.
     */
    AndroidGamepadsTest()
    {
        gamepads.getDevice(0).attach(state);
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
     * Slot {@code s} is a detached and disconnected device of index {@code s + 1}; a slot out of range is refused.
     */
    @Test
    void testSlots()
    {
        final AndroidGamepads other = new AndroidGamepads(new InboxSpy());
        assertEquals(InputState.DEVICES - 1, AndroidGamepads.SLOTS);
        for (int slot = 0; slot < AndroidGamepads.SLOTS; slot++)
        {
            final InputDevice device = other.getDevice(slot);
            assertEquals(slot + 1, device.getIndex());
            assertFalse(device.isConnected());
            assertFalse(device.isAttached());
            assertNotSame(device, gamepads.getDevice(slot));
        }
        assertThrows(IllegalArgumentException.class, () -> other.getDevice(-1));
        assertThrows(IllegalArgumentException.class, () -> other.getDevice(AndroidGamepads.SLOTS));
    }

    /**
     * A gamepad takes the lowest free slot and keeps it while connected; a freed slot goes to the next gamepad; a
     * gamepad beyond the last slot is ignored.
     */
    @Test
    void testLowestFreeSlot()
    {
        assertEquals(0, gamepads.connect(FIRST));
        assertEquals(1, gamepads.connect(SECOND));
        assertEquals(0, gamepads.connect(FIRST));
        assertTrue(gamepads.isConnected(FIRST));

        gamepads.disconnect(FIRST);
        gamepads.disconnect(FIRST);
        assertFalse(gamepads.isConnected(FIRST));
        assertEquals(1, gamepads.connect(SECOND));
        assertEquals(0, gamepads.connect(FIRST + 10));

        for (int id = 0; id < AndroidGamepads.SLOTS - 2; id++)
        {
            assertEquals(id + 2, gamepads.connect(id));
        }
        assertEquals(-1, gamepads.connect(FIRST));
        assertFalse(gamepads.isConnected(FIRST));
    }

    /**
     * The connection and disconnection reach the attached state as edges of the index of the slot; the disconnection
     * releases what the gamepad held.
     */
    @Test
    void testConnection()
    {
        gamepads.connect(FIRST);
        step();
        assertTrue(state.wasConnected(1));
        assertTrue(gamepads.getDevice(0).isConnected());

        gamepads.button(FIRST, GamepadButton.A, true);
        step();
        assertTrue(state.wasPressed(AndroidFixtures.FIRE));

        gamepads.disconnect(FIRST);
        step();
        assertTrue(state.wasDisconnected(1));
        assertTrue(state.wasReleased(AndroidFixtures.FIRE));
        assertFalse(gamepads.getDevice(0).isConnected());
    }

    /**
     * A button, an axis or the hat of a gamepad without slot connects it first.
     */
    @Test
    void testConnectAtFirstEvent()
    {
        gamepads.button(FIRST, GamepadButton.A, true);
        step();
        assertTrue(state.wasConnected(1));
        assertTrue(state.wasPressed(AndroidFixtures.FIRE));

        gamepads.axis(SECOND, GamepadAxis.LEFT_X, 0.5);
        gamepads.hat(SECOND + 1, 1.0, 0.0);
        assertTrue(gamepads.isConnected(SECOND));
        assertTrue(gamepads.isConnected(SECOND + 1));

        gamepads.button(FIRST, GamepadButton.A, false);
        step();
        assertTrue(state.wasReleased(AndroidFixtures.FIRE));
    }

    /**
     * Axes take their raw values, the dead zone being the state's.
     */
    @Test
    void testAxes()
    {
        gamepads.axis(FIRST, GamepadAxis.LEFT_X, -0.75);
        gamepads.axis(FIRST, GamepadAxis.RIGHT_TRIGGER, 0.25);
        step();
        assertEquals(-0.75, state.getValue(AndroidFixtures.STEER));
        assertEquals(0.25, state.getValue(AndroidFixtures.THROTTLE));
    }

    /**
     * The hat presses one D-pad button per direction beyond half its range and releases the other.
     */
    @Test
    void testHat()
    {
        gamepads.hat(FIRST, -1.0, 0.0);
        step();
        assertTrue(state.isDown(AndroidFixtures.LEFT_PAD));
        assertFalse(state.isDown(AndroidFixtures.RIGHT_PAD));

        gamepads.hat(FIRST, 1.0, 1.0);
        step();
        assertTrue(state.wasReleased(AndroidFixtures.LEFT_PAD));
        assertTrue(state.wasPressed(AndroidFixtures.RIGHT_PAD));
        assertTrue(state.wasPressed(AndroidFixtures.DOWN_PAD));

        gamepads.hat(FIRST, 0.4, -0.6);
        step();
        assertFalse(state.isDown(AndroidFixtures.RIGHT_PAD));
        assertFalse(state.isDown(AndroidFixtures.DOWN_PAD));
        assertTrue(state.isDown(AndroidFixtures.UP_PAD));

        gamepads.hat(FIRST, 0.0, 0.0);
        step();
        assertTrue(state.wasReleased(AndroidFixtures.UP_PAD));
    }

    /**
     * A gamepad whose D-pad sends keys has a hat at rest: a stick event, which gives the hat too, does not release a
     * direction held as a key; the hat still releases the direction it pressed itself, and starts at rest again after a
     * release of everything and for the next gamepad of the slot.
     */
    @Test
    void testHatKeepsDirectionKeys()
    {
        gamepads.button(FIRST, GamepadButton.DPAD_LEFT, true);
        gamepads.axis(FIRST, GamepadAxis.LEFT_X, 0.5);
        gamepads.hat(FIRST, 0.0, 0.0);
        step();
        assertTrue(state.isDown(AndroidFixtures.LEFT_PAD));

        gamepads.button(FIRST, GamepadButton.DPAD_LEFT, false);
        gamepads.hat(FIRST, 0.0, 1.0);
        step();
        assertFalse(state.isDown(AndroidFixtures.LEFT_PAD));
        assertTrue(state.isDown(AndroidFixtures.DOWN_PAD));

        gamepads.releaseAll();
        gamepads.hat(FIRST, 0.0, 1.0);
        step();
        assertTrue(state.wasReleased(AndroidFixtures.DOWN_PAD));
        assertTrue(state.wasPressed(AndroidFixtures.DOWN_PAD));

        gamepads.disconnect(FIRST);
        gamepads.hat(SECOND, 0.0, 1.0);
        step();
        assertTrue(state.wasPressed(AndroidFixtures.DOWN_PAD));
    }

    /**
     * A gamepad without trigger axes gives its trigger keys as the ends of the triggers, and the events of its sticks
     * do not release them; the keys of a gamepad with trigger axes are passed on.
     */
    @Test
    void testTriggerKeys()
    {
        final AndroidGamepads keysOnly = new AndroidGamepads(inbox, MotorSource.NONE, id -> id != FIRST);
        final InputState second = AndroidFixtures.state();
        keysOnly.getDevice(0).attach(state);
        keysOnly.getDevice(1).attach(second);

        assertTrue(keysOnly.triggerKey(FIRST, GamepadAxis.RIGHT_TRIGGER, true));
        keysOnly.trigger(FIRST, GamepadAxis.RIGHT_TRIGGER, 0.0);
        step();
        assertEquals(1.0, state.getValue(AndroidFixtures.THROTTLE));
        assertTrue(keysOnly.triggerKey(FIRST, GamepadAxis.RIGHT_TRIGGER, false));
        step();
        assertEquals(0.0, state.getValue(AndroidFixtures.THROTTLE));

        keysOnly.trigger(SECOND, GamepadAxis.RIGHT_TRIGGER, 0.5);
        assertFalse(keysOnly.triggerKey(SECOND, GamepadAxis.RIGHT_TRIGGER, true));
        inbox.deliverAll();
        second.advance();
        assertEquals(0.5, second.getValue(AndroidFixtures.THROTTLE));
    }

    /**
     * A disconnection dropped because the inbox was full is posted again without an event of its slot, once; nothing is
     * posted when nothing was dropped.
     */
    @Test
    void testRecover()
    {
        final InboxSpy small = new InboxSpy(1);
        final AndroidGamepads slots = new AndroidGamepads(small);
        slots.getDevice(0).attach(state);
        slots.connect(FIRST);
        small.deliverAll();
        slots.button(FIRST, GamepadButton.A, true);
        slots.disconnect(FIRST);
        small.deliverAll();
        assertTrue(slots.getDevice(0).isConnected());

        slots.recover();
        assertEquals(1, small.getPendingCount());
        small.deliverAll();
        assertFalse(slots.getDevice(0).isConnected());
        state.advance();
        assertTrue(state.wasDisconnected(1));
        assertFalse(state.isDown(AndroidFixtures.FIRE));

        slots.recover();
        assertEquals(0, small.getPendingCount());
    }

    /**
     * Releasing everything releases the buttons and axes of the connected gamepads only; the slots of the others post
     * nothing.
     */
    @Test
    void testReleaseAll()
    {
        gamepads.button(FIRST, GamepadButton.A, true);
        gamepads.axis(FIRST, GamepadAxis.RIGHT_TRIGGER, 0.5);
        step();
        final int posted = inbox.getPosted().size();

        gamepads.releaseAll();
        assertEquals(posted + 1, inbox.getPosted().size());
        step();
        assertTrue(state.wasReleased(AndroidFixtures.FIRE));
        assertEquals(0.0, state.getValue(AndroidFixtures.THROTTLE));
        assertTrue(gamepads.isConnected(FIRST));
    }

    /**
     * Events beyond the capacity of the inbox are dropped and counted by the slots.
     */
    @Test
    void testDropped()
    {
        final AndroidGamepads full = new AndroidGamepads(new InboxSpy(1));
        full.connect(FIRST);
        full.button(FIRST, GamepadButton.A, true);

        assertEquals(1L, full.getDroppedCount());
        assertEquals(0L, gamepads.getDroppedCount());
    }
}
