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
import com.b3dgs.lionengine.input.InputDeviceContract;
import com.b3dgs.lionengine.input.Key;

/**
 * Binds the {@link InputDeviceContract} to the keys and the mouse of the web input on the JVM: the platform events are
 * those the page gives to the routing, on the presentation of {@link WebFixtures} (REQ-IN-002, REQ-IN-003, REQ-IN-004,
 * REQ-IN-005, ADR-0545).
 */
final class WebRouterContractTest extends InputDeviceContract
{
    /** Routing of each device. */
    private final Map<InputDevice, WebRouter> routers = new ConcurrentHashMap<>();

    /**
     * Returns the name in the browser of an engine code of {@link #getCodes()}.
     *
     * @param code The engine code.
     * @return The name.
     */
    private static String name(int code)
    {
        return code == Key.SPACE ? "Space" : "Escape";
    }

    @Override
    protected InputDevice createDevice(Inbox inbox)
    {
        final DeviceEvents events = new DeviceEvents(inbox, WebFixtures.conversion());
        routers.put(events, new WebRouter(events, new WebGamepads(inbox, new FakePads()), new KeyLabels()));
        return events;
    }

    @Override
    protected void press(InputDevice device, int code)
    {
        routers.get(device).onKey(name(code), true, "");
    }

    @Override
    protected void release(InputDevice device, int code)
    {
        routers.get(device).onKey(name(code), false, "");
    }

    @Override
    protected int[] getCodes()
    {
        return new int[]
        {
            Key.SPACE, Key.ESCAPE
        };
    }

    @Override
    protected void focusLost(InputDevice device)
    {
        routers.get(device).onFocusChanged(false);
    }

    @Override
    protected boolean hasPointer()
    {
        return true;
    }

    @Override
    protected void move(InputDevice device, double deviceX, double deviceY)
    {
        routers.get(device).onMouse(deviceX, deviceY, 0);
    }

    @Override
    protected void exit(InputDevice device)
    {
        routers.get(device).onMouseLeave();
    }

    @Override
    protected double[][] getPointerSamples()
    {
        return new double[][]
        {
            {
                60.0, 40.0, 10.0, 20.0, 1.0
            },
            {
                40.0, 0.0, 0.0, 0.0, 1.0
            },
            {
                679.0, 479.0, 319.5, 239.5, 1.0
            },
            {
                20.0, 100.0, -10.0, 50.0, 0.0
            },
            {
                700.0, 10.0, 330.0, 5.0, 0.0
            }
        };
    }
}
