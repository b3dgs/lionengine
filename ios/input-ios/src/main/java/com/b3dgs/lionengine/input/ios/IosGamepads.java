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
package com.b3dgs.lionengine.input.ios;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.input.AdapterDevice;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;

/**
 * Gamepad slots (REQ-IN-005, ADR-0099, ADR-0543): a gamepad connected takes the lowest free slot and keeps it until it
 * leaves; one that finds no free slot is ignored. {@link #poll()} posts the state of each gamepad before each iteration
 * of the loop. Plain Java, main thread, no allocation in the poll.
 */
final class IosGamepads
{
    /** Number of slots: one device index each, after the one of the keys and touches. */
    static final int SLOTS = InputState.DEVICES - 1;

    /**
     * Device of a slot, over its events. It has no motor.
     */
    private static final class Slot extends AdapterDevice
    {
        /**
         * Creates the device.
         *
         * @param events The events of the slot.
         */
        Slot(DeviceEvents events)
        {
            super(events);
        }
    }

    /** Events of each slot. */
    private final DeviceEvents[] events = new DeviceEvents[SLOTS];
    /** Device of each slot. */
    private final AdapterDevice[] devices = new AdapterDevice[SLOTS];
    /** Identity of the gamepad of each slot, {@code null} when free. */
    private final Object[] owners = new Object[SLOTS];
    /** Gamepad of each slot, {@code null} when free. */
    private final Pad[] pads = new Pad[SLOTS];

    /**
     * Creates the slots, all free.
     *
     * @param inbox The inbox of the loop.
     */
    IosGamepads(Inbox inbox)
    {
        super();
        for (int slot = 0; slot < SLOTS; slot++)
        {
            events[slot] = new DeviceEvents(inbox, slot + 1, false);
            devices[slot] = new Slot(events[slot]);
        }
    }

    /**
     * Returns the device of a slot.
     *
     * @param slot The slot.
     * @return The device.
     * @throws IllegalArgumentException If the slot does not exist.
     */
    InputDevice getDevice(int slot)
    {
        if (slot < 0 || slot >= SLOTS)
        {
            throw new IllegalArgumentException("Gamepad slot out of [0, " + SLOTS + "): " + slot);
        }
        return devices[slot];
    }

    /**
     * Gives a gamepad the lowest free slot, unless it has one or none is free.
     *
     * @param owner The identity of the gamepad.
     * @param pad Its state.
     */
    void connect(Object owner, Pad pad)
    {
        if (slotOf(owner) < 0)
        {
            final int slot = slotOf(null);
            if (slot >= 0)
            {
                owners[slot] = owner;
                pads[slot] = pad;
                events[slot].connect();
            }
        }
    }

    /**
     * Frees the slot of a gamepad, if it has one.
     *
     * @param owner The identity of the gamepad.
     */
    void disconnect(Object owner)
    {
        final int slot = slotOf(owner);
        if (slot >= 0)
        {
            owners[slot] = null;
            pads[slot] = null;
            events[slot].disconnect();
        }
    }

    /**
     * Posts the state of each gamepad; what did not change is not posted.
     */
    void poll()
    {
        for (int slot = 0; slot < SLOTS; slot++)
        {
            if (pads[slot] != null)
            {
                poll(pads[slot], events[slot]);
            }
        }
    }

    /**
     * Releases everything the gamepads hold, when the application loses the focus.
     */
    void releaseAll()
    {
        for (int slot = 0; slot < SLOTS; slot++)
        {
            if (pads[slot] != null)
            {
                events[slot].releaseAll();
            }
        }
    }

    /**
     * Returns the number of events dropped by the slots.
     *
     * @return The number of dropped events.
     */
    long getDroppedCount()
    {
        long dropped = 0L;
        for (final DeviceEvents slot : events)
        {
            dropped += slot.getDroppedCount();
        }
        return dropped;
    }

    /**
     * Posts the state of a gamepad.
     *
     * @param pad The gamepad.
     * @param target The events of its slot.
     */
    private static void poll(Pad pad, DeviceEvents target)
    {
        for (int code = GamepadButton.A; code <= GamepadButton.BACK; code++)
        {
            if (pad.isPressed(code))
            {
                target.press(code);
            }
            else
            {
                target.release(code);
            }
        }
        for (int code = GamepadAxis.LEFT_X; code <= GamepadAxis.RIGHT_TRIGGER; code++)
        {
            target.axis(code, pad.getAxis(code));
        }
    }

    /**
     * Returns the slot of a gamepad.
     *
     * @param owner The identity of the gamepad, {@code null} for the lowest free slot.
     * @return The slot, negative if none.
     */
    private int slotOf(Object owner)
    {
        int found = -1;
        for (int slot = 0; slot < SLOTS && found < 0; slot++)
        {
            if (owner == null ? owners[slot] == null : owner.equals(owners[slot]))
            {
                found = slot;
            }
        }
        return found;
    }
}
