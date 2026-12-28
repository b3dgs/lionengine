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
package com.b3dgs.lionengine.input.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;

/**
 * Test the gamepad slots on the JVM: the connection, the state posted when it changes, the focus and the vibration
 * (REQ-IN-004, REQ-IN-005, REQ-IN-011, ADR-0545).
 */
final class WebGamepadsTest
{
    /** Inbox of the tests. */
    private final InboxSpy inbox = new InboxSpy();
    /** Gamepads of the browser. */
    private final FakePads pads = new FakePads();
    /** Slots under test. */
    private final WebGamepads gamepads = new WebGamepads(inbox, pads);
    /** State of the first slot. */
    private final InputState state = WebFixtures.state();
    /** First slot. */
    private final InputDevice device = gamepads.getDevice(0);

    /**
     * Creates the test.
     */
    WebGamepadsTest()
    {
        device.attach(state);
    }

    /**
     * Reads the gamepads and runs one step.
     */
    private void step()
    {
        gamepads.poll();
        inbox.deliverAll();
        state.advance();
    }

    /**
     * The buttons and the axes reach the slot, a state that did not change posts nothing, and a gamepad that leaves
     * releases all.
     */
    @Test
    void testPoll()
    {
        step();
        assertFalse(device.isConnected());
        pads.setConnected(0, true);
        pads.setPressed(0, GamepadButton.A, true);
        pads.setAxis(0, GamepadAxis.LEFT_X, -0.5);
        pads.setAxis(0, GamepadAxis.RIGHT_TRIGGER, 1.0);
        step();
        assertTrue(device.isConnected());
        assertTrue(state.wasPressed(WebFixtures.FIRE));
        assertEquals(-0.5, state.getValue(WebFixtures.STEER), 0.001);
        assertEquals(1.0, state.getValue(WebFixtures.THROTTLE), 0.001);

        final int posted = inbox.getPosted().size();
        gamepads.poll();
        assertEquals(posted, inbox.getPosted().size());

        pads.setPressed(0, GamepadButton.A, false);
        step();
        assertTrue(state.wasReleased(WebFixtures.FIRE));

        pads.setConnected(0, false);
        step();
        assertFalse(device.isConnected());
        assertEquals(0.0, state.getValue(WebFixtures.THROTTLE), 0.001);
        assertEquals(0L, gamepads.getDroppedCount());
    }

    /**
     * Without the focus nothing is held, whatever the gamepad gives; the state is read again with the focus.
     */
    @Test
    void testFocus()
    {
        pads.setConnected(0, true);
        pads.setPressed(0, GamepadButton.A, true);
        step();
        gamepads.setFocused(false);
        assertEquals("0 0.0 0.0 0.0", pads.takeRumble());
        step();
        assertFalse(state.isDown(WebFixtures.FIRE));
        gamepads.setFocused(true);
        step();
        assertTrue(state.isDown(WebFixtures.FIRE));
    }

    /**
     * A vibration reaches a connected gamepad that can, while the page has the focus.
     */
    @Test
    void testRumble()
    {
        assertFalse(device.canRumble());
        device.rumble(0.5, 1.0, 0.25);
        device.stopRumble();
        assertNull(pads.takeRumble());

        pads.setConnected(0, true);
        pads.setConnected(1, true);
        step();
        assertTrue(device.canRumble());
        assertFalse(gamepads.getDevice(1).canRumble());
        device.rumble(0.5, 1.0, 0.25);
        assertEquals("0 0.5 1.0 0.25", pads.takeRumble());
        device.stopRumble();
        assertEquals("0 0.0 0.0 0.0", pads.takeRumble());
        gamepads.setFocused(false);
        pads.takeRumble();
        device.rumble(0.5, 1.0, 0.25);
        assertNull(pads.takeRumble());
        device.detach();
        assertEquals("0 0.0 0.0 0.0", pads.takeRumble());
    }

    /**
     * A slot that does not exist is refused.
     */
    @Test
    void testInvalidSlot()
    {
        assertThrows(IllegalArgumentException.class, () -> gamepads.getDevice(-1));
        assertThrows(IllegalArgumentException.class, () -> gamepads.getDevice(WebGamepads.SLOTS));
    }
}
