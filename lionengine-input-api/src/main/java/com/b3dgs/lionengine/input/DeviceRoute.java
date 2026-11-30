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
package com.b3dgs.lionengine.input;

/**
 * Runtime side of a {@link DeviceEvents}: the attached state, the codes the device pressed in it, the axes it set and
 * the pointers it moved (ADR-0097, ADR-0098).
 *
 * <p>
 * Runtime thread only.
 * </p>
 */
final class DeviceRoute
{
    /** Whether each code is pressed by this device in the attached state, by code. */
    private final boolean[] held = new boolean[InputCodes.LIMIT];
    /** Value of each axis set by this device in the attached state, by code minus {@link GamepadAxis#FIRST}. */
    private final double[] axes = new double[GamepadAxis.NAMES.length];
    /** Whether each pointer was moved by this device in the attached state. */
    private final boolean[] moved = new boolean[InputState.POINTERS];
    /** Last horizontal position of each pointer moved by this device, in logical-frame pixels. */
    private final double[] lastX = new double[InputState.POINTERS];
    /** Last vertical position of each pointer moved by this device, in logical-frame pixels. */
    private final double[] lastY = new double[InputState.POINTERS];
    /** Attached state, {@code null} when detached. */
    private InputState target;

    /**
     * Creates a detached route.
     */
    DeviceRoute()
    {
        super();
    }

    /**
     * Applies a delivered press or release to the attached state, once per change of the code.
     *
     * @param code The input code.
     * @param down {@code true} for a press, {@code false} for a release.
     */
    void apply(int code, boolean down)
    {
        if (target != null && held[code] != down)
        {
            held[code] = down;
            if (down)
            {
                target.press(code);
            }
            else
            {
                target.release(code);
            }
        }
    }

    /**
     * Applies a delivered axis value to the attached state.
     *
     * @param axis The axis code.
     * @param value The raw value.
     */
    void applyAxis(int axis, double value)
    {
        if (target != null)
        {
            axes[axis - GamepadAxis.FIRST] = value;
            target.setAxis(axis, value);
        }
    }

    /**
     * Applies a delivered pointer position to the attached state.
     *
     * @param pointer The pointer index.
     * @param x The horizontal position in logical-frame pixels.
     * @param y The vertical position in logical-frame pixels.
     * @param inside {@code true} if inside the presented frame.
     */
    void applyMove(int pointer, double x, double y, boolean inside)
    {
        if (target != null)
        {
            moved[pointer] = true;
            lastX[pointer] = x;
            lastY[pointer] = y;
            target.setPointer(pointer, x, y, inside);
        }
    }

    /**
     * Applies a delivered pointer exit to the attached state: the last position, flagged outside.
     *
     * @param pointer The pointer index.
     */
    void applyExit(int pointer)
    {
        if (target != null && moved[pointer])
        {
            target.setPointer(pointer, lastX[pointer], lastY[pointer], false);
        }
    }

    /**
     * Attaches to a state, detaching from another one first.
     *
     * @param state The state (not {@code null}).
     */
    void attach(InputState state)
    {
        if (state != target)
        {
            detach();
            target = state;
        }
    }

    /**
     * Releases the held codes in the attached state, sets the axes it set to {@code 0}, flags the pointers it moved
     * outside, and detaches.
     */
    void detach()
    {
        if (target != null)
        {
            for (int code = 0; code < held.length; code++)
            {
                if (held[code])
                {
                    held[code] = false;
                    target.release(code);
                }
            }
            resetAxes();
            for (int pointer = 0; pointer < moved.length; pointer++)
            {
                applyExit(pointer);
                moved[pointer] = false;
            }
            target = null;
        }
    }

    /**
     * Sets to {@code 0} in the attached state the axes this device set to another value.
     */
    private void resetAxes()
    {
        for (int i = 0; i < axes.length; i++)
        {
            if (Double.compare(axes[i], 0.0) != 0)
            {
                axes[i] = 0.0;
                target.setAxis(GamepadAxis.FIRST + i, 0.0);
            }
        }
    }

    /**
     * Tells whether a state is attached.
     *
     * @return {@code true} if attached.
     */
    boolean isAttached()
    {
        return target != null;
    }
}
