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
package com.b3dgs.lionengine.input.sdl;

import java.util.IdentityHashMap;
import java.util.Map;

import org.lwjgl.sdl.SDLGamepad;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputDeviceContract;

/**
 * Binds {@link InputDeviceContract} on a gamepad slot of the SDL adapter, with hot-plug and axes: the SDL events are
 * applied by the slots on the calling thread, as the gamepad thread applies them (REQ-IN-002, REQ-IN-003, REQ-IN-005,
 * ADR-0045, ADR-0099, ADR-0121).
 */
final class SdlGamepadsContractTest extends InputDeviceContract
{
    /** SDL instance id of the gamepad of the tests. */
    private static final int ID = 7;
    /** Raw SDL value of a full axis. */
    private static final double FULL = Short.MAX_VALUE;

    /** Milliseconds per second. */
    private static final double MILLIS = 1000.0;

    /** Slots of each device. */
    private final Map<InputDevice, GamepadSlots> slots = new IdentityHashMap<>();
    /** SDL calls of each device. */
    private final Map<InputDevice, FakeSdl> sdl = new IdentityHashMap<>();

    /**
     * Creates the slots of one device.
     *
     * @param inbox The inbox.
     * @param index The device index.
     * @return The slots.
     */
    private GamepadSlots create(Inbox inbox, int index)
    {
        final FakeSdl backend = new FakeSdl();
        final GamepadSlots created = new GamepadSlots(backend, inbox, 1, index);
        slots.put(created.get(0), created);
        sdl.put(created.get(0), backend);
        return created;
    }

    /**
     * Returns the SDL button of an engine code of {@link #getCodes()}.
     *
     * @param code The engine code.
     * @return The SDL button.
     */
    private static int button(int code)
    {
        return code == GamepadButton.A ? SDLGamepad.SDL_GAMEPAD_BUTTON_SOUTH : SDLGamepad.SDL_GAMEPAD_BUTTON_EAST;
    }

    @Override
    protected InputDevice createDevice(Inbox inbox)
    {
        final GamepadSlots created = create(inbox, 1);
        created.added(ID);
        return created.get(0);
    }

    @Override
    protected void press(InputDevice device, int code)
    {
        slots.get(device).button(ID, button(code), true);
    }

    @Override
    protected void release(InputDevice device, int code)
    {
        slots.get(device).button(ID, button(code), false);
    }

    @Override
    protected int[] getCodes()
    {
        return new int[]
        {
            GamepadButton.A, GamepadButton.B
        };
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The focus is lost, then gained back, as when the player switches to another window and returns.
     * </p>
     */
    @Override
    protected void focusLost(InputDevice device)
    {
        slots.get(device).focusLost();
        slots.get(device).setFocused(true);
    }

    @Override
    protected boolean hasConnection()
    {
        return true;
    }

    @Override
    protected InputDevice createSlot(Inbox inbox, int index)
    {
        return create(inbox, index).get(0);
    }

    @Override
    protected void connect(InputDevice device)
    {
        slots.get(device).added(ID);
    }

    @Override
    protected void disconnect(InputDevice device)
    {
        slots.get(device).removed(ID);
    }

    @Override
    protected boolean hasAxes()
    {
        return true;
    }

    @Override
    protected void axis(InputDevice device, int axis, double value)
    {
        final int sdlAxis = axis == GamepadAxis.RIGHT_TRIGGER
                ? SDLGamepad.SDL_GAMEPAD_AXIS_RIGHT_TRIGGER
                : SDLGamepad.SDL_GAMEPAD_AXIS_LEFTX;
        slots.get(device).axis(ID, sdlAxis, (int) Math.round(value * FULL));
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * SDL reads 16-bit axes: a value is the nearest of {@code 32767} steps.
     * </p>
     */
    @Override
    protected double getAxisTolerance()
    {
        return 1.0 / FULL;
    }

    @Override
    protected boolean hasRumble()
    {
        return true;
    }

    @Override
    protected double[] getMotors(InputDevice device)
    {
        slots.get(device).applyRumble();
        final int[] rumble = sdl.get(device).getRumble(ID);
        return new double[]
        {
            rumble[0] / (double) SdlSlot.FULL, rumble[1] / (double) SdlSlot.FULL, rumble[2] / MILLIS
        };
    }

    /**
     * SDL takes 16-bit intensities.
     */
    @Override
    protected double getRumbleTolerance()
    {
        return 1.0 / SdlSlot.FULL;
    }
}
