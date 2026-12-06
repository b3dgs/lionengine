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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;

/**
 * Tests the rumble of the gamepad slots and of the vibrator of the phone on fake motors: the motors of a gamepad taken
 * at its connection, the requests, the stops on focus loss, detachment and disconnection (REQ-IN-007, ADR-0202).
 */
final class AndroidRumbleTest
{
    /** Android device id of the gamepad with motors. */
    private static final int MOTORS = 101;
    /** Android device id of the gamepad without motors. */
    private static final int MOTORLESS = 102;

    /** Motors of the gamepad with motors. */
    private final FakeMotors pad = new FakeMotors();
    /** Vibrator of the phone. */
    private final FakeMotors phone = new FakeMotors();
    /** Inbox of the tests. */
    private final InboxSpy inbox = new InboxSpy();
    /** Gamepads under test. */
    private final AndroidGamepads gamepads = new AndroidGamepads(inbox, AndroidFixtures.conversion(), new MotorSource()
    {
        @Override
        public Motors getGamepad(int id)
        {
            return id == MOTORS ? pad : Motors.NONE;
        }

        @Override
        public Motors getPhone()
        {
            return phone;
        }
    });
    /** Routing under test. */
    private final AndroidRouter router = new AndroidRouter(new DeviceEvents(inbox, DeviceEvents.DEFAULT_CAPACITY),
                                                           gamepads,
                                                           phone);

    /**
     * Checks the motors of the gamepad.
     *
     * @param low The expected heavy intensity.
     * @param high The expected light intensity.
     * @param millis The expected duration.
     */
    private void assertPad(double low, double high, long millis)
    {
        assertEquals(low, pad.getLow());
        assertEquals(high, pad.getHigh());
        assertEquals(millis, pad.getMillis());
    }

    /**
     * Connects a gamepad and delivers its connection.
     *
     * @param id The Android device id.
     * @return The device of its slot.
     */
    private InputDevice plug(int id)
    {
        final int slot = gamepads.connect(id);
        final InputDevice device = gamepads.getDevice(slot);
        device.attach(AndroidFixtures.state());
        inbox.deliverAll();
        return device;
    }

    /**
     * A slot rumbles the motors of its gamepad; a new request replaces the last; both intensities at {@code 0} and a
     * stop stop it; the arguments are checked.
     */
    @Test
    void testRumble()
    {
        final InputDevice device = plug(MOTORS);

        assertTrue(device.canRumble());
        device.rumble(0.5, 0.25, 0.3);
        assertPad(0.5, 0.25, 300L);
        device.rumble(1.0, 0.0, 0.000_1);
        assertPad(1.0, 0.0, 1L);
        device.rumble(0.0, 0.0, 1.0);
        assertPad(0.0, 0.0, 0L);
        device.rumble(0.5, 0.5, InputDevice.MAX_RUMBLE_SECONDS);
        assertPad(0.5, 0.5, 10_000L);
        device.stopRumble();
        assertPad(0.0, 0.0, 0L);
        assertThrows(IllegalArgumentException.class, () -> device.rumble(0.5, 0.5, 0.0));
    }

    /**
     * A disconnected slot, or one whose gamepad has no motors, cannot rumble; a disconnection stops the rumble.
     */
    @Test
    void testConnection()
    {
        final InputDevice free = gamepads.getDevice(0);
        assertFalse(free.canRumble());
        free.rumble(1.0, 1.0, 1.0);
        assertPad(0.0, 0.0, 0L);

        final InputDevice device = plug(MOTORS);
        assertSame(free, device);
        final InputDevice other = plug(MOTORLESS);
        assertTrue(other.isConnected());
        assertFalse(other.canRumble());
        other.rumble(1.0, 1.0, 1.0);
        other.stopRumble();

        device.rumble(1.0, 1.0, 1.0);
        gamepads.disconnect(MOTORS);
        assertPad(0.0, 0.0, 0L);
        inbox.deliverAll();
        assertFalse(device.canRumble());
    }

    /**
     * A focus loss stops the gamepads and the phone and ignores the requests until the focus comes back; a detachment
     * stops the rumble of its slot.
     */
    @Test
    void testFocusAndDetach()
    {
        final InputDevice device = plug(MOTORS);
        device.rumble(1.0, 1.0, 1.0);
        AndroidGamepads.start(router.getPhone(), 0.5, 0.0, 1.0);
        assertEquals(1000L, phone.getMillis());

        router.focusLost();
        assertPad(0.0, 0.0, 0L);
        assertEquals(0L, phone.getMillis());
        assertFalse(gamepads.isFocused());
        device.rumble(1.0, 1.0, 1.0);
        assertPad(0.0, 0.0, 0L);

        router.focusGained();
        assertTrue(gamepads.isFocused());
        device.rumble(1.0, 1.0, 1.0);
        assertPad(1.0, 1.0, 1000L);
        device.detach();
        assertPad(0.0, 0.0, 0L);
    }

    /**
     * Motors without vibrator are never started; the routing without a phone has none.
     */
    @Test
    void testNoMotors()
    {
        final FakeMotors stopped = new FakeMotors();
        AndroidGamepads.start(Motors.NONE, 1.0, 1.0, 1.0);
        AndroidGamepads.start(stopped, 0.0, 0.0, 1.0);
        assertEquals(1, stopped.getStops());
        assertFalse(Motors.NONE.isAvailable());
        assertFalse(MotorSource.NONE.getGamepad(MOTORS).isAvailable());
        assertFalse(MotorSource.NONE.getPhone().isAvailable());
        final AndroidGamepads plain = new AndroidGamepads(inbox, AndroidFixtures.conversion());
        assertSame(Motors.NONE, new AndroidRouter(new DeviceEvents(inbox, 1), plain).getPhone());
        Motors.NONE.start(1.0, 1.0, 1L);
        Motors.NONE.stop();
        assertEquals(InputState.DEVICES - 1, AndroidGamepads.SLOTS);
    }
}
