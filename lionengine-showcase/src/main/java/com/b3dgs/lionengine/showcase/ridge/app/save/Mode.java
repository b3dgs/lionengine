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
package com.b3dgs.lionengine.showcase.ridge.app.save;

import com.b3dgs.lionengine.showcase.ridge.Seat;

/**
 * Who plays the two crews.
 *
 * @since 11.0.0
 */
public enum Mode
{
    /** A person against the computer. */
    ONE_PLAYER(Seat.PLAYER, Seat.COMPUTER),
    /** Two persons, each in turn. */
    TWO_PLAYERS(Seat.PLAYER, Seat.PLAYER),
    /** The computer against itself. */
    DEMO(Seat.COMPUTER, Seat.COMPUTER);

    /** Who plays the first crew. */
    private final Seat first;
    /** Who plays the second crew. */
    private final Seat second;

    /**
     * Creates the mode.
     *
     * @param first Who plays the first crew.
     * @param second Who plays the second crew.
     */
    Mode(Seat first, Seat second)
    {
        this.first = first;
        this.second = second;
    }

    /**
     * Returns who plays the first crew.
     *
     * @return The seat.
     */
    public Seat getFirst()
    {
        return first;
    }

    /**
     * Returns who plays the second crew.
     *
     * @return The seat.
     */
    public Seat getSecond()
    {
        return second;
    }
}
