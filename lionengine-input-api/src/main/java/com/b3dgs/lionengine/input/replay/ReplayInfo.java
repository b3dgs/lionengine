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
package com.b3dgs.lionengine.input.replay;

import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionFrame;

/**
 * What a game needs to start the same run again before it plays the inputs of a replay (REQ-DET-004, ADR-0560).
 *
 * <p>
 * A replay holds inputs, not states: it plays right only with the rules and the data that recorded it. The game writes
 * its {@code version} there and refuses, or warns about, a replay of another one. Immutable.
 * </p>
 *
 * @param game The id of the game, not blank.
 * @param version The version of the game: of its code and of its data (never {@code null}).
 * @param setup What the run started with, in the format of the game: the level, the difficulty, the characters chosen
 *            (never {@code null}, empty if nothing).
 * @param seed The seed given to the random source of the world.
 * @param stepSeconds The duration of a step, in seconds, positive.
 * @param players The number of players, in {@code [1, }{@link #MAX_PLAYERS}{@code ]}.
 * @param actions The actions recorded for each player, usually those of its bindings, an id at most once.
 * @since 11.0.0
 */
public record ReplayInfo(String game,
                         String version,
                         String setup,
                         long seed,
                         double stepSeconds,
                         int players,
                         List<Action> actions)
{
    /** Largest number of players of a replay. */
    public static final int MAX_PLAYERS = 64;

    /**
     * Creates the information.
     *
     * @param game The id of the game, not blank.
     * @param version The version of the game (never {@code null}).
     * @param setup What the run started with (never {@code null}).
     * @param seed The seed of the world.
     * @param stepSeconds The duration of a step, in seconds, positive.
     * @param players The number of players, in {@code [1, }{@link #MAX_PLAYERS}{@code ]}.
     * @param actions The actions of each player, copied.
     * @throws IllegalArgumentException If an argument is {@code null} or out of its range, or an action id is declared
     *             twice.
     */
    public ReplayInfo
    {
        Checks.notNull(game, "Game");
        if (game.isBlank())
        {
            throw new IllegalArgumentException("Game must not be blank");
        }
        Checks.notNull(version, "Version");
        Checks.notNull(setup, "Setup");
        Checks.positive(stepSeconds, "Step duration");
        if (players < 1 || players > MAX_PLAYERS)
        {
            throw new IllegalArgumentException("Players out of [1, " + MAX_PLAYERS + "]: " + players);
        }
        actions = new ActionFrame(actions).getActions();
    }

    /**
     * Creates a frame per player, at rest.
     *
     * @return The frames, by player.
     */
    ActionFrame[] createFrames()
    {
        final ActionFrame[] frames = new ActionFrame[players];
        for (int i = 0; i < players; i++)
        {
            frames[i] = new ActionFrame(actions);
        }
        return frames;
    }

    /**
     * Checks a player index.
     *
     * @param player The index.
     * @throws IllegalArgumentException If out of range.
     */
    void checkPlayer(int player)
    {
        if (player < 0 || player >= players)
        {
            throw new IllegalArgumentException("Player out of [0, " + players + "[: " + player);
        }
    }
}
