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

import com.b3dgs.lionengine.InboxSpy;

/**
 * Tests the rumble of {@link FakeDevice} and the default rumble methods of {@link InputDevice} (REQ-IN-007,
 * ADR-0202).
 */
final class FakeDeviceRumbleTest
{
    /** Device index of the slot of the tests. */
    private static final int SLOT = 3;

    /**
     * Creates the state of the tests, without binding.
     *
     * @return The state.
     */
    private static InputState state()
    {
        return new InputState(new BindingsBuilder().build());
    }

    /**
     * Checks the rumble recorded by a device.
     *
     * @param device The device.
     * @param low The expected heavy motor.
     * @param high The expected light motor.
     * @param seconds The expected duration.
     */
    private static void assertRumble(FakeDevice device, double low, double high, double seconds)
    {
        assertEquals(low, device.getRumbleLow());
        assertEquals(high, device.getRumbleHigh());
        assertEquals(seconds, device.getRumbleSeconds());
    }

    /**
     * A device without motor cannot rumble and records nothing; the default methods check the arguments.
     */
    @Test
    void testNoMotor()
    {
        final FakeDevice device = new FakeDevice(new InboxSpy(), state());

        assertFalse(device.canRumble());
        device.rumble(1.0, 1.0, 1.0);
        assertRumble(device, 0.0, 0.0, 0.0);
        assertEquals(0, device.getRumbleCount());
        assertThrows(IllegalArgumentException.class, () -> device.rumble(2.0, 0.0, 1.0));
    }

    /**
     * The default methods of a device without motor.
     */
    @Test
    void testDefaults()
    {
        final InputDevice device = new DeviceEvents(new InboxSpy(), 4, DeviceEvents.IDENTITY, 0, true);

        assertFalse(device.canRumble());
        device.rumble(0.5, 0.5, 0.5);
        device.stopRumble();
        assertThrows(IllegalArgumentException.class, () -> device.rumble(0.5, -0.5, 0.5));
        assertThrows(IllegalArgumentException.class, () -> device.rumble(0.5, 0.5, 11.0));
        assertEquals(10.0, InputDevice.MAX_RUMBLE_SECONDS);
    }

    /**
     * With motors, the device records each rumble, a new one replacing the last, until a stop.
     */
    @Test
    void testRumble()
    {
        final FakeDevice device = new FakeDevice(new InboxSpy(), state());
        device.setMotors(true);

        assertTrue(device.canRumble());
        device.rumble(0.25, 0.75, 0.5);
        assertRumble(device, 0.25, 0.75, 0.5);
        device.rumble(1.0, 0.0, 2.0);
        assertRumble(device, 1.0, 0.0, 2.0);
        assertEquals(2, device.getRumbleCount());
        device.rumble(0.0, 0.0, 2.0);
        assertRumble(device, 0.0, 0.0, 0.0);
        assertEquals(2, device.getRumbleCount());
        device.rumble(0.5, 0.5, 1.0);
        device.stopRumble();
        assertRumble(device, 0.0, 0.0, 0.0);
        device.rumble(0.5, 0.5, 1.0);
        device.setMotors(false);
        assertRumble(device, 0.0, 0.0, 0.0);
        assertFalse(device.canRumble());
    }

    /**
     * Focus loss, detachment and disconnection stop the rumble; a disconnected device cannot rumble.
     */
    @Test
    void testStops()
    {
        final InboxSpy inbox = new InboxSpy();
        final InputState state = state();
        final FakeDevice device = new FakeDevice(inbox, state, SLOT, true);
        device.setMotors(true);

        device.rumble(0.5, 0.5, 1.0);
        device.focusLost();
        assertRumble(device, 0.0, 0.0, 0.0);

        device.rumble(0.5, 0.5, 1.0);
        device.detach();
        assertRumble(device, 0.0, 0.0, 0.0);
        device.attach(state);

        device.rumble(0.5, 0.5, 1.0);
        device.disconnect();
        assertRumble(device, 0.0, 0.0, 0.0);
        inbox.deliverAll();
        assertFalse(device.canRumble());
        device.rumble(0.5, 0.5, 1.0);
        assertRumble(device, 0.0, 0.0, 0.0);
    }
}
