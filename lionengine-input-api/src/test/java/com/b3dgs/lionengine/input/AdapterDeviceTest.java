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
 * Test {@link AdapterDevice}: it answers as the events of its adapter do (REQ-IN-002, ADR-0465).
 */
final class AdapterDeviceTest
{
    /** Action bound to space. */
    private static final Action JUMP = Action.digital(0, "jump");

    /**
     * The device follows its events: index, connection, attachment, drops.
     */
    @Test
    void testDelegation()
    {
        final InboxSpy inbox = new InboxSpy(1);
        final DeviceEvents events = new DeviceEvents(inbox, 3, false);
        final AdapterDevice device = new Device(events);
        final InputState state = new InputState(new BindingsBuilder().bind(JUMP, Key.SPACE).build());

        assertEquals(3, device.getIndex());
        assertFalse(device.isConnected());
        assertFalse(device.isAttached());
        assertFalse(device.canRumble());

        device.attach(state);
        assertTrue(device.isAttached());
        assertTrue(device.isAttachedTo(state));
        assertFalse(device.isAttachedTo(null));
        events.connect();
        events.press(Key.SPACE);
        inbox.deliverAll();
        assertTrue(device.isConnected());
        assertEquals(1L, device.getDroppedCount());

        device.detach();
        assertFalse(events.isAttached());
    }

    /**
     * A device without events is refused.
     */
    @Test
    void testArguments()
    {
        assertThrows(IllegalArgumentException.class, () -> new Device(null));
    }

    /**
     * A device with nothing of its own.
     */
    private static final class Device extends AdapterDevice
    {
        /**
         * Creates the device.
         *
         * @param events The events.
         */
        Device(DeviceEvents events)
        {
            super(events);
        }
    }
}
