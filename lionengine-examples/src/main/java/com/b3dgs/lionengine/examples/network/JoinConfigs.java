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
package com.b3dgs.lionengine.examples.network;

import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.ConditionedTransport;
import com.b3dgs.lionengine.network.ContentHash;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.Transport;

/**
 * Session configurations of the {@link JoinExample}: the game id, the version and the hash of the arena that a server
 * and its clients must share, and the conditions of its LAN.
 */
final class JoinConfigs
{
    /** Game id of the example. */
    static final String GAME = "example:arena";
    /** A LAN with some latency, jitter and loss. */
    static final NetworkConditions LAN = new NetworkConditions(0.03, 0.005, 0.05, 0.0, 0.0, 7L);

    /** Game version of the example. */
    private static final int GAME_VERSION = 1;
    /** Name of the arena every side plays. */
    private static final String ARENA = "example:courtyard";
    /** Revision of the arena, raised when it changes. */
    private static final int ARENA_REVISION = 3;
    /** Maximum players of the example. */
    private static final int MAX_PLAYERS = 4;

    /**
     * Creates the configuration of the server.
     *
     * @return The configuration, at most {@value #MAX_PLAYERS} players.
     */
    static ServerConfig server()
    {
        return new ServerConfig("Example host", GAME, GAME_VERSION).withMaxPlayers(MAX_PLAYERS)
                                                                   .withExtraContentHash(arenaHash());
    }

    /**
     * Creates the configuration of a client.
     *
     * @param server The address of the server.
     * @param name The player name.
     * @return The configuration.
     */
    static ClientConfig client(NetAddress server, String name)
    {
        return new ClientConfig(server, name, GAME, GAME_VERSION).withExtraContentHash(arenaHash());
    }

    /**
     * Computes the hash of the arena: a client that holds another arena, or another revision, is refused at the join.
     *
     * @return The hash.
     */
    private static int arenaHash()
    {
        final ContentHash hash = new ContentHash();
        hash.addText(ARENA);
        hash.addInt(ARENA_REVISION);
        return hash.get();
    }

    /**
     * Wraps a transport of the LAN with its conditions.
     *
     * @param transport The transport.
     * @param lan The conditions of the LAN, applied to what the transport receives.
     * @param time The time source.
     * @return The conditioned transport.
     */
    static Transport conditioned(Transport transport, NetworkConditions lan, NetworkTime time)
    {
        return new ConditionedTransport(transport, lan, time);
    }

    /**
     * Private constructor.
     */
    private JoinConfigs()
    {
        throw new UnsupportedOperationException();
    }
}
