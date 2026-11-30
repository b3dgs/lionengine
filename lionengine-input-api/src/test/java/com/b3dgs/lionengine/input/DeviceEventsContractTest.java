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

import com.b3dgs.lionengine.Inbox;

/**
 * Binds the {@link InputDeviceContract} to {@link DeviceEvents}: the platform events are its own presses and releases
 * (REQ-IN-002, REQ-IN-003, ADR-0045, ADR-0097).
 */
final class DeviceEventsContractTest extends InputDeviceContract
{
    @Override
    protected InputDevice createDevice(Inbox inbox)
    {
        return new DeviceEvents(inbox, DeviceEvents.DEFAULT_CAPACITY);
    }

    @Override
    protected void press(InputDevice device, int code)
    {
        ((DeviceEvents) device).press(code);
    }

    @Override
    protected void release(InputDevice device, int code)
    {
        ((DeviceEvents) device).release(code);
    }

    @Override
    protected int[] getCodes()
    {
        return new int[]
        {
            Key.SPACE, PointerButton.LEFT
        };
    }
}
