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

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.multiplayer.lockstep.LockstepConfig;
import com.b3dgs.lionengine.multiplayer.lockstep.LockstepServer;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.Transport;

/**
 * Server of the match: it joins the orders of the players, and has no world.
 */
final class Referee implements AutoCloseable
{
    /** No action: this game has orders only. The delay is 0.25 s, that a unit hides behind its answer. */
    static final LockstepConfig CONFIG = new LockstepConfig(List.of()).withInputDelay(5);
    /** Seed of the match. */
    private static final long SEED = 2026L;

    /** The transport. */
    private final Transport transport;
    /** The session. */
    private final NetworkServer session;
    /** The match. */
    private final LockstepServer lockstep;

    /**
     * Creates a server.
     *
     * @param transport The transport.
     * @param time The time.
     */
    Referee(Transport transport, Clock time)
    {
        this.transport = transport;
        session = new NetworkServer(CONFIG.configure(new ServerConfig("Skirmish", SkirmishReplay.GAME, 1)
                                                                      .withStepRate(LockstepExample.STEP_RATE)),
                                    transport,
                                    time);
        lockstep = new LockstepServer(session, CONFIG);
    }

    /**
     * Returns the configuration of a player.
     *
     * @param name The name of the player.
     * @return The configuration.
     */
    ClientConfig invite(String name)
    {
        return session.getConfig().toClient(transport.getLocalAddress(), name);
    }

    /**
     * Runs a step of the loop.
     */
    void update()
    {
        session.update();
        lockstep.update();
    }

    /**
     * Starts the match with the players there.
     */
    void start()
    {
        lockstep.start(SEED, "plain");
    }

    @Override
    public void close()
    {
        lockstep.close();
        session.close();
    }
}
