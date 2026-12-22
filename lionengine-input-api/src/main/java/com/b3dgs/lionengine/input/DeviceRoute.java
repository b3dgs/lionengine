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
 * Runtime side of a {@link DeviceEvents}: the attached state, the codes the device pressed in it, the axes it set, the
 * pointers it moved and the connection of the device (ADR-0097, ADR-0098, ADR-0099, ADR-0465).
 *
 * <p>
 * Runtime thread only.
 * </p>
 */
final class DeviceRoute
{
    /** Change: everything held is released (focus loss, or a drop to catch up). */
    static final int RELEASE = 1;
    /** Change: the device is disconnected. */
    static final int DISCONNECT = 1 << 1;
    /** Change: the device is connected, after a disconnection if both are given. */
    static final int CONNECT = 1 << 2;
    /** Change: pointer {@code 0} left the surface; the pointer {@code p} has this bit shifted by {@code p}. */
    static final int EXIT = 1 << 3;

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
    /** Index of the device. */
    private final int index;
    /** Attached state, {@code null} when detached. */
    private InputState target;
    /** Whether the device is connected, as of the last delivered connection or disconnection. */
    private boolean connected;

    /**
     * Creates a detached route.
     *
     * @param index The index of the device.
     * @param connected {@code true} if the device starts connected.
     */
    DeviceRoute(int index, boolean connected)
    {
        this.index = index;
        this.connected = connected;
    }

    /**
     * Applies delivered changes: the release of everything, the pointer exits, the disconnection, then the connection.
     *
     * @param changes The bits of the changes, {@code 0} for none.
     */
    void applyChanges(int changes)
    {
        if ((changes & RELEASE) != 0)
        {
            releaseAll();
        }
        for (int pointer = 0; changes >= EXIT && pointer < moved.length; pointer++)
        {
            if ((changes & EXIT << pointer) != 0)
            {
                applyExit(pointer);
            }
        }
        if ((changes & DISCONNECT) != 0)
        {
            disconnect();
        }
        if ((changes & CONNECT) != 0)
        {
            connect();
        }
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
                target.press(index, code);
            }
            else
            {
                target.release(index, code);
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
            target.setAxis(index, axis, value);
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
     * Applies a delivered typed character to the attached state.
     *
     * @param codePoint The Unicode code point.
     */
    void applyTyped(int codePoint)
    {
        if (target != null)
        {
            target.type(codePoint);
        }
    }

    /**
     * Applies a delivered pointer exit to the attached state: the last position, flagged outside.
     *
     * @param pointer The pointer index.
     */
    private void applyExit(int pointer)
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
            releaseAll();
            exitPointers();
            target = null;
        }
    }

    /**
     * Releases the held codes in the attached state and sets the axes it set to {@code 0}, staying attached (focus
     * loss). Pointer positions are kept.
     */
    private void releaseAll()
    {
        if (target != null)
        {
            for (int code = 0; code < held.length; code++)
            {
                if (held[code])
                {
                    held[code] = false;
                    target.release(index, code);
                }
            }
            resetAxes();
        }
    }

    /**
     * Applies a delivered connection: the device is connected, and the attached state gets a connected edge.
     */
    private void connect()
    {
        connected = true;
        if (target != null)
        {
            target.connect(index);
        }
    }

    /**
     * Applies a delivered disconnection: what the device holds is released, its pointers are flagged outside, the
     * device is disconnected, and the attached state gets a disconnected edge.
     */
    private void disconnect()
    {
        if (target != null)
        {
            releaseAll();
            exitPointers();
            target.disconnect(index);
        }
        connected = false;
    }

    /**
     * Tells whether the device is connected.
     *
     * @return {@code true} if connected.
     */
    boolean isConnected()
    {
        return connected;
    }

    /**
     * Flags outside in the attached state the pointers this device moved.
     */
    private void exitPointers()
    {
        for (int pointer = 0; pointer < moved.length; pointer++)
        {
            applyExit(pointer);
            moved[pointer] = false;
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
                target.setAxis(index, GamepadAxis.FIRST + i, 0.0);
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

    /**
     * Tells whether a given state is attached.
     *
     * @param state The state.
     * @return {@code true} if this state is attached.
     */
    boolean isAttachedTo(InputState state)
    {
        return state != null && target == state;
    }
}
