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

/**
 * Gamepads of the browser, read before each iteration of the loop: what {@link WebGamepads} needs of the page.
 */
interface PadSource
{
    /**
     * Reads the state of the gamepads.
     */
    void read();

    /**
     * Tells whether a gamepad was there at the last read.
     *
     * @param slot The slot.
     * @return {@code true} if one was.
     */
    boolean isConnected(int slot);

    /**
     * Tells whether a button was held at the last read.
     *
     * @param slot The slot.
     * @param code The code, of {@link com.b3dgs.lionengine.input.GamepadButton}.
     * @return {@code true} if held.
     */
    boolean isPressed(int slot, int code);

    /**
     * Returns the value of an axis at the last read.
     *
     * @param slot The slot.
     * @param code The code, of {@link com.b3dgs.lionengine.input.GamepadAxis}.
     * @return The value, in {@code [-1, 1]} for a stick (Y down) and {@code [0, 1]} for a trigger.
     */
    double getAxis(int slot, int code);

    /**
     * Tells whether a gamepad has motors.
     *
     * @param slot The slot.
     * @return {@code true} if it has.
     */
    boolean canRumble(int slot);

    /**
     * Turns the motors of a gamepad, or stops them with both intensities at {@code 0}.
     *
     * @param slot The slot.
     * @param low The intensity of the low-frequency motor.
     * @param high The intensity of the high-frequency motor.
     * @param seconds The duration.
     */
    void rumble(int slot, double low, double high, double seconds);
}
