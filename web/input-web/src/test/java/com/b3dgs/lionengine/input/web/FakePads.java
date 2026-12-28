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

import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;

/**
 * Gamepads set by the test.
 */
final class FakePads implements PadSource
{
    /** Gamepads connected. */
    private final boolean[] connected = new boolean[WebGamepads.SLOTS];
    /** Buttons held. */
    private final boolean[][] buttons = new boolean[WebGamepads.SLOTS][GamepadButton.BACK - GamepadButton.A + 1];
    /** Values of the axes. */
    private final double[][] axes = new double[WebGamepads.SLOTS][GamepadAxis.RIGHT_TRIGGER - GamepadAxis.LEFT_X + 1];
    /** Last vibration, or {@code null}. */
    private String rumble;

    /**
     * Creates the gamepads, none connected.
     */
    FakePads()
    {
        super();
    }

    /**
     * Connects or disconnects a gamepad.
     *
     * @param slot The slot.
     * @param present Whether it is connected.
     */
    void setConnected(int slot, boolean present)
    {
        connected[slot] = present;
    }

    /**
     * Holds or releases a button.
     *
     * @param slot The slot.
     * @param code The code.
     * @param pressed Whether it is held.
     */
    void setPressed(int slot, int code, boolean pressed)
    {
        buttons[slot][code - GamepadButton.A] = pressed;
    }

    /**
     * Sets an axis.
     *
     * @param slot The slot.
     * @param code The code.
     * @param value The value.
     */
    void setAxis(int slot, int code, double value)
    {
        axes[slot][code - GamepadAxis.LEFT_X] = value;
    }

    /**
     * Returns the last vibration, and forgets it.
     *
     * @return The slot, the two strengths and the seconds, or {@code null}.
     */
    String takeRumble()
    {
        final String last = rumble;
        rumble = null;
        return last;
    }

    @Override
    public void read()
    {
        // The test sets the state.
    }

    @Override
    public boolean isConnected(int slot)
    {
        return connected[slot];
    }

    @Override
    public boolean isPressed(int slot, int code)
    {
        return buttons[slot][code - GamepadButton.A];
    }

    @Override
    public double getAxis(int slot, int code)
    {
        return axes[slot][code - GamepadAxis.LEFT_X];
    }

    @Override
    public boolean canRumble(int slot)
    {
        return slot == 0;
    }

    @Override
    public void rumble(int slot, double low, double high, double seconds)
    {
        rumble = slot + " " + low + " " + high + " " + seconds;
    }
}
