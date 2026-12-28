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

/**
 * State of one gamepad, read before each iteration of the loop: what {@link IosGamepads} needs of the system.
 */
interface Pad
{
    /**
     * Tells whether a button is held.
     *
     * @param code The code, of {@link com.b3dgs.lionengine.input.GamepadButton}.
     * @return {@code true} if held, {@code false} too on a gamepad without this button.
     */
    boolean isPressed(int code);

    /**
     * Returns the value of an axis.
     *
     * @param code The code, of {@link com.b3dgs.lionengine.input.GamepadAxis}.
     * @return The value, in {@code [-1, 1]} for a stick (Y down) and {@code [0, 1]} for a trigger.
     */
    double getAxis(int code);
}
