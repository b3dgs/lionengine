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

import java.util.ArrayList;
import java.util.List;

/**
 * A local player: the devices assigned to it and its bindings, read through its own {@link InputState} (REQ-MP-001,
 * REQ-IN-007, ADR-0035, ADR-0099, ADR-0472).
 *
 * <p>
 * Several local players (split-screen) are several players, each with its own devices and bindings: the keyboard for
 * one, a gamepad for another, or the left and right halves of one keyboard through two devices. A device is assigned
 * to one player at a time: {@link #assign(InputDevice)} attaches it to the state of this player, which detaches it
 * from the state of the previous one (releasing what it held there, with released edges at its next step); a device
 * moved this way is no longer assigned to the previous player. The game advances the state of each player once per
 * update step ({@link InputState#advance()}), before the scene update, and reads its actions there.
 * </p>
 *
 * <p>
 * Gamepad and rumble (ADR-0472): {@link #rumble(double, double, double)} rumbles every device of the player that can,
 * its gamepad or its phone, unless the player turned the rumble off with {@link #setRumble(boolean)};
 * {@link #isGamepadConnected()} tells whether it plays with a gamepad, to show the buttons to press or to hide the
 * controls of a touch screen. A gamepad slot is assigned once, empty or not: a gamepad plugged in later plays, rumbles
 * and is told at once.
 * </p>
 *
 * <p>
 * Runtime thread, or the application thread before the loop starts, as the attachment of devices.
 * </p>
 *
 * @since 11.0.0
 */
public final class Player
{
    /** Action state of the player. */
    private final InputState state;
    /** Devices assigned through this player, some possibly moved to another state since. */
    private final List<InputDevice> devices = new ArrayList<>();
    /** Whether the player wants the rumble. */
    private boolean rumbleWanted = true;

    /**
     * Creates a player with no device.
     *
     * @param bindings The bindings of the player (never {@code null}).
     * @throws IllegalArgumentException If {@code bindings} is {@code null}.
     */
    public Player(Bindings bindings)
    {
        state = new InputState(bindings);
    }

    /**
     * Returns the action state of the player.
     *
     * @return The state, advanced by the game once per update step.
     */
    public InputState getState()
    {
        return state;
    }

    /**
     * Assigns a device to the player: its events are applied to the state of the player from now on. A device
     * assigned to another player, or attached to another state, moves to this player; assigning a device of this
     * player does nothing.
     *
     * @param device The device (never {@code null}).
     * @throws IllegalArgumentException If {@code device} is {@code null}.
     */
    public void assign(InputDevice device)
    {
        if (device == null)
        {
            throw new IllegalArgumentException("Device must not be null");
        }
        device.attach(state);
        prune();
        if (indexOf(device) < 0)
        {
            devices.add(device);
        }
    }

    /**
     * Unassigns a device of the player: it is detached, which releases what it held in the state of the player with
     * released edges at the next step.
     *
     * @param device The device.
     * @return {@code true} if the device was assigned to this player, {@code false} otherwise (nothing changed).
     */
    public boolean unassign(InputDevice device)
    {
        final boolean assigned = isAssigned(device);
        if (assigned)
        {
            device.detach();
        }
        prune();
        return assigned;
    }

    /**
     * Tells whether a device is assigned to the player.
     *
     * @param device The device ({@code null} gives {@code false}).
     * @return {@code true} if assigned through {@link #assign(InputDevice)} and still attached to the state of the
     *         player.
     */
    public boolean isAssigned(InputDevice device)
    {
        return indexOf(device) >= 0 && device.isAttachedTo(state);
    }

    /**
     * Returns the devices assigned to the player.
     *
     * @return A copy of the devices, in their order of assignment (unmodifiable).
     */
    public List<InputDevice> getDevices()
    {
        prune();
        return List.copyOf(devices);
    }

    /**
     * Tells whether a gamepad plays for the player now: a gamepad slot assigned to it, a device of index {@code 1} or
     * more, is connected. Allocates nothing.
     *
     * @return {@code true} if a gamepad is assigned and connected.
     */
    public boolean isGamepadConnected()
    {
        boolean found = false;
        for (int i = 0; i < devices.size() && !found; i++)
        {
            final InputDevice device = devices.get(i);
            found = device.getIndex() > 0 && device.isAttachedTo(state) && device.isConnected();
        }
        return found;
    }

    /**
     * Rumbles every device assigned to the player that can rumble now ({@link InputDevice#rumble(double, double,
     * double)}), unless the player turned the rumble off; does nothing when none can. Allocates nothing.
     *
     * @param low The intensity of the heavy low-frequency motor, in {@code [0, 1]}.
     * @param high The intensity of the light high-frequency motor, in {@code [0, 1]}.
     * @param seconds The duration, in {@code (0, }{@link InputDevice#MAX_RUMBLE_SECONDS}{@code ]}.
     * @throws IllegalArgumentException If an argument is out of its range, whatever the devices.
     */
    public void rumble(double low, double high, double seconds)
    {
        RumbleChecks.check(low, high, seconds);
        for (int i = 0; i < devices.size() && rumbleWanted; i++)
        {
            final InputDevice device = devices.get(i);
            if (device.isAttachedTo(state) && device.canRumble())
            {
                device.rumble(low, high, seconds);
            }
        }
    }

    /**
     * Stops the rumble of every device assigned to the player.
     */
    public void stopRumble()
    {
        for (int i = 0; i < devices.size(); i++)
        {
            final InputDevice device = devices.get(i);
            if (device.isAttachedTo(state))
            {
                device.stopRumble();
            }
        }
    }

    /**
     * Turns the rumble of the player on or off, a choice of its settings; off stops the rumble running and ignores the
     * requests. On at the creation.
     *
     * @param enabled {@code true} to rumble.
     */
    public void setRumble(boolean enabled)
    {
        rumbleWanted = enabled;
        if (!enabled)
        {
            stopRumble();
        }
    }

    /**
     * Tells whether the player wants the rumble.
     *
     * @return {@code true} if on, whether or not a device can rumble.
     */
    public boolean isRumbleEnabled()
    {
        return rumbleWanted;
    }

    /**
     * Finds a device assigned through this player.
     *
     * @param device The device.
     * @return Its index, {@code -1} if none.
     */
    private int indexOf(InputDevice device)
    {
        int found = -1;
        for (int i = 0; i < devices.size() && found < 0; i++)
        {
            if (devices.get(i) == device)
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Forgets the devices no longer attached to the state of the player.
     */
    private void prune()
    {
        for (int i = devices.size() - 1; i >= 0; i--)
        {
            if (!devices.get(i).isAttachedTo(state))
            {
                devices.remove(i);
            }
        }
    }
}
