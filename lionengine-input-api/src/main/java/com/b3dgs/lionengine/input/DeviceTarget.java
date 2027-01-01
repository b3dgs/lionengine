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
 * What a device did to one of the states it is attached to: the codes it pressed in it, the axes it set and the
 * pointers it moved, so that a detachment undoes them in this state alone (ADR-0097, ADR-0098, ADR-0465, ADR-0519).
 *
 * <p>
 * Runtime thread only.
 * </p>
 */
final class DeviceTarget
{
    /** The state. */
    private final InputState state;
    /** Index of the device. */
    private final int index;
    /** Whether each code is pressed by the device in the state, by code. */
    private final boolean[] held = new boolean[InputCodes.LIMIT];
    /** Value of each axis set by the device in the state, by code minus {@link GamepadAxis#FIRST}. */
    private final double[] axes = new double[GamepadAxis.NAMES.length];
    /** Whether each pointer was moved by the device in the state. */
    private final boolean[] moved = new boolean[InputState.POINTERS];
    /** Last horizontal position of each pointer moved by the device, in logical-frame pixels. */
    private final double[] lastX = new double[InputState.POINTERS];
    /** Last vertical position of each pointer moved by the device, in logical-frame pixels. */
    private final double[] lastY = new double[InputState.POINTERS];
    /** Whether an input method of the device composes a text. */
    private boolean composing;

    /**
     * Creates the target of a state, where the device holds nothing.
     *
     * @param state The state (not {@code null}).
     * @param index The index of the device.
     */
    DeviceTarget(InputState state, int index)
    {
        this.state = state;
        this.index = index;
    }

    /**
     * Returns the state.
     *
     * @return The state.
     */
    InputState getState()
    {
        return state;
    }

    /**
     * Applies a press or a release, once per change of the code.
     *
     * @param code The input code.
     * @param down {@code true} for a press, {@code false} for a release.
     */
    void apply(int code, boolean down)
    {
        if (held[code] != down)
        {
            held[code] = down;
            if (down)
            {
                state.press(index, code);
            }
            else
            {
                state.release(index, code);
            }
        }
    }

    /**
     * Applies an axis value.
     *
     * @param axis The axis code.
     * @param value The raw value.
     */
    void applyAxis(int axis, double value)
    {
        axes[axis - GamepadAxis.FIRST] = value;
        state.setAxis(index, axis, value);
    }

    /**
     * Applies a pointer position.
     *
     * @param pointer The pointer index.
     * @param x The horizontal position in logical-frame pixels.
     * @param y The vertical position in logical-frame pixels.
     * @param inside {@code true} if inside the presented frame.
     */
    void applyMove(int pointer, double x, double y, boolean inside)
    {
        moved[pointer] = true;
        lastX[pointer] = x;
        lastY[pointer] = y;
        state.setPointer(pointer, x, y, inside, true);
    }

    /**
     * Applies a pointer exit: the last position, flagged outside.
     *
     * @param pointer The pointer index.
     */
    void applyExit(int pointer)
    {
        if (moved[pointer])
        {
            state.setPointer(pointer, lastX[pointer], lastY[pointer], false, false);
        }
    }

    /**
     * Applies the text an input method composes.
     *
     * @param text The text, empty if none.
     * @param caret The caret in the text.
     */
    void applyComposed(String text, int caret)
    {
        composing = !text.isEmpty();
        state.compose(text, caret);
    }

    /**
     * Releases the held codes and sets the axes to {@code 0}. Pointer positions are kept.
     */
    void releaseAll()
    {
        if (composing)
        {
            applyComposed(Composition.NONE, 0);
        }
        for (int code = 0; code < held.length; code++)
        {
            apply(code, false);
        }
        for (int i = 0; i < axes.length; i++)
        {
            if (Double.compare(axes[i], 0.0) != 0)
            {
                applyAxis(GamepadAxis.FIRST + i, 0.0);
            }
        }
    }

    /**
     * Releases everything and flags outside the pointers the device moved, at a detachment or a disconnection.
     */
    void leave()
    {
        releaseAll();
        for (int pointer = 0; pointer < moved.length; pointer++)
        {
            applyExit(pointer);
            moved[pointer] = false;
        }
    }
}
