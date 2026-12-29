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
package com.b3dgs.lionengine.showcase.ridge.app.replay;

import com.b3dgs.lionengine.input.replay.Replay;
import com.b3dgs.lionengine.input.replay.ReplayInfo;
import com.b3dgs.lionengine.input.replay.ReplayPlayback;
import com.b3dgs.lionengine.showcase.ridge.Command;
import com.b3dgs.lionengine.showcase.ridge.Setup;

/**
 * Gives back the commands of a match recorded, step by step, and tells the step where the match played again is not
 * the recorded one: a machine of another kind may compute another last digit.
 *
 * @since 11.0.0
 */
public final class Reel
{
    /** What the match started from. */
    private final Setup setup;
    /** The seed of the match. */
    private final long matchSeed;
    /** The time of a step, in seconds. */
    private final double stepSeconds;
    /** Reads the steps. */
    private final ReplayPlayback playback;
    /** The command of the step. */
    private final Command command = new Command();

    /**
     * Opens a match recorded, at its first step.
     *
     * @param replay The replay.
     * @throws IllegalArgumentException If it is not a match of this version of the game.
     */
    public Reel(Replay replay)
    {
        super();

        final ReplayInfo info = replay.getInfo();
        if (!Setup.GAME.equals(info.game()) || !Integer.toString(Setup.RULES).equals(info.version()))
        {
            throw new IllegalArgumentException("Recorded by " + info.game() + " with the rules " + info.version());
        }
        setup = Setup.decode(info.setup());
        matchSeed = info.seed();
        stepSeconds = info.stepSeconds();
        playback = new ReplayPlayback(replay);
    }

    /**
     * Returns what the match started from.
     *
     * @return The setup.
     */
    public Setup getSetup()
    {
        return setup;
    }

    /**
     * Returns the seed of the match.
     *
     * @return The seed.
     */
    public long getSeed()
    {
        return matchSeed;
    }

    /**
     * Returns the time of a step.
     *
     * @return The time, in seconds.
     */
    public double getStepSeconds()
    {
        return stepSeconds;
    }

    /**
     * Tells whether steps are left, and the match still the recorded one.
     *
     * @return {@code true} if {@link #next(int)} gives a step.
     */
    public boolean hasNext()
    {
        return playback.hasNext() && !isDifferent();
    }

    /**
     * Goes to the next step.
     *
     * @param crew The crew that plays.
     * @return The command to give to the match, filled again by the next call.
     */
    public Command next(int crew)
    {
        playback.next();
        command.clear();
        for (int i = 0; i < playback.getCommandCount(); i++)
        {
            if (playback.getCommandPlayer(i) == crew)
            {
                command.join(playback.getCommand(i));
            }
        }
        return command;
    }

    /**
     * Compares the state after the step with the recorded one.
     *
     * @param hash The hash of the match.
     */
    public void check(long hash)
    {
        playback.check(hash);
    }

    /**
     * Tells whether the match played again left the recorded one.
     *
     * @return {@code true} if a step gave another state.
     */
    public boolean isDifferent()
    {
        return playback.getDivergence() != ReplayPlayback.NO_STEP;
    }
}
