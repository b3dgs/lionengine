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

import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;

/**
 * Gamepad set by the test.
 */
final class FakePad implements Pad
{
    /** Buttons held. */
    private final boolean[] buttons = new boolean[GamepadButton.BACK - GamepadButton.A + 1];
    /** Values of the axes. */
    private final double[] axes = new double[GamepadAxis.RIGHT_TRIGGER - GamepadAxis.LEFT_X + 1];

    /**
     * Creates a gamepad at rest.
     */
    FakePad()
    {
        super();
    }

    /**
     * Holds or releases a button.
     *
     * @param code The code.
     * @param pressed Whether it is held.
     */
    void setPressed(int code, boolean pressed)
    {
        buttons[code - GamepadButton.A] = pressed;
    }

    /**
     * Sets an axis.
     *
     * @param code The code.
     * @param value The value.
     */
    void setAxis(int code, double value)
    {
        axes[code - GamepadAxis.LEFT_X] = value;
    }

    @Override
    public boolean isPressed(int code)
    {
        return buttons[code - GamepadButton.A];
    }

    @Override
    public double getAxis(int code)
    {
        return axes[code - GamepadAxis.LEFT_X];
    }
}
