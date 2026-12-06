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
package com.b3dgs.lionengine.showcase;

import com.b3dgs.lionengine.input.InputDevice;

/**
 * The rumble of a showcase game: the devices of its player that can rumble, a gamepad or the phone, all rumbled at
 * once, unless the player turned the rumble off in the menu (REQ-IN-007, ADR-0202).
 *
 * <p>
 * The game adds its built-in device ({@link Showcase#attachBuiltIn(InputDevice)}) and the gamepad slots of its
 * players; a device that cannot rumble now, a desktop keyboard or a free slot, is skipped at each request, so a
 * gamepad plugged in later rumbles too. Turning the rumble off stops it. Runtime thread; nothing is allocated per
 * request.
 * </p>
 *
 * @since 11.0.0
 */
public final class Rumbles
{
    /** Largest number of devices: the built-in device and a gamepad per seat. */
    public static final int CAPACITY = 1 + GamepadSeats.SEATS;

    /** The devices, in the order they were added. */
    private final InputDevice[] devices = new InputDevice[CAPACITY];
    /** Number of devices. */
    private int count;
    /** Whether the player wants the rumble. */
    private boolean enabled = true;

    /**
     * Creates the rumble, without device, turned on.
     */
    public Rumbles()
    {
        super();
    }

    /**
     * Adds a device; a device already added is ignored.
     *
     * @param device The device (never {@code null}).
     * @throws IllegalArgumentException If {@code device} is {@code null}.
     * @throws IllegalStateException If {@link #CAPACITY} devices are already added.
     */
    public void add(InputDevice device)
    {
        if (device == null)
        {
            throw new IllegalArgumentException("Device must not be null");
        }
        for (int i = 0; i < count; i++)
        {
            if (devices[i] == device)
            {
                return;
            }
        }
        if (count == CAPACITY)
        {
            throw new IllegalStateException("At most " + CAPACITY + " devices");
        }
        devices[count] = device;
        count++;
    }

    /**
     * Turns the rumble on or off; off stops the rumble running.
     *
     * @param enabled {@code true} to rumble.
     */
    public void setEnabled(boolean enabled)
    {
        this.enabled = enabled;
        if (!enabled)
        {
            stop();
        }
    }

    /**
     * Tells whether the rumble is on.
     *
     * @return {@code true} if the devices rumble.
     */
    public boolean isEnabled()
    {
        return enabled;
    }

    /**
     * Rumbles every device that can rumble now, when the rumble is on ({@link InputDevice#rumble(double, double,
     * double)}).
     *
     * @param low The intensity of the heavy motor, in {@code [0, 1]}.
     * @param high The intensity of the light motor, in {@code [0, 1]}.
     * @param seconds The duration, in {@code (0, }{@link InputDevice#MAX_RUMBLE_SECONDS}{@code ]}.
     * @throws IllegalArgumentException If an argument is out of range.
     */
    public void rumble(double low, double high, double seconds)
    {
        for (int i = 0; i < count; i++)
        {
            if (enabled && devices[i].canRumble())
            {
                devices[i].rumble(low, high, seconds);
            }
        }
    }

    /**
     * Stops the rumble of every device.
     */
    public void stop()
    {
        for (int i = 0; i < count; i++)
        {
            devices[i].stopRumble();
        }
    }

    /**
     * Returns the number of devices added.
     *
     * @return The number of devices, in {@code [0, }{@link #CAPACITY}{@code ]}.
     */
    public int getCount()
    {
        return count;
    }
}
