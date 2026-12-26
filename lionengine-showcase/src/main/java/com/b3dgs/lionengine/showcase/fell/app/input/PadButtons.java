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
package com.b3dgs.lionengine.showcase.fell.app.input;

import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.showcase.KeySlots;

/**
 * The buttons of a gamepad that play the soldier of a player: {@value #COUNT} slots, one {@link KeySlots} for each
 * player, so that two players have the same buttons or others (ADR-0522).
 *
 * <p>
 * By default {@code X} attacks, {@code B} blocks and {@code A} hops.
 * </p>
 *
 * @since 11.0.0
 */
public final class PadButtons
{
    /** Button that attacks. */
    public static final int ATTACK = 0;
    /** Button held to block. */
    public static final int BLOCK = ATTACK + 1;
    /** Button that hops. */
    public static final int JUMP = BLOCK + 1;
    /** Number of buttons of a player. */
    public static final int COUNT = JUMP + 1;

    /**
     * Creates the buttons of a player, with their defaults.
     *
     * @return The buttons, {@value #COUNT} slots.
     */
    public static KeySlots create()
    {
        return new KeySlots(GamepadButton.X, GamepadButton.B, GamepadButton.A);
    }

    /**
     * Private constructor.
     */
    private PadButtons()
    {
        throw new UnsupportedOperationException();
    }
}
