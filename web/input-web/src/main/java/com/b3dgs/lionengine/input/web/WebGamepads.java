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

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.input.AdapterDevice;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;

/**
 * Gamepad slots (REQ-IN-005, ADR-0099, ADR-0545): the slot of a gamepad is the index the browser gives it, the lowest one
 * free, which it keeps until it leaves. {@link #poll()} posts the state of each gamepad before each iteration of the
 * loop. Plain Java, thread of the page, no allocation in the poll.
 */
final class WebGamepads
{
    /** Number of slots: one device index each, after the one of the keys, the mouse and the touches. */
    static final int SLOTS = InputState.DEVICES - 1;

    /**
     * Device of a slot, over its events.
     */
    private final class Slot extends AdapterDevice
    {
        /** Slot. */
        private final int index;

        /**
         * Creates the device.
         *
         * @param index The slot.
         * @param events The events of the slot.
         */
        Slot(int index, DeviceEvents events)
        {
            super(events);
            this.index = index;
        }

        @Override
        public void detach()
        {
            super.detach();
            stopRumble();
        }

        @Override
        public boolean canRumble()
        {
            return isConnected() && source.canRumble(index);
        }

        @Override
        public void rumble(double low, double high, double seconds)
        {
            super.rumble(low, high, seconds);
            if (focused && canRumble())
            {
                source.rumble(index, low, high, seconds);
            }
        }

        @Override
        public void stopRumble()
        {
            if (connected[index])
            {
                source.rumble(index, 0.0, 0.0, 0.0);
            }
        }
    }

    /** Gamepads of the browser. */
    private final PadSource source;
    /** Events of each slot. */
    private final DeviceEvents[] events = new DeviceEvents[SLOTS];
    /** Device of each slot. */
    private final Slot[] devices = new Slot[SLOTS];
    /** Whether a gamepad has each slot. */
    private final boolean[] connected = new boolean[SLOTS];
    /** Whether the canvas has the focus. */
    private boolean focused = true;

    /**
     * Creates the slots, all free.
     *
     * @param inbox The inbox of the loop.
     * @param source The gamepads of the browser.
     */
    WebGamepads(Inbox inbox, PadSource source)
    {
        super();
        this.source = source;
        for (int slot = 0; slot < SLOTS; slot++)
        {
            events[slot] = new DeviceEvents(inbox, slot + 1, false);
            devices[slot] = new Slot(slot, events[slot]);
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
     * Posts the gamepads that came and left, and the state of each one while the canvas has the focus; what did not
     * change is not posted.
     */
    void poll()
    {
        source.read();
        for (int slot = 0; slot < SLOTS; slot++)
        {
            final boolean present = source.isConnected(slot);
            if (present != connected[slot])
            {
                connected[slot] = present;
                if (present)
                {
                    events[slot].connect();
                }
                else
                {
                    events[slot].disconnect();
                }
            }
            if (present && focused)
            {
                poll(slot);
            }
        }
    }

    /**
     * Follows the focus: everything is released and stopped when it is lost.
     *
     * @param gained {@code true} if gained.
     */
    void setFocused(boolean gained)
    {
        focused = gained;
        for (int slot = 0; slot < SLOTS && !gained; slot++)
        {
            if (connected[slot])
            {
                events[slot].releaseAll();
                devices[slot].stopRumble();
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
     * @param slot The slot.
     */
    private void poll(int slot)
    {
        final DeviceEvents target = events[slot];
        for (int code = GamepadButton.A; code <= GamepadButton.BACK; code++)
        {
            if (source.isPressed(slot, code))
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
            target.axis(code, source.getAxis(slot, code));
        }
    }
}
