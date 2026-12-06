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

import java.util.concurrent.atomic.AtomicLong;

import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;

/**
 * A gamepad slot as the game sees it: the {@link DeviceEvents} of the slot, and the rumble its gamepad takes
 * (REQ-IN-002, REQ-IN-007, ADR-0121, ADR-0202).
 *
 * <p>
 * The game asks a rumble on the runtime thread; the request waits in one atomic value, a newer request replacing it,
 * and the gamepad thread gives it to SDL within {@link SdlLoop#WAIT_MILLIS} milliseconds ({@link #takeRequest()}). A
 * request packs the two intensities as 16-bit SDL values and the duration in milliseconds, so asking allocates
 * nothing. The gamepad thread tells whether the gamepad of the slot has motors when it opens and closes it.
 * </p>
 */
final class SdlSlot implements InputDevice
{
    /** No request waits. */
    static final long NONE = -1L;
    /** Request that stops the rumble. */
    static final long STOP = 0L;
    /** Largest SDL rumble intensity. */
    static final int FULL = 0xFFFF;

    /** Bits of an intensity in a request. */
    private static final int INTENSITY_BITS = 16;
    /** Shift of the duration in a request. */
    private static final int MILLIS_SHIFT = 32;
    /** Milliseconds per second. */
    private static final double MILLIS = 1000.0;

    /** Events of the slot. */
    private final DeviceEvents events;
    /** Request waiting for the gamepad thread, {@link #NONE} if none. */
    private final AtomicLong request = new AtomicLong(NONE);
    /** Whether the gamepad of the slot has motors, written by the gamepad thread. */
    private volatile boolean motors;

    /**
     * Creates the slot.
     *
     * @param events The events of the slot.
     */
    SdlSlot(DeviceEvents events)
    {
        this.events = events;
    }

    /**
     * Returns the events of the slot.
     *
     * @return The events.
     */
    DeviceEvents getEvents()
    {
        return events;
    }

    /**
     * Sets whether the gamepad of the slot has motors, and drops the request waiting. Gamepad thread.
     *
     * @param motors {@code true} if the gamepad of the slot can rumble.
     */
    void setMotors(boolean motors)
    {
        this.motors = motors;
        request.set(NONE);
    }

    /**
     * Tells whether the gamepad of the slot has motors. Any thread.
     *
     * @return {@code true} if the gamepad of the slot can rumble.
     */
    boolean hasMotors()
    {
        return motors;
    }

    /**
     * Takes the request waiting. Gamepad thread.
     *
     * @return The request, {@link #NONE} if none, {@link #STOP} to stop.
     */
    long takeRequest()
    {
        return request.getAndSet(NONE);
    }

    /**
     * Returns the intensity of the heavy motor of a request.
     *
     * @param request The request, neither {@link #NONE} nor {@link #STOP}.
     * @return The SDL intensity, in {@code [0, }{@link #FULL}{@code ]}.
     */
    static int getLow(long request)
    {
        return (int) (request & FULL);
    }

    /**
     * Returns the intensity of the light motor of a request.
     *
     * @param request The request, neither {@link #NONE} nor {@link #STOP}.
     * @return The SDL intensity, in {@code [0, }{@link #FULL}{@code ]}.
     */
    static int getHigh(long request)
    {
        return (int) (request >>> INTENSITY_BITS & FULL);
    }

    /**
     * Returns the duration of a request.
     *
     * @param request The request, neither {@link #NONE} nor {@link #STOP}.
     * @return The milliseconds, at least {@code 1}.
     */
    static int getMillis(long request)
    {
        return (int) (request >>> MILLIS_SHIFT);
    }

    /**
     * Packs a request.
     *
     * @param low The intensity of the heavy motor, in {@code [0, 1]}.
     * @param high The intensity of the light motor, in {@code [0, 1]}.
     * @param seconds The duration, in {@code (0, }{@link InputDevice#MAX_RUMBLE_SECONDS}{@code ]}.
     * @return The request, {@link #STOP} when both intensities round to {@code 0}.
     */
    static long pack(double low, double high, double seconds)
    {
        final long lowValue = Math.round(low * FULL);
        final long highValue = Math.round(high * FULL);
        final long packed;
        if (lowValue == 0L && highValue == 0L)
        {
            packed = STOP;
        }
        else
        {
            final long millis = Math.max(1L, Math.round(seconds * MILLIS));
            packed = millis << MILLIS_SHIFT | highValue << INTENSITY_BITS | lowValue;
        }
        return packed;
    }

    @Override
    public void attach(InputState state)
    {
        events.attach(state);
    }

    @Override
    public void detach()
    {
        events.detach();
        stopRumble();
    }

    @Override
    public boolean isAttached()
    {
        return events.isAttached();
    }

    @Override
    public boolean isAttachedTo(InputState state)
    {
        return events.isAttachedTo(state);
    }

    @Override
    public int getIndex()
    {
        return events.getIndex();
    }

    @Override
    public boolean isConnected()
    {
        return events.isConnected();
    }

    @Override
    public boolean canRumble()
    {
        return motors && events.isConnected();
    }

    @Override
    public void rumble(double low, double high, double seconds)
    {
        InputDevice.super.rumble(low, high, seconds);
        if (canRumble())
        {
            request.set(pack(low, high, seconds));
        }
    }

    @Override
    public void stopRumble()
    {
        if (motors)
        {
            request.set(STOP);
        }
    }
}
