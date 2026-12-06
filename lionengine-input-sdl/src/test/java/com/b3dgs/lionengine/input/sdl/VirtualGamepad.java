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

import org.lwjgl.sdl.SDLError;
import org.lwjgl.sdl.SDLGamepad;
import org.lwjgl.sdl.SDLJoystick;
import org.lwjgl.sdl.SDL_VirtualJoystickDesc;
import org.lwjgl.sdl.SDL_VirtualJoystickDescRumbleCallback;
import org.lwjgl.system.MemoryStack;

import com.b3dgs.lionengine.input.GamepadAxis;

/**
 * A gamepad without hardware, for the tests of games and of the engine: an SDL virtual joystick of the gamepad type
 * with every standard button and axis, which SDL reports as a gamepad plugged in (ADR-0121).
 *
 * <p>
 * Created while an {@link SdlGamepads} is open (SDL initialized), it is plugged in at once; {@link #close()} unplugs it.
 * Buttons and axes take engine codes. SDL reads the state of a virtual gamepad when it updates its gamepads, every
 * millisecond or so: a change undone before that is not seen, so a test waits for each change to reach the game before
 * the next one. Any thread.
 * </p>
 *
 * <p>
 * It has rumble motors: the intensities SDL gives them last, {@code 0} when stopped, are read with {@link #getLow()}
 * and {@link #getHigh()} (REQ-IN-007, ADR-0202).
 * </p>
 *
 * @since 11.0.0
 */
public final class VirtualGamepad implements AutoCloseable
{
    /** Number of steps of the full range of an SDL joystick axis. */
    private static final double RANGE = (double) Short.MAX_VALUE - Short.MIN_VALUE;

    /**
     * Returns the SDL button of an engine button code.
     *
     * @param code The engine button code.
     * @return The SDL button number.
     * @throws IllegalArgumentException If the code is not a mapped gamepad button.
     */
    private static int toButton(int code)
    {
        for (int i = 0; i < SDLGamepad.SDL_GAMEPAD_BUTTON_COUNT; i++)
        {
            if (SdlCodes.getButton(i) == code)
            {
                return i;
            }
        }
        throw new IllegalArgumentException("Not a gamepad button: " + code);
    }

    /**
     * Returns the SDL axis of an engine axis code.
     *
     * @param code The engine axis code.
     * @return The SDL axis number.
     * @throws IllegalArgumentException If the code is not a gamepad axis.
     */
    private static int toAxis(int code)
    {
        for (int i = 0; i < SDLGamepad.SDL_GAMEPAD_AXIS_COUNT; i++)
        {
            if (SdlCodes.getAxis(i) == code)
            {
                return i;
            }
        }
        throw new IllegalArgumentException("Not a gamepad axis: " + code);
    }

    /** SDL instance id. */
    private final int id;
    /** Joystick handle, to set its state. */
    private final long joystick;
    /** Rumble callback called by SDL, freed at the close. */
    private final SDL_VirtualJoystickDescRumbleCallback rumble;
    /** Intensity of the heavy motor, as SDL gave it last. */
    private volatile int low;
    /** Intensity of the light motor, as SDL gave it last. */
    private volatile int high;

    /**
     * Plugs in a virtual gamepad.
     *
     * @param name The name SDL reports.
     * @throws IllegalStateException If SDL refused it, for example when its gamepads are not initialized.
     */
    public VirtualGamepad(String name)
    {
        try (MemoryStack stack = MemoryStack.stackPush())
        {
            final SDL_VirtualJoystickDesc desc = SDL_VirtualJoystickDesc.calloc(stack);
            desc.version(SDL_VirtualJoystickDesc.SIZEOF)
                .type((short) SDLJoystick.SDL_JOYSTICK_TYPE_GAMEPAD)
                .naxes((short) SDLGamepad.SDL_GAMEPAD_AXIS_COUNT)
                .nbuttons((short) SDLGamepad.SDL_GAMEPAD_BUTTON_COUNT)
                .axis_mask((1 << SDLGamepad.SDL_GAMEPAD_AXIS_COUNT) - 1)
                .button_mask((1 << SDLGamepad.SDL_GAMEPAD_BUTTON_COUNT) - 1)
                .name(stack.UTF8(name));
            rumble = SDL_VirtualJoystickDescRumbleCallback.create(this::rumble);
            desc.Rumble(rumble);
            id = SDLJoystick.SDL_AttachVirtualJoystick(desc);
        }
        if (id == 0)
        {
            rumble.free();
            throw new IllegalStateException("Virtual gamepad refused: " + SDLError.SDL_GetError());
        }
        joystick = SDLJoystick.SDL_OpenJoystick(id);
    }

    /**
     * Takes the intensities SDL gives the motors.
     *
     * @param userdata Unused.
     * @param low The intensity of the heavy motor, as an unsigned 16-bit value.
     * @param high The intensity of the light motor, as an unsigned 16-bit value.
     * @return {@code true}: the rumble is taken.
     */
    private boolean rumble(long userdata, short low, short high)
    {
        this.low = Short.toUnsignedInt(low);
        this.high = Short.toUnsignedInt(high);
        return true;
    }

    /**
     * Returns the intensity of the heavy low-frequency motor, as SDL gave it last.
     *
     * @return The intensity, in {@code [0, 65535]}, {@code 0} when stopped.
     */
    public int getLow()
    {
        return low;
    }

    /**
     * Returns the intensity of the light high-frequency motor, as SDL gave it last.
     *
     * @return The intensity, in {@code [0, 65535]}, {@code 0} when stopped.
     */
    public int getHigh()
    {
        return high;
    }

    /**
     * Returns the SDL instance id of the gamepad.
     *
     * @return The id.
     */
    public int getId()
    {
        return id;
    }

    /**
     * Presses a button.
     *
     * @param code The engine button code, such as {@code GamepadButton.A}.
     */
    public void press(int code)
    {
        SDLJoystick.SDL_SetJoystickVirtualButton(joystick, toButton(code), true);
    }

    /**
     * Releases a button.
     *
     * @param code The engine button code, such as {@code GamepadButton.A}.
     */
    public void release(int code)
    {
        SDLJoystick.SDL_SetJoystickVirtualButton(joystick, toButton(code), false);
    }

    /**
     * Moves an axis.
     *
     * @param code The engine axis code, such as {@link GamepadAxis#LEFT_X}.
     * @param value The value, in {@code [-1, 1]} for a stick, {@code [0, 1]} for a trigger.
     */
    public void axis(int code, double value)
    {
        final double raw;
        if (code == GamepadAxis.LEFT_TRIGGER || code == GamepadAxis.RIGHT_TRIGGER)
        {
            raw = Short.MIN_VALUE + value * RANGE;
        }
        else
        {
            raw = value * (value < 0.0 ? -(double) Short.MIN_VALUE : Short.MAX_VALUE);
        }
        SDLJoystick.SDL_SetJoystickVirtualAxis(joystick, toAxis(code), (short) Math.round(raw));
    }

    /**
     * Unplugs the gamepad.
     */
    @Override
    public void close()
    {
        SDLJoystick.SDL_CloseJoystick(joystick);
        SDLJoystick.SDL_DetachVirtualJoystick(id);
        rumble.free();
    }
}
