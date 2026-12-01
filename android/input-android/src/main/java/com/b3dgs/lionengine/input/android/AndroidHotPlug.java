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

import android.hardware.input.InputManager;
import android.view.InputDevice;
import android.view.View;

/**
 * Hot-plug of the gamepads: follows the input devices of the system through {@link InputManager.InputDeviceListener}
 * (API 16) while the surface is attached to its window, and connects or disconnects their gamepad slots (REQ-IN-005,
 * ADR-0099, ADR-0122).
 *
 * <p>
 * A device is a gamepad when it is not virtual and its sources have the gamepad or the joystick class. When the surface
 * is attached to its window, the listener is registered on the main thread and the gamepads already plugged are
 * connected; when it is detached, which happens when the activity is destroyed, the listener is unregistered, so the
 * input manager keeps no reference to the activity. Main thread.
 * </p>
 */
final class AndroidHotPlug implements InputManager.InputDeviceListener, View.OnAttachStateChangeListener
{
    /** Input manager of the system. */
    private final InputManager manager;
    /** Gamepad slots. */
    private final AndroidGamepads gamepads;
    /** Whether the listener is registered. */
    private boolean registered;

    /**
     * Creates the hot-plug.
     *
     * @param manager The input manager of the system.
     * @param gamepads The gamepad slots.
     */
    AndroidHotPlug(InputManager manager, AndroidGamepads gamepads)
    {
        this.manager = manager;
        this.gamepads = gamepads;
    }

    /**
     * Tells whether a device is a gamepad.
     *
     * @param device The device, {@code null} if it is gone.
     * @return {@code true} if it is a gamepad.
     */
    private static boolean isGamepad(InputDevice device)
    {
        boolean gamepad = false;
        if (device != null && !device.isVirtual())
        {
            final int sources = device.getSources();
            gamepad = AndroidListener.isFrom(sources, InputDevice.SOURCE_GAMEPAD)
                      || AndroidListener.isFrom(sources, InputDevice.SOURCE_JOYSTICK);
        }
        return gamepad;
    }

    /**
     * Registers the listener and connects the gamepads already plugged; nothing when already registered.
     */
    void register()
    {
        if (!registered)
        {
            registered = true;
            manager.registerInputDeviceListener(this, null);
            for (final int id : manager.getInputDeviceIds())
            {
                onInputDeviceAdded(id);
            }
        }
    }

    @Override
    public void onViewAttachedToWindow(View view)
    {
        register();
    }

    @Override
    public void onViewDetachedFromWindow(View view)
    {
        if (registered)
        {
            registered = false;
            manager.unregisterInputDeviceListener(this);
        }
    }

    @Override
    public void onInputDeviceAdded(int id)
    {
        if (isGamepad(manager.getInputDevice(id)))
        {
            gamepads.connect(id);
        }
    }

    @Override
    public void onInputDeviceRemoved(int id)
    {
        gamepads.disconnect(id);
    }

    @Override
    public void onInputDeviceChanged(int id)
    {
        if (isGamepad(manager.getInputDevice(id)))
        {
            gamepads.connect(id);
        }
        else
        {
            gamepads.disconnect(id);
        }
    }
}
