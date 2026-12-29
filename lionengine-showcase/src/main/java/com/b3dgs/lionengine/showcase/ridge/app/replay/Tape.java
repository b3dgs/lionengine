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

import java.util.List;

import com.b3dgs.lionengine.input.replay.Replay;
import com.b3dgs.lionengine.input.replay.ReplayInfo;
import com.b3dgs.lionengine.input.replay.ReplayRecorder;
import com.b3dgs.lionengine.showcase.ridge.Command;
import com.b3dgs.lionengine.showcase.ridge.Setup;
import com.b3dgs.lionengine.showcase.ridge.Tuning;

/**
 * Records a match: its seed, its setup, and at each step the command of the crew that plays with the hash of the state
 * it gave. The commands of the computer are not recorded, since the match finds them again.
 *
 * @since 11.0.0
 */
public final class Tape
{
    /** The seed of the match. */
    private final long matchSeed;
    /** What the match starts from. */
    private final Setup matchSetup;
    /** The bytes of a command. */
    private final byte[] bytes = new byte[Command.MAX_BYTES];
    /** Writes the steps, {@code null} before the first one, which tells their time. */
    private ReplayRecorder recorder;

    /**
     * Starts to record a match.
     *
     * @param seed The seed of the match.
     * @param setup What it starts from.
     */
    public Tape(long seed, Setup setup)
    {
        super();

        matchSeed = seed;
        matchSetup = setup;
    }

    /**
     * Records a step, once played.
     *
     * @param stepSeconds The time of the step, in seconds, the same for every step.
     * @param crew The crew that played.
     * @param command The command given to the match.
     * @param hash The hash of the match after the step.
     */
    public void add(double stepSeconds, int crew, Command command, long hash)
    {
        if (recorder == null)
        {
            recorder = new ReplayRecorder(new ReplayInfo(Setup.GAME,
                                                         Integer.toString(Setup.RULES),
                                                         matchSetup.encode(),
                                                         matchSeed,
                                                         stepSeconds,
                                                         Tuning.CREWS,
                                                         List.of()));
        }
        if (!command.isIdle())
        {
            recorder.addCommand(crew, bytes, 0, command.write(bytes));
        }
        recorder.endStep(hash);
    }

    /**
     * Gives the match recorded.
     *
     * @return The replay, {@code null} without step, or if the match was too long to be recorded
     *         whole.
     */
    public Replay toReplay()
    {
        return recorder == null || recorder.isFull() ? null : recorder.toReplay();
    }
}
