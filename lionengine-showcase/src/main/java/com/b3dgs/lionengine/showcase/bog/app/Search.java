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
package com.b3dgs.lionengine.showcase.bog.app;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.network.Discovery;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkException;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.ServerInfo;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.showcase.bog.Wire;

/**
 * The search of the games of the local network for the page {@code JOIN} (ADR-0272, "Network play"; ADR-0288): a
 * {@link Discovery} on a transport allowed to broadcast, started again every {@value #PERIOD} s; the games of the last
 * search ended are listed, those of this game, its version and its content, joinable and not full, at most
 * {@value #SHOWN}.
 */
final class Search implements AutoCloseable
{
    /** The time between two searches, in seconds. */
    static final double PERIOD = 2.0;
    /** The most games listed. */
    static final int SHOWN = 4;
    /** The name of a player, to check the compatibility of a game. */
    private static final String PROBE = "PLAYER";

    /** The discovery, {@code null} when its transport could not be opened. */
    private final Discovery discovery;
    /** The games listed. */
    private final List<ServerInfo> games = new ArrayList<>();
    /** The time before the next search, in seconds. */
    private double next;

    /**
     * Opens the search; nothing is found when no transport can be opened.
     *
     * @param lan The transports.
     * @param time The time.
     * @param log The log of the game, told when no transport can be opened.
     */
    Search(Lan lan, NetworkTime time, Log log)
    {
        Discovery opened;
        try
        {
            opened = new Discovery(lan.openBroadcast(), time);
        }
        catch (final NetworkException exception)
        {
            log.log(LogLevel.WARNING, "No transport to search the local network", exception);
            opened = null;
        }
        discovery = opened;
    }

    /**
     * Runs a step: the answers kept, the games of a search ended listed, a new search every {@value #PERIOD} s.
     *
     * @param seconds The step, in seconds.
     */
    void update(double seconds)
    {
        if (discovery != null)
        {
            final boolean searching = discovery.isSearching();
            discovery.update();
            if (searching && !discovery.isSearching())
            {
                list(discovery.getServers());
            }
            next -= seconds;
            if (next <= 0.0)
            {
                next = PERIOD;
                discovery.start();
                discovery.broadcast(UdpTransport.DEFAULT_PORT);
            }
        }
    }

    /**
     * Lists the games of a search that a player may join.
     *
     * @param servers The servers found.
     */
    private void list(List<ServerInfo> servers)
    {
        games.clear();
        for (int i = 0; i < servers.size() && games.size() < SHOWN; i++)
        {
            final ServerInfo info = servers.get(i);
            if (info.isCompatible(Wire.client(info.getAddress(), PROBE))
                && info.isJoinable()
                && info.getPlayerCount() < info.getMaxPlayers())
            {
                games.add(info);
            }
        }
    }

    /**
     * Returns the number of games listed.
     *
     * @return The count, at most {@value #SHOWN}.
     */
    int size()
    {
        return games.size();
    }

    /**
     * Returns the name of a game listed: the name of its host.
     *
     * @param index The game.
     * @return Its name.
     */
    String getName(int index)
    {
        return games.get(index).getServerName();
    }

    /**
     * Returns the address of a game listed.
     *
     * @param index The game.
     * @return Its address.
     */
    NetAddress getAddress(int index)
    {
        return games.get(index).getAddress();
    }

    @Override
    public void close()
    {
        if (discovery != null)
        {
            discovery.close();
        }
    }
}
