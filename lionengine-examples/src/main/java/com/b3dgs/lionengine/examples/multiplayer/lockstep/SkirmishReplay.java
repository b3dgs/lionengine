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
package com.b3dgs.lionengine.examples.multiplayer.lockstep;

import java.util.List;

import com.b3dgs.lionengine.input.replay.Replay;
import com.b3dgs.lionengine.input.replay.ReplayInfo;
import com.b3dgs.lionengine.input.replay.ReplayPlayback;
import com.b3dgs.lionengine.multiplayer.lockstep.LockstepMatch;

/**
 * Recordings of the matches: what a player watches again, and what the author of the game looks at when two machines
 * did not agree.
 *
 * @since 11.0.0
 */
public final class SkirmishReplay
{
    /** Name of the game. */
    static final String GAME = "demo:skirmish";

    /**
     * Describes the recording of a match.
     *
     * @param match The match.
     * @return The description.
     */
    static ReplayInfo describe(LockstepMatch match)
    {
        return new ReplayInfo(GAME,
                              "1",
                              match.setup(),
                              match.seed(),
                              LockstepExample.STEP,
                              match.players().size(),
                              List.of());
    }

    /**
     * Runs a recorded match again, without network.
     *
     * @param replay The recording.
     * @return The first step whose hash is not the one recorded, {@link ReplayPlayback#NO_STEP} if none.
     */
    public static int run(Replay replay)
    {
        final ReplayPlayback playback = new ReplayPlayback(replay);
        final Skirmish world = new Skirmish(replay.getInfo().seed(), replay.getInfo().players());
        while (playback.hasNext())
        {
            playback.next();
            for (int i = 0; i < playback.getCommandCount(); i++)
            {
                world.apply(playback.getCommandPlayer(i), playback.getCommand(i));
            }
            world.update(replay.getInfo().stepSeconds());
            playback.check(world.hash());
        }
        return playback.getDivergence();
    }

    /**
     * Private constructor.
     */
    private SkirmishReplay()
    {
        throw new UnsupportedOperationException();
    }
}
