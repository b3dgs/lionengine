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
package com.b3dgs.lionengine.showcase.ridge.app;

import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Seat;

/**
 * Which crews are held from this machine: both when two persons share it, one over the network, none when a match is
 * watched. Only such a crew reads the input, shows its gauges and shakes the gamepad.
 */
final class Hands
{
    /** Every crew that a person plays. */
    static final int ALL = -1;
    /** No crew: the match is watched. */
    static final int NONE = -2;

    /** The match. */
    private final Match match;
    /** The crew held, {@link #ALL} or {@link #NONE}. */
    private int held = ALL;

    /**
     * Creates the hands, on every crew that a person plays.
     *
     * @param match The match.
     */
    Hands(Match match)
    {
        super();

        this.match = match;
    }

    /**
     * Takes other crews.
     *
     * @param crew The crew held, {@link #ALL} or {@link #NONE}.
     */
    void take(int crew)
    {
        held = crew;
    }

    /**
     * Tells whether a crew is held from this machine.
     *
     * @param crew The crew.
     * @return {@code true} if it is.
     */
    boolean hold(int crew)
    {
        return match.getSeat(crew) == Seat.PLAYER && (held == ALL || held == crew);
    }
}
