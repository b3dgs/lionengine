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
package com.b3dgs.lionengine.showcase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.FakeDevice;
import com.b3dgs.lionengine.input.InputState;

/**
 * Tests {@link Rumbles} (REQ-IN-007, ADR-0202).
 */
final class RumblesTest
{
    /** Inbox of the devices. */
    private final InboxSpy inbox = new InboxSpy();
    /** State of the devices. */
    private final InputState state = new InputState(new BindingsBuilder().build());

    /**
     * Creates a device.
     *
     * @param motors Whether it can rumble.
     * @return The device.
     */
    private FakeDevice device(boolean motors)
    {
        final FakeDevice device = new FakeDevice(inbox, state);
        device.setMotors(motors);
        return device;
    }

    /**
     * Every device that can rumble rumbles; the others are skipped; a device added twice counts once.
     */
    @Test
    void testRumble()
    {
        final Rumbles rumbles = new Rumbles();
        final FakeDevice phone = device(true);
        final FakeDevice keyboard = device(false);
        rumbles.add(phone);
        rumbles.add(keyboard);
        rumbles.add(phone);

        assertEquals(2, rumbles.getCount());
        assertTrue(rumbles.isEnabled());
        rumbles.rumble(0.5, 0.25, 0.2);
        assertEquals(0.5, phone.getRumbleLow());
        assertEquals(0.25, phone.getRumbleHigh());
        assertEquals(0.2, phone.getRumbleSeconds());
        assertEquals(0, keyboard.getRumbleCount());
        rumbles.stop();
        assertEquals(0.0, phone.getRumbleSeconds());
    }

    /**
     * Turned off, the rumble stops and the requests are ignored until it is turned on again.
     */
    @Test
    void testEnabled()
    {
        final Rumbles rumbles = new Rumbles();
        final FakeDevice pad = device(true);
        rumbles.add(pad);
        rumbles.rumble(1.0, 1.0, 1.0);

        rumbles.setEnabled(false);
        assertFalse(rumbles.isEnabled());
        assertEquals(0.0, pad.getRumbleLow());
        rumbles.rumble(1.0, 1.0, 1.0);
        assertEquals(1, pad.getRumbleCount());

        rumbles.setEnabled(true);
        rumbles.rumble(1.0, 1.0, 1.0);
        assertEquals(2, pad.getRumbleCount());
    }

    /**
     * Null and a device beyond the capacity are refused.
     */
    @Test
    void testRefused()
    {
        final Rumbles rumbles = new Rumbles();
        assertThrows(IllegalArgumentException.class, () -> rumbles.add(null));
        for (int i = 0; i < Rumbles.CAPACITY; i++)
        {
            rumbles.add(device(false));
        }
        final FakeDevice extra = device(false);
        assertThrows(IllegalStateException.class, () -> rumbles.add(extra));
    }
}
