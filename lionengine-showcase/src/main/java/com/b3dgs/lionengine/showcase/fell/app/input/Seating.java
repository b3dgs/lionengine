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

import java.util.Arrays;

import com.b3dgs.lionengine.showcase.GamepadSeats;
import com.b3dgs.lionengine.showcase.fell.Side;

/**
 * Who plays with what: the keys and the gamepads each player has (ADR-0521).
 *
 * <p>
 * By default a player has its own keys and the gamepad of its rank, or the other gamepad when the opponent chose that
 * one; a player alone then has both sets of keys and any gamepad, and a player whose opponent chose the keyboard has
 * any gamepad besides its own keys. A player may choose the keyboard alone, or one
 * gamepad alone, whose place its keys take while it is not plugged in. A player whose opponent leaves the keyboard has
 * both sets of keys.
 * </p>
 */
final class Seating
{
    /** Choice of the keys and of a gamepad given by rank, of any gamepad alone or against the keyboard alone. */
    static final int AUTO = -1;
    /** Choice of the keyboard alone. */
    static final int KEYBOARD = -2;

    /** The gamepads plugged in. */
    private final GamepadSeats seats;
    /** What each player chose: a gamepad slot, {@link #AUTO} or {@link #KEYBOARD}. */
    private final int[] choices = new int[GamepadSeats.SEATS];
    /** {@code true} while one player alone fights. */
    private boolean alone;

    /**
     * Creates the seating, both players on {@link #AUTO}.
     *
     * @param seats The gamepads plugged in.
     */
    Seating(GamepadSeats seats)
    {
        super();

        this.seats = seats;
        Arrays.fill(choices, AUTO);
    }

    /**
     * Sets what a player plays with.
     *
     * @param side The side of the player.
     * @param choice A gamepad slot, {@link #AUTO} or {@link #KEYBOARD}.
     */
    void choose(Side side, int choice)
    {
        choices[side.ordinal()] = choice;
    }

    /**
     * Tells whether one player alone fights.
     *
     * @param one {@code true} for a player against the computer.
     */
    void setAlone(boolean one)
    {
        alone = one;
    }

    /**
     * Tells whether a player may play with any gamepad.
     *
     * @param side The side of the player.
     * @return {@code true} for a player who chose none, alone or against an opponent who chose the keyboard.
     */
    boolean isAnyPad(Side side)
    {
        return choices[side.ordinal()] == AUTO && (alone || choices[side.getOther().ordinal()] == KEYBOARD);
    }

    /**
     * Tells whether a gamepad slot plays for a player, its gamepad plugged in or not.
     *
     * @param side The side of the player.
     * @param slot The slot.
     * @return {@code true} if it plays.
     */
    boolean hasPad(Side side, int slot)
    {
        final int choice = choices[side.ordinal()];
        final boolean plays;
        if (choice == AUTO)
        {
            final boolean taken = choices[side.getOther().ordinal()] == side.ordinal();
            final int rank = taken ? side.getOther().ordinal() : side.ordinal();
            plays = isAnyPad(side) || slot == rank;
        }
        else
        {
            plays = slot == choice;
        }
        return plays;
    }

    /**
     * Tells whether a gamepad plugged in plays for a player.
     *
     * @param side The side of the player.
     * @return {@code true} if at least one does.
     */
    boolean isPadConnected(Side side)
    {
        boolean found = false;
        for (int slot = 0; slot < GamepadSeats.SEATS; slot++)
        {
            found |= hasPad(side, slot) && seats.isConnected(slot);
        }
        return found;
    }

    /**
     * Tells whether a set of keys plays for a player.
     *
     * @param side The side of the player.
     * @param set The side the keys belong to.
     * @return {@code true} if it plays.
     */
    boolean hasKeys(Side side, Side set)
    {
        return isOnKeyboard(side) && (side == set || alone || !isOnKeyboard(set));
    }

    /**
     * Tells whether a player has its keys.
     *
     * @param side The side of the player.
     * @return {@code false} while the gamepad it chose is plugged in.
     */
    private boolean isOnKeyboard(Side side)
    {
        return choices[side.ordinal()] < 0 || !isPadConnected(side);
    }
}
