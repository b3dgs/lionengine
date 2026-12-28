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

import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;

/**
 * Gamepads of the Gamepad API, those the browser gives with its standard mapping: their buttons are named by their
 * place as those of {@link GamepadButton}, and their sticks are positive downward, as those of the engine. The browser
 * tells no gamepad before the player presses a button of one.
 */
final class BrowserPads implements PadSource
{
    /** Longest effect a browser plays, in milliseconds. */
    private static final double MAX_MILLIS = 5000.0;
    /** Milliseconds in a second. */
    private static final double MILLIS = 1000.0;
    /** Index in the standard mapping of each button, by code less {@link GamepadButton#A}. */
    private static final int[] BUTTONS = buttons();
    /** Index in the standard mapping of the button of the left trigger; the right one follows. */
    private static final int LEFT_TRIGGER = 6;

    /**
     * Returns the index of each button in the standard mapping.
     *
     * @return The indexes, by code less {@link GamepadButton#A}.
     */
    private static int[] buttons()
    {
        final int[] codes =
        {
            GamepadButton.A, GamepadButton.B, GamepadButton.X, GamepadButton.Y, GamepadButton.LEFT_SHOULDER,
            GamepadButton.RIGHT_SHOULDER, -1, -1, GamepadButton.BACK, GamepadButton.START, GamepadButton.LEFT_STICK,
            GamepadButton.RIGHT_STICK, GamepadButton.DPAD_UP, GamepadButton.DPAD_DOWN, GamepadButton.DPAD_LEFT,
            GamepadButton.DPAD_RIGHT
        };
        final int[] indexes = new int[GamepadButton.BACK - GamepadButton.A + 1];
        for (int index = 0; index < codes.length; index++)
        {
            if (codes[index] >= 0)
            {
                indexes[codes[index] - GamepadButton.A] = index;
            }
        }
        return indexes;
    }

    /**
     * Returns the gamepads now.
     *
     * @return The array of the browser, with empty places; an empty one where the page may not read them.
     */
    @JSBody(script = "try { return navigator.getGamepads(); } catch (error) { return []; }")
    private static native JSObject list();

    /**
     * Tells whether a gamepad is there, with the standard mapping.
     *
     * @param pads The gamepads.
     * @param slot The index.
     * @return {@code true} if one is.
     */
    @JSBody(params =
    {
        "pads", "slot"
    }, script = "var pad = pads[slot]; return !!pad && pad.connected && pad.mapping === 'standard';")
    private static native boolean isStandard(JSObject pads, int slot);

    /**
     * Returns the value of a button.
     *
     * @param pads The gamepads.
     * @param slot The index of the gamepad.
     * @param index The index of the button.
     * @return The value, in {@code [0, 1]}.
     */
    @JSBody(params =
    {
        "pads", "slot", "index"
    }, script = "var button = pads[slot].buttons[index];"
                + "return button ? Math.max(button.value, button.pressed && index !== 6 && index !== 7 ? 1 : 0) : 0;")
    private static native double button(JSObject pads, int slot, int index);

    /**
     * Returns the value of a stick.
     *
     * @param pads The gamepads.
     * @param slot The index of the gamepad.
     * @param index The index of the axis.
     * @return The value, in {@code [-1, 1]}.
     */
    @JSBody(params =
    {
        "pads", "slot", "index"
    }, script = "return Math.max(-1, Math.min(1, pads[slot].axes[index] || 0));")
    private static native double axis(JSObject pads, int slot, int index);

    /**
     * Tells whether a gamepad has motors.
     *
     * @param pads The gamepads.
     * @param slot The index of the gamepad.
     * @return {@code true} if it has.
     */
    @JSBody(params =
    {
        "pads", "slot"
    }, script = "var pad = pads[slot]; return !!pad && !!pad.vibrationActuator && !!pad.vibrationActuator.playEffect;")
    private static native boolean hasMotors(JSObject pads, int slot);

    /**
     * Turns the motors of a gamepad.
     *
     * @param pads The gamepads.
     * @param slot The index of the gamepad.
     * @param low The intensity of the low-frequency motor.
     * @param high The intensity of the high-frequency motor.
     * @param millis The duration.
     */
    @JSBody(params =
    {
        "pads", "slot", "low", "high", "millis"
    }, script = """
        var motors = pads[slot].vibrationActuator;
        var effect = low > 0 || high > 0
            ? motors.playEffect('dual-rumble', {duration: millis, strongMagnitude: low, weakMagnitude: high})
            : motors.reset();
        effect.catch(function() { });
        """)
    private static native void play(JSObject pads, int slot, double low, double high, double millis);

    /** Gamepads at the last read. */
    private JSObject pads = list();

    /**
     * Creates the source.
     */
    BrowserPads()
    {
        super();
    }

    @Override
    public void read()
    {
        pads = list();
    }

    @Override
    public boolean isConnected(int slot)
    {
        return isStandard(pads, slot);
    }

    @Override
    public boolean isPressed(int slot, int code)
    {
        return button(pads, slot, BUTTONS[code - GamepadButton.A]) > 0.0;
    }

    @Override
    public double getAxis(int slot, int code)
    {
        return code < GamepadAxis.LEFT_TRIGGER ? axis(pads, slot, code - GamepadAxis.LEFT_X)
                                               : button(pads, slot, LEFT_TRIGGER + code - GamepadAxis.LEFT_TRIGGER);
    }

    @Override
    public boolean canRumble(int slot)
    {
        return hasMotors(pads, slot);
    }

    @Override
    public void rumble(int slot, double low, double high, double seconds)
    {
        if (hasMotors(pads, slot))
        {
            play(pads, slot, low, high, Math.min(MAX_MILLIS, seconds * MILLIS));
        }
    }
}
