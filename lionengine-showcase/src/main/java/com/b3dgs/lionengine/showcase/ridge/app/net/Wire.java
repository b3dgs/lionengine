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
package com.b3dgs.lionengine.showcase.ridge.app.net;

import java.util.List;

import com.b3dgs.lionengine.multiplayer.lockstep.LockstepConfig;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.showcase.ridge.Setup;
import com.b3dgs.lionengine.showcase.ridge.Tuning;

/**
 * What both machines agree on before a match: the name and the rules of the game, the number of players and the delay
 * of the commands, the only input that travels.
 */
final class Wire
{
    /** The steps between a command and the step that plays it, a tenth of a second. */
    static final int DELAY = 6;
    /** The commands of both players at each step, without the state of their devices. */
    static final LockstepConfig LOCKSTEP = new LockstepConfig(List.of()).withInputDelay(DELAY);
    /** The version of what the machines say to each other: the rules of the match, over an encrypted line. */
    static final int VERSION = 1000 + Setup.RULES;
    /** The name of the host among the players. */
    static final String HOST_NAME = "HOST";
    /** The name of the machine that joins. */
    private static final String GUEST = "GUEST";

    /**
     * Describes a host.
     *
     * @param name The name of the game, as the other machine lists it.
     * @return The configuration.
     */
    static ServerConfig host(String name)
    {
        return LOCKSTEP.configure(new ServerConfig(name, Setup.GAME, VERSION).withMaxPlayers(Tuning.CREWS));
    }

    /**
     * Describes the machine that joins a host.
     *
     * @param address Where the host waits.
     * @return The configuration.
     */
    static ClientConfig join(NetAddress address)
    {
        return LOCKSTEP.configure(new ClientConfig(address, GUEST, Setup.GAME, VERSION));
    }

    /**
     * Private constructor.
     */
    private Wire()
    {
        throw new UnsupportedOperationException();
    }
}
