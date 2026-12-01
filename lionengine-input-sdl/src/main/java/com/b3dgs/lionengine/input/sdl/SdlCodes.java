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

import java.util.Arrays;

import org.lwjgl.sdl.SDLGamepad;

import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;

/**
 * Maps the buttons and axes of an SDL gamepad to engine codes, and scales the axis values (REQ-IN-002, REQ-IN-004,
 * ADR-0035, ADR-0096, ADR-0098, ADR-0121).
 *
 * <p>
 * Buttons by position: south, east, west and north are {@link GamepadButton#A}, {@link GamepadButton#B},
 * {@link GamepadButton#X} and {@link GamepadButton#Y}; then the shoulders, the stick clicks, the D-pad,
 * {@link GamepadButton#START} and {@link GamepadButton#BACK}. The guide button, the paddles, the touchpad and the other
 * buttons have no engine code: they are dropped. Axes: the sticks in {@code [-1, 1]}, Y down as in SDL, the full SDL
 * range ({@code -32768} to {@code 32767}) scaled to it; the triggers in {@code [0, 1]} ({@code 0} to {@code 32767}).
 * The SDL numbers are the compile-time constants of LWJGL: reading them loads no native library.
 * </p>
 */
final class SdlCodes
{
    /** No engine code: the SDL button or axis is dropped. */
    static final int NONE = -1;

    /** Engine button code of each SDL button number. */
    private static final int[] BUTTONS = new int[SDLGamepad.SDL_GAMEPAD_BUTTON_COUNT];
    /** Engine axis code of each SDL axis number. */
    private static final int[] AXES = new int[SDLGamepad.SDL_GAMEPAD_AXIS_COUNT];
    /** Largest positive raw value. */
    private static final double POSITIVE = Short.MAX_VALUE;
    /** Magnitude of the largest negative raw value. */
    private static final double NEGATIVE = -(double) Short.MIN_VALUE;

    static
    {
        Arrays.fill(BUTTONS, NONE);
        BUTTONS[SDLGamepad.SDL_GAMEPAD_BUTTON_SOUTH] = GamepadButton.A;
        BUTTONS[SDLGamepad.SDL_GAMEPAD_BUTTON_EAST] = GamepadButton.B;
        BUTTONS[SDLGamepad.SDL_GAMEPAD_BUTTON_WEST] = GamepadButton.X;
        BUTTONS[SDLGamepad.SDL_GAMEPAD_BUTTON_NORTH] = GamepadButton.Y;
        BUTTONS[SDLGamepad.SDL_GAMEPAD_BUTTON_LEFT_SHOULDER] = GamepadButton.LEFT_SHOULDER;
        BUTTONS[SDLGamepad.SDL_GAMEPAD_BUTTON_RIGHT_SHOULDER] = GamepadButton.RIGHT_SHOULDER;
        BUTTONS[SDLGamepad.SDL_GAMEPAD_BUTTON_LEFT_STICK] = GamepadButton.LEFT_STICK;
        BUTTONS[SDLGamepad.SDL_GAMEPAD_BUTTON_RIGHT_STICK] = GamepadButton.RIGHT_STICK;
        BUTTONS[SDLGamepad.SDL_GAMEPAD_BUTTON_DPAD_UP] = GamepadButton.DPAD_UP;
        BUTTONS[SDLGamepad.SDL_GAMEPAD_BUTTON_DPAD_DOWN] = GamepadButton.DPAD_DOWN;
        BUTTONS[SDLGamepad.SDL_GAMEPAD_BUTTON_DPAD_LEFT] = GamepadButton.DPAD_LEFT;
        BUTTONS[SDLGamepad.SDL_GAMEPAD_BUTTON_DPAD_RIGHT] = GamepadButton.DPAD_RIGHT;
        BUTTONS[SDLGamepad.SDL_GAMEPAD_BUTTON_START] = GamepadButton.START;
        BUTTONS[SDLGamepad.SDL_GAMEPAD_BUTTON_BACK] = GamepadButton.BACK;
        AXES[SDLGamepad.SDL_GAMEPAD_AXIS_LEFTX] = GamepadAxis.LEFT_X;
        AXES[SDLGamepad.SDL_GAMEPAD_AXIS_LEFTY] = GamepadAxis.LEFT_Y;
        AXES[SDLGamepad.SDL_GAMEPAD_AXIS_RIGHTX] = GamepadAxis.RIGHT_X;
        AXES[SDLGamepad.SDL_GAMEPAD_AXIS_RIGHTY] = GamepadAxis.RIGHT_Y;
        AXES[SDLGamepad.SDL_GAMEPAD_AXIS_LEFT_TRIGGER] = GamepadAxis.LEFT_TRIGGER;
        AXES[SDLGamepad.SDL_GAMEPAD_AXIS_RIGHT_TRIGGER] = GamepadAxis.RIGHT_TRIGGER;
    }

    /**
     * Private constructor.
     */
    private SdlCodes()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the engine code of an SDL button.
     *
     * @param button The SDL button number ({@code SDL_GamepadButton}).
     * @return The engine code, {@link #NONE} if the button has none.
     */
    static int getButton(int button)
    {
        return button >= 0 && button < BUTTONS.length ? BUTTONS[button] : NONE;
    }

    /**
     * Returns the engine code of an SDL axis.
     *
     * @param axis The SDL axis number ({@code SDL_GamepadAxis}).
     * @return The engine axis code, {@link #NONE} if the axis has none.
     */
    static int getAxis(int axis)
    {
        return axis >= 0 && axis < AXES.length ? AXES[axis] : NONE;
    }

    /**
     * Scales a raw SDL axis value to the range of its engine axis: {@code [-1, 1]} for a stick, {@code [0, 1]} for a
     * trigger, a negative trigger value giving {@code 0}.
     *
     * @param axis The engine axis code.
     * @param raw The raw SDL value, in {@code [-32768, 32767]}.
     * @return The scaled value.
     */
    static double scale(int axis, int raw)
    {
        final double value;
        if (axis == GamepadAxis.LEFT_TRIGGER || axis == GamepadAxis.RIGHT_TRIGGER)
        {
            value = Math.max(0, raw) / POSITIVE;
        }
        else
        {
            value = raw / (raw < 0 ? NEGATIVE : POSITIVE);
        }
        return value;
    }
}
