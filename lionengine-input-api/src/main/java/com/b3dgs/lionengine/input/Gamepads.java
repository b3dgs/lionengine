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
 * The gamepads of an adapter: a fixed number of slots, each an {@link InputDevice} that a plugged gamepad takes and
 * keeps while it stays connected (REQ-IN-005, ADR-0099, ADR-0465).
 *
 * <p>
 * Shared game code attaches the slots of any platform through it, to one {@link InputState} for a single player or to
 * one {@link Player} each:
 * </p>
 *
 * <pre>
 * for (int slot = 0; slot &lt; gamepads.getGamepadCount(); slot++)
 * {
 *     gamepads.getGamepad(slot).attach(state);
 * }
 * </pre>
 *
 * <p>
 * Slots count from {@code 0}. The device index of a slot ({@link InputDevice#getIndex()}), the one of {@link
 * InputState#wasConnected(int)}, is another number: index {@code 0} is the keyboard, the mouse or the touches, so the
 * slot {@code s} has the index {@code s + 1}. Both methods may be called from any thread.
 * </p>
 *
 * @since 11.0.0
 */
public interface Gamepads
{
    /**
     * Returns the number of gamepad slots, constant for the life of the adapter.
     *
     * @return The number of slots, from {@code 1} to {@link InputState#DEVICES} minus one.
     */
    int getGamepadCount();

    /**
     * Returns the device of a gamepad slot, the same instance at every call.
     *
     * @param slot The slot, in {@code [0, }{@link #getGamepadCount()}{@code )}.
     * @return The device, of index {@code slot + 1}, disconnected until a gamepad takes the slot (never {@code null}).
     * @throws IllegalArgumentException If the slot is out of range.
     */
    InputDevice getGamepad(int slot);
}
