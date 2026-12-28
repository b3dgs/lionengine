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
package com.b3dgs.lionengine.multiplayer.lockstep;

import java.util.List;

import com.b3dgs.lionengine.Checks;

/**
 * What every machine starts a match from (REQ-MP-016, ADR-0562).
 *
 * @param number The number of the match in its session, from {@code 1}.
 * @param seed The seed of the random numbers of the simulation.
 * @param setup What else the game starts from, in its own words: a map, the choices of the lobby. At most
 *            {@value #MAX_SETUP_LENGTH} characters.
 * @param players The ids of the players, whose order gives the slot of each one, from {@code 0}: unmodifiable.
 * @since 11.0.0
 */
public record LockstepMatch(int number, long seed, String setup, List<Integer> players)
{
    /** Longest setup, in characters. */
    public static final int MAX_SETUP_LENGTH = 4096;

    /**
     * Checks and copies the values.
     *
     * @throws IllegalArgumentException If a value is {@code null}, the setup too long, or if there is no player.
     */
    public LockstepMatch
    {
        Checks.positive(number, "Match number");
        Checks.notNull(setup, "Setup");
        Checks.notNull(players, "Players");
        if (setup.length() > MAX_SETUP_LENGTH)
        {
            throw new IllegalArgumentException("Setup longer than " + MAX_SETUP_LENGTH + ": " + setup.length());
        }
        if (players.isEmpty())
        {
            throw new IllegalArgumentException("Match without player");
        }
        players = List.copyOf(players);
    }

    /**
     * Returns the slot of a player.
     *
     * @param playerId The id of the player.
     * @return The slot, {@code -1} if the player is not in the match.
     */
    public int slotOf(int playerId)
    {
        return players.indexOf(Integer.valueOf(playerId));
    }
}
