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

import java.util.Objects;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.input.replay.ReplayRecorder;
import com.b3dgs.lionengine.multiplayer.lockstep.LockstepClient;
import com.b3dgs.lionengine.multiplayer.lockstep.LockstepMatch;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.Transport;

/**
 * Machine of a player: its session, and its own copy of the whole world.
 */
final class Commander implements AutoCloseable
{
    /** The session. */
    private final NetworkClient session;
    /** The match. */
    private final LockstepClient lockstep;
    /** The match of the world. */
    private LockstepMatch match;
    /** The world, {@code null} before the match. */
    private Skirmish world;
    /** The recorder, {@code null} for none. */
    private ReplayRecorder recorder;

    /**
     * Creates a machine and asks the server to join.
     *
     * @param config The configuration of the player.
     * @param transport The transport.
     * @param time The time.
     */
    Commander(ClientConfig config, Transport transport, Clock time)
    {
        session = new NetworkClient(config, transport, time);
        lockstep = new LockstepClient(session, Referee.CONFIG);
        session.connect();
    }

    /**
     * Orders the army of the player to walk to a point.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     */
    void order(double x, double y)
    {
        final byte[] order = Skirmish.order(x, y);
        lockstep.addCommand(order, 0, order.length);
    }

    /**
     * Runs a step of the loop: the world moves only when the orders of everyone are there.
     */
    void update()
    {
        session.update();
        if (!Objects.equals(lockstep.getMatch(), match))
        {
            match = lockstep.getMatch();
            world = new Skirmish(match.seed(), match.players().size());
            recorder = new ReplayRecorder(SkirmishReplay.describe(match));
        }
        // The orders are the only input of this game; a game of actions gives the state of its devices here.
        if (lockstep.advance(null))
        {
            for (int i = 0; i < lockstep.getCommandCount(); i++)
            {
                world.apply(lockstep.getCommandSlot(i), lockstep.getCommand(i));
            }
            world.update(LockstepExample.STEP);
            final long hash = world.hash();
            lockstep.endStep(hash);
            lockstep.capture(recorder);
            recorder.endStep(hash);
        }
    }

    /**
     * Returns the match.
     *
     * @return The match.
     */
    LockstepClient getLockstep()
    {
        return lockstep;
    }

    /**
     * Returns the world.
     *
     * @return The world.
     */
    Skirmish getWorld()
    {
        return world;
    }

    /**
     * Returns the recorder.
     *
     * @return The recorder.
     */
    ReplayRecorder getRecorder()
    {
        return recorder;
    }

    @Override
    public void close()
    {
        lockstep.close();
        session.close();
    }
}
