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
package com.b3dgs.lionengine.input.glfw;

import java.util.IdentityHashMap;
import java.util.Map;

import org.lwjgl.glfw.GLFW;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputDeviceContract;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.platform.lwjgl.LwjglInputListener;

/**
 * Binds the {@link InputDeviceContract} to {@link GlfwInput} over a fake of the input listener hook of the LWJGL
 * platform, without natives nor display: the platform events are the calls GLFW makes through the hook, on a platform
 * whose 320 by 240 frame is presented at the scale 1 on a surface of the same size (REQ-IN-002, REQ-IN-003,
 * REQ-IN-004, REQ-IN-005, ADR-0045, ADR-0097, ADR-0098, ADR-0099, ADR-0129). It has no axis and no hot-plug.
 */
final class GlfwInputContractTest extends InputDeviceContract
{
    /** Listener of each device created. */
    private final Map<InputDevice, LwjglInputListener> listeners = new IdentityHashMap<>();

    @Override
    protected InputDevice createDevice(Inbox inbox)
    {
        final GlfwInputFixtures.Hook hook = new GlfwInputFixtures.Hook();
        final GlfwInput input = new GlfwInput(GlfwInputFixtures.platform(), inbox, hook, GlfwInputFixtures.NAMES);
        listeners.put(input, hook.getListener());
        return input;
    }

    /**
     * Returns the listener of a device.
     *
     * @param device The device.
     * @return The listener the device added to the platform.
     */
    private LwjglInputListener listener(InputDevice device)
    {
        return listeners.get(device);
    }

    @Override
    protected void press(InputDevice device, int code)
    {
        if (code == Key.SPACE)
        {
            listener(device).onKey(GLFW.GLFW_KEY_SPACE, true);
        }
        else
        {
            listener(device).onMouseButton(GLFW.GLFW_MOUSE_BUTTON_LEFT, true);
        }
    }

    @Override
    protected void release(InputDevice device, int code)
    {
        if (code == Key.SPACE)
        {
            listener(device).onKey(GLFW.GLFW_KEY_SPACE, false);
        }
        else
        {
            listener(device).onMouseButton(GLFW.GLFW_MOUSE_BUTTON_LEFT, false);
        }
    }

    @Override
    protected int[] getCodes()
    {
        return new int[]
        {
            Key.SPACE, PointerButton.LEFT
        };
    }

    @Override
    protected void focusLost(InputDevice device)
    {
        listener(device).onFocusChanged(false);
    }

    @Override
    protected boolean hasPointer()
    {
        return true;
    }

    @Override
    protected void move(InputDevice device, double deviceX, double deviceY)
    {
        listener(device).onCursorMoved(deviceX, deviceY);
    }

    @Override
    protected void exit(InputDevice device)
    {
        listener(device).onCursorExited();
    }

    @Override
    protected double[][] getPointerSamples()
    {
        return new double[][]
        {
            {
                10.0, 20.0, 10.0, 20.0, 1.0
            },
            {
                0.0, 0.0, 0.0, 0.0, 1.0
            },
            {
                319.5, 239.5, 319.5, 239.5, 1.0
            },
            {
                320.0, 100.0, 320.0, 100.0, 0.0
            },
            {
                -5.25, 7.0, -5.25, 7.0, 0.0
            }
        };
    }
}
