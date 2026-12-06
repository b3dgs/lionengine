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

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReferenceArray;

import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;

/**
 * Device of one gamepad slot, given to the game: the events of the slot without their posting methods, and the motors
 * of its gamepad (REQ-IN-005, REQ-IN-007, ADR-0099, ADR-0122, ADR-0202).
 */
final class AndroidGamepad implements InputDevice
{
    /** Events of the slot. */
    private final DeviceEvents events;
    /** Motors of the gamepad of each slot. */
    private final AtomicReferenceArray<Motors> motors;
    /** Slot of this device. */
    private final int slot;
    /** Whether the window has the input focus. */
    private final AtomicBoolean focused;

    /**
     * Creates the device of a slot.
     *
     * @param events The events of the slot.
     * @param motors The motors of the gamepad of each slot, shared by the slots.
     * @param slot The slot of this device.
     * @param focused Whether the window has the input focus, shared by the slots.
     */
    AndroidGamepad(DeviceEvents events, AtomicReferenceArray<Motors> motors, int slot, AtomicBoolean focused)
    {
        this.events = events;
        this.motors = motors;
        this.slot = slot;
        this.focused = focused;
    }

    @Override
    public void attach(InputState state)
    {
        events.attach(state);
    }

    @Override
    public void detach()
    {
        events.detach();
        motors.get(slot).stop();
    }

    @Override
    public boolean isAttached()
    {
        return events.isAttached();
    }

    @Override
    public boolean isAttachedTo(InputState state)
    {
        return events.isAttachedTo(state);
    }

    @Override
    public int getIndex()
    {
        return events.getIndex();
    }

    @Override
    public boolean isConnected()
    {
        return events.isConnected();
    }

    @Override
    public boolean canRumble()
    {
        return events.isConnected() && motors.get(slot).isAvailable();
    }

    @Override
    public void rumble(double low, double high, double seconds)
    {
        InputDevice.super.rumble(low, high, seconds);
        if (events.isConnected() && focused.get())
        {
            AndroidGamepads.start(motors.get(slot), low, high, seconds);
        }
    }

    @Override
    public void stopRumble()
    {
        motors.get(slot).stop();
    }
}
