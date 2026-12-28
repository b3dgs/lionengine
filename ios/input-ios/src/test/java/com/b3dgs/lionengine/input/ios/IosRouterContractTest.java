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

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputDeviceContract;
import com.b3dgs.lionengine.input.Key;

/**
 * Binds the {@link InputDeviceContract} to the keys and touches of the iOS input on the JVM: the platform events
 * are HID usages and touches given to the routing of the built-in device, whose events {@code IosInput}
 * gives the game, on the presentation of {@link IosFixtures} (REQ-IN-002, REQ-IN-003, REQ-IN-004, REQ-IN-005,
 * ADR-0045, ADR-0097, ADR-0098, ADR-0099, ADR-0543). Pointer {@code 0} is a touch: it moves while a finger is down and
 * leaves when it lifts. It has no axis; the gamepad slots are tested by {@code IosGamepadsTest}, their device being
 * the {@link DeviceEvents} bound to the suite by {@code input-api}.
 */
final class IosRouterContractTest extends InputDeviceContract
{
    /** Identity of the touch. */
    private static final long TOUCH = 0x1_0000_0004L;
    /** Usage of space. */
    private static final int SPACE = 44;
    /** Usage of escape. */
    private static final int ESCAPE = 41;

    /** Routing of each device. */
    private final Map<InputDevice, IosRouter> routers = new ConcurrentHashMap<>();
    /** Last horizontal position of the touch. */
    private double lastX;
    /** Last vertical position of the touch. */
    private double lastY;
    /** Whether the touch of each device is down. */
    private final Map<InputDevice, Boolean> touching = new ConcurrentHashMap<>();

    /**
     * Returns the HID usage of an engine code of {@link #getCodes()}.
     *
     * @param code The engine code.
     * @return The HID usage.
     */
    private static int usage(int code)
    {
        return code == Key.SPACE ? SPACE : ESCAPE;
    }

    @Override
    protected InputDevice createDevice(Inbox inbox)
    {
        final DeviceEvents events = new DeviceEvents(inbox, IosFixtures.conversion());
        routers.put(events, new IosRouter(events, new IosGamepads(inbox)));
        touching.put(events, Boolean.FALSE);
        return events;
    }

    @Override
    protected void press(InputDevice device, int code)
    {
        routers.get(device).onKey(usage(code), true, "");
    }

    @Override
    protected void release(InputDevice device, int code)
    {
        routers.get(device).onKey(usage(code), false, "");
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
        lastX = deviceX;
        lastY = deviceY;
        if (touching.put(device, Boolean.TRUE).booleanValue())
        {
            routers.get(device).onTouchMove(TOUCH, deviceX, deviceY);
        }
        else
        {
            routers.get(device).onTouchDown(TOUCH, deviceX, deviceY);
        }
    }

    @Override
    protected void exit(InputDevice device)
    {
        touching.put(device, Boolean.FALSE);
        routers.get(device).onTouchUp(TOUCH, lastX, lastY);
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
