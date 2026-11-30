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
 * An input device as the game wires it: a source of presses and releases of engine codes that reach the
 * {@link InputState} it is attached to (REQ-IN-002, REQ-IN-003, REQ-IN-005, ADR-0035, ADR-0040, ADR-0097, ADR-0099).
 *
 * <p>
 * An adapter ({@code input-awt}, {@code input-android}) maps its platform events to engine codes on the platform
 * thread and posts them to the loop's inbox; their delivery, on the runtime thread, applies them to the attached
 * state. A device created detached drops its events until {@link #attach(InputState)}. A press of a code the device
 * already holds (key repeat) is not posted. The abstract suite {@code InputDeviceContract} of the {@code input-api}
 * test JAR checks every implementation.
 * </p>
 *
 * <p>
 * Focus loss and hot-plug: when the application loses the input focus, the adapter releases everything the device
 * holds, which gives released edges at the next step. A device has an index, in {@code [0, }{@link InputState#DEVICES}
 * {@code )}, chosen by its adapter and kept for its whole life, so a gamepad keeps its index while it is connected. Its
 * connection and disconnection are posted like its presses: their delivery changes {@link #isConnected()} and gives
 * the attached state the edges {@link InputState#wasConnected(int)} and {@link InputState#wasDisconnected(int)} at the
 * next step; a disconnection first releases what the device holds. A built-in device, such as the keyboard and mouse of
 * a desktop, is always connected.
 * </p>
 *
 * <p>
 * Threads: {@link #attach(InputState)}, {@link #detach()} and {@link #isAttached()} on the runtime thread, or on the
 * application thread before the loop starts; the platform events on the platform thread.
 * </p>
 *
 * @since 11.0.0
 */
public interface InputDevice
{
    /**
     * Routes the events delivered from now on to a state. When the device is attached to another state, it is
     * detached from it first ({@link #detach()}); attaching it to its current state does nothing.
     *
     * <p>
     * Codes held on the platform at the attachment are not pressed in the new state: they count from their next
     * press.
     * </p>
     *
     * @param state The state the events are applied to (never {@code null}).
     * @throws IllegalArgumentException If {@code state} is {@code null}.
     */
    void attach(InputState state);

    /**
     * Releases in the attached state every code this device pressed in it and has not released, which gives their
     * released edges at the next step, then drops the events delivered until the next {@link #attach(InputState)}.
     * Does nothing when the device is not attached.
     */
    void detach();

    /**
     * Tells whether the device is attached to a state.
     *
     * @return {@code true} if attached, {@code false} if its events are dropped.
     */
    boolean isAttached();

    /**
     * Tells whether the device is attached to a given state.
     *
     * @param state The state to compare with ({@code null} gives {@code false}).
     * @return {@code true} if the events of the device are routed to this state.
     */
    boolean isAttachedTo(InputState state);

    /**
     * Returns the index of the device, chosen by its adapter and constant for the life of the device.
     *
     * <p>
     * Any thread.
     * </p>
     *
     * @return The index, in {@code [0, }{@link InputState#DEVICES}{@code )}.
     */
    int getIndex();

    /**
     * Tells whether the device is connected, as of the last delivered connection or disconnection.
     *
     * @return {@code true} if connected; a built-in device is always connected.
     */
    boolean isConnected();
}
