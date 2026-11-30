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

import com.b3dgs.lionengine.Inbox;

/**
 * Binds the {@link InputDeviceContract} to {@link DeviceEvents}: the platform events are its own presses, releases,
 * axis values and pointer positions, converted with a frame presented at {@code (8, 6)} at the scale {@code 2}
 * (REQ-IN-002, REQ-IN-003, REQ-IN-004, ADR-0045, ADR-0097, ADR-0098).
 */
final class DeviceEventsContractTest extends InputDeviceContract
{
    /** Left edge of the presented frame, in device pixels. */
    private static final double LEFT = 8.0;
    /** Top edge of the presented frame, in device pixels. */
    private static final double TOP = 6.0;
    /** Scale from logical-frame pixels to device pixels. */
    private static final double SCALE = 2.0;
    /** Size of the logical frame, in logical-frame pixels, on both axes. */
    private static final double SIZE = 100.0;

    @Override
    protected InputDevice createDevice(Inbox inbox)
    {
        return new DeviceEvents(inbox, DeviceEvents.DEFAULT_CAPACITY, createConversion());
    }

    /**
     * Creates the conversion of the samples: a frame of {@link #SIZE} pixels at {@link #LEFT}, {@link #TOP}, scaled by
     * {@link #SCALE}.
     *
     * @return The conversion.
     */
    private static PointerConversion createConversion()
    {
        return new PointerConversion()
        {
            @Override
            public boolean contains(double deviceX, double deviceY)
            {
                return isInside(toLogicalX(deviceX)) && isInside(toLogicalY(deviceY));
            }

            @Override
            public double toLogicalX(double deviceX)
            {
                return (deviceX - LEFT) / SCALE;
            }

            @Override
            public double toLogicalY(double deviceY)
            {
                return (deviceY - TOP) / SCALE;
            }
        };
    }

    /**
     * Tells whether a logical position is inside the logical frame on one axis.
     *
     * @param logical The logical position.
     * @return {@code true} if inside.
     */
    private static boolean isInside(double logical)
    {
        return logical >= 0.0 && logical < SIZE;
    }

    @Override
    protected void press(InputDevice device, int code)
    {
        ((DeviceEvents) device).press(code);
    }

    @Override
    protected void release(InputDevice device, int code)
    {
        ((DeviceEvents) device).release(code);
    }

    @Override
    protected int[] getCodes()
    {
        return new int[]
        {
            Key.SPACE, PointerButton.LEFT
        };
    }

    @Override
    protected void focusLost(InputDevice device)
    {
        ((DeviceEvents) device).releaseAll();
    }

    @Override
    protected boolean hasConnection()
    {
        return true;
    }

    @Override
    protected InputDevice createSlot(Inbox inbox, int index)
    {
        return new DeviceEvents(inbox, DeviceEvents.DEFAULT_CAPACITY, createConversion(), index, false);
    }

    @Override
    protected void connect(InputDevice device)
    {
        ((DeviceEvents) device).connect();
    }

    @Override
    protected void disconnect(InputDevice device)
    {
        ((DeviceEvents) device).disconnect();
    }

    @Override
    protected boolean hasAxes()
    {
        return true;
    }

    @Override
    protected void axis(InputDevice device, int axis, double value)
    {
        ((DeviceEvents) device).axis(axis, value);
    }

    @Override
    protected boolean hasPointer()
    {
        return true;
    }

    @Override
    protected void move(InputDevice device, double deviceX, double deviceY)
    {
        ((DeviceEvents) device).move(0, deviceX, deviceY);
    }

    @Override
    protected void exit(InputDevice device)
    {
        ((DeviceEvents) device).exit(0);
    }

    @Override
    protected double[][] getPointerSamples()
    {
        return new double[][]
        {
            {
                28.0, 46.0, 10.0, 20.0, 1.0
            },
            {
                8.0, 6.0, 0.0, 0.0, 1.0
            },
            {
                207.0, 205.0, 99.5, 99.5, 1.0
            },
            {
                208.0, 50.0, 100.0, 22.0, 0.0
            },
            {
                0.0, 0.0, -4.0, -3.0, 0.0
            }
        };
    }
}
