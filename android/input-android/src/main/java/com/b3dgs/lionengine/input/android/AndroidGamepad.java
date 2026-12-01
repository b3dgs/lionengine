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

import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;

/**
 * Device of one gamepad slot, given to the game: the events of the slot without their posting methods (REQ-IN-005,
 * ADR-0099, ADR-0121).
 */
final class AndroidGamepad implements InputDevice
{
    /** Events of the slot. */
    private final DeviceEvents events;

    /**
     * Creates the device of a slot.
     *
     * @param events The events of the slot.
     */
    AndroidGamepad(DeviceEvents events)
    {
        this.events = events;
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
}
