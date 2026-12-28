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

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.WheelDeviceContract;

/**
 * Binds the {@link WheelDeviceContract} to the wheel of the web input on the JVM (REQ-IN-002, ADR-0545).
 */
final class WebRouterWheelTest extends WheelDeviceContract
{
    /** Routing of each device. */
    private final Map<InputDevice, WebRouter> routers = new ConcurrentHashMap<>();

    @Override
    protected InputDevice createDevice(Inbox inbox)
    {
        final DeviceEvents events = new DeviceEvents(inbox, WebFixtures.conversion());
        routers.put(events, new WebRouter(events, new WebGamepads(inbox, new FakePads()), new KeyLabels()));
        return events;
    }

    @Override
    protected void wheel(InputDevice device, double notches)
    {
        routers.get(device).onWheel(notches);
    }
}
