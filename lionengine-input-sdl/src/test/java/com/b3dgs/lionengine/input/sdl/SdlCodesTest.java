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

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.lwjgl.sdl.SDLGamepad;

import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;

/**
 * Test {@link SdlCodes}: the button and axis mapping and the axis scaling (REQ-IN-002, REQ-IN-004, ADR-0119).
 */
final class SdlCodesTest
{
    /** Tolerance of a scaled value. */
    private static final double EPSILON = 1E-9;

    /**
     * Buttons by position, the shoulders, stick clicks, D-pad, start and back; the others are dropped.
     *
     * @param button The SDL button number.
     * @param code The expected engine code, {@code -1} if dropped.
     */
    @ParameterizedTest
    @CsvSource(
    {
        SDLGamepad.SDL_GAMEPAD_BUTTON_SOUTH + "," + GamepadButton.A,
        SDLGamepad.SDL_GAMEPAD_BUTTON_EAST + "," + GamepadButton.B,
        SDLGamepad.SDL_GAMEPAD_BUTTON_WEST + "," + GamepadButton.X,
        SDLGamepad.SDL_GAMEPAD_BUTTON_NORTH + "," + GamepadButton.Y,
        SDLGamepad.SDL_GAMEPAD_BUTTON_LEFT_SHOULDER + "," + GamepadButton.LEFT_SHOULDER,
        SDLGamepad.SDL_GAMEPAD_BUTTON_RIGHT_SHOULDER + "," + GamepadButton.RIGHT_SHOULDER,
        SDLGamepad.SDL_GAMEPAD_BUTTON_LEFT_STICK + "," + GamepadButton.LEFT_STICK,
        SDLGamepad.SDL_GAMEPAD_BUTTON_RIGHT_STICK + "," + GamepadButton.RIGHT_STICK,
        SDLGamepad.SDL_GAMEPAD_BUTTON_DPAD_UP + "," + GamepadButton.DPAD_UP,
        SDLGamepad.SDL_GAMEPAD_BUTTON_DPAD_DOWN + "," + GamepadButton.DPAD_DOWN,
        SDLGamepad.SDL_GAMEPAD_BUTTON_DPAD_LEFT + "," + GamepadButton.DPAD_LEFT,
        SDLGamepad.SDL_GAMEPAD_BUTTON_DPAD_RIGHT + "," + GamepadButton.DPAD_RIGHT,
        SDLGamepad.SDL_GAMEPAD_BUTTON_START + "," + GamepadButton.START,
        SDLGamepad.SDL_GAMEPAD_BUTTON_BACK + "," + GamepadButton.BACK,
        SDLGamepad.SDL_GAMEPAD_BUTTON_GUIDE + "," + SdlCodes.NONE,
        SDLGamepad.SDL_GAMEPAD_BUTTON_MISC1 + "," + SdlCodes.NONE,
        SDLGamepad.SDL_GAMEPAD_BUTTON_RIGHT_PADDLE1 + "," + SdlCodes.NONE,
        SDLGamepad.SDL_GAMEPAD_BUTTON_LEFT_PADDLE1 + "," + SdlCodes.NONE,
        SDLGamepad.SDL_GAMEPAD_BUTTON_RIGHT_PADDLE2 + "," + SdlCodes.NONE,
        SDLGamepad.SDL_GAMEPAD_BUTTON_LEFT_PADDLE2 + "," + SdlCodes.NONE,
        SDLGamepad.SDL_GAMEPAD_BUTTON_TOUCHPAD + "," + SdlCodes.NONE,
        SDLGamepad.SDL_GAMEPAD_BUTTON_MISC6 + "," + SdlCodes.NONE,
        SDLGamepad.SDL_GAMEPAD_BUTTON_INVALID + "," + SdlCodes.NONE,
        SDLGamepad.SDL_GAMEPAD_BUTTON_COUNT + "," + SdlCodes.NONE
    })
    void testButton(int button, int code)
    {
        assertEquals(code, SdlCodes.getButton(button));
    }

    /**
     * Sticks and triggers keep their SDL order; an unknown axis is dropped.
     *
     * @param axis The SDL axis number.
     * @param code The expected engine code, {@code -1} if dropped.
     */
    @ParameterizedTest
    @CsvSource(
    {
        SDLGamepad.SDL_GAMEPAD_AXIS_LEFTX + "," + GamepadAxis.LEFT_X,
        SDLGamepad.SDL_GAMEPAD_AXIS_LEFTY + "," + GamepadAxis.LEFT_Y,
        SDLGamepad.SDL_GAMEPAD_AXIS_RIGHTX + "," + GamepadAxis.RIGHT_X,
        SDLGamepad.SDL_GAMEPAD_AXIS_RIGHTY + "," + GamepadAxis.RIGHT_Y,
        SDLGamepad.SDL_GAMEPAD_AXIS_LEFT_TRIGGER + "," + GamepadAxis.LEFT_TRIGGER,
        SDLGamepad.SDL_GAMEPAD_AXIS_RIGHT_TRIGGER + "," + GamepadAxis.RIGHT_TRIGGER,
        SDLGamepad.SDL_GAMEPAD_AXIS_INVALID + "," + SdlCodes.NONE,
        SDLGamepad.SDL_GAMEPAD_AXIS_COUNT + "," + SdlCodes.NONE
    })
    void testAxis(int axis, int code)
    {
        assertEquals(code, SdlCodes.getAxis(axis));
    }

    /**
     * Sticks scale the full SDL range to {@code [-1, 1]}, Y down as in SDL; triggers scale {@code [0, 32767]} to
     * {@code [0, 1]} and never go below {@code 0}.
     *
     * @param axis The engine axis.
     * @param raw The raw SDL value.
     * @param value The expected value.
     */
    @ParameterizedTest
    @CsvSource(
    {
        GamepadAxis.LEFT_X + ",0,0.0",
        GamepadAxis.LEFT_X + ",32767,1.0",
        GamepadAxis.LEFT_X + ",-32768,-1.0",
        GamepadAxis.LEFT_Y + ",-16384,-0.5",
        GamepadAxis.RIGHT_X + ",16384,0.500015259254738",
        GamepadAxis.RIGHT_Y + ",32767,1.0",
        GamepadAxis.LEFT_TRIGGER + ",0,0.0",
        GamepadAxis.LEFT_TRIGGER + ",32767,1.0",
        GamepadAxis.RIGHT_TRIGGER + ",-32768,0.0",
        GamepadAxis.RIGHT_TRIGGER + ",8192,0.25000762962736"
    })
    void testScale(int axis, int raw, double value)
    {
        assertEquals(value, SdlCodes.scale(axis, raw), EPSILON);
    }
}
