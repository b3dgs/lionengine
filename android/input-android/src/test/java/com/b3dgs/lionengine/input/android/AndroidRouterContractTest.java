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

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import android.view.KeyEvent;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputDeviceContract;
import com.b3dgs.lionengine.input.Key;

/**
 * Binds the {@link InputDeviceContract} to the keys and touches of the Android input on the JVM: the platform events
 * are Android key codes and touches given to the routing of the built-in device, whose events {@code AndroidInput}
 * gives the game, on the presentation of {@link AndroidFixtures} (REQ-IN-002, REQ-IN-003, REQ-IN-004, REQ-IN-005,
 * ADR-0045, ADR-0097, ADR-0098, ADR-0099, ADR-0121). Pointer {@code 0} is a touch: it moves while a finger is down and
 * leaves when it lifts. It has no axis; the gamepad slots are tested by {@code AndroidGamepadsTest}, their device being
 * the {@link DeviceEvents} bound to the suite by {@code input-api}.
 */
final class AndroidRouterContractTest extends InputDeviceContract
{
    /** Android pointer id of the touch. */
    private static final int TOUCH = 4;
    /** Android device id of the keyboard. */
    private static final int KEYBOARD = 2;

    /** Routing of each device. */
    private final Map<InputDevice, AndroidRouter> routers = new ConcurrentHashMap<>();
    /** Whether the touch of each device is down. */
    private final Map<InputDevice, Boolean> touching = new ConcurrentHashMap<>();

    /**
     * Returns the Android key code of an engine code of {@link #getCodes()}.
     *
     * @param code The engine code.
     * @return The Android key code.
     */
    private static int keyCode(int code)
    {
        return code == Key.SPACE ? KeyEvent.KEYCODE_SPACE : KeyEvent.KEYCODE_BACK;
    }

    @Override
    protected InputDevice createDevice(Inbox inbox)
    {
        final DeviceEvents events = new DeviceEvents(inbox,
                                                     DeviceEvents.DEFAULT_CAPACITY,
                                                     AndroidFixtures.conversion());
        routers.put(events, new AndroidRouter(events, new AndroidGamepads(inbox, AndroidFixtures.conversion())));
        touching.put(events, Boolean.FALSE);
        return events;
    }

    @Override
    protected void press(InputDevice device, int code)
    {
        routers.get(device).key(keyCode(code), false, KEYBOARD, true, 0);
    }

    @Override
    protected void release(InputDevice device, int code)
    {
        routers.get(device).key(keyCode(code), false, KEYBOARD, false, 0);
    }

    @Override
    protected int[] getCodes()
    {
        return new int[]
        {
            Key.SPACE, Key.BACK
        };
    }

    @Override
    protected void focusLost(InputDevice device)
    {
        routers.get(device).focusLost();
    }

    @Override
    protected boolean hasPointer()
    {
        return true;
    }

    @Override
    protected void move(InputDevice device, double deviceX, double deviceY)
    {
        final AndroidTouches touches = routers.get(device).getTouches();
        if (touching.put(device, Boolean.TRUE).booleanValue())
        {
            touches.move(TOUCH, deviceX, deviceY);
        }
        else
        {
            touches.down(TOUCH, deviceX, deviceY);
        }
    }

    @Override
    protected void exit(InputDevice device)
    {
        touching.put(device, Boolean.FALSE);
        routers.get(device).getTouches().cancel();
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
