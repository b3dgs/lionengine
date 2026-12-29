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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.network.Discovery;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkException;
import com.b3dgs.lionengine.network.ServerInfo;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Looks for the games that wait for an opponent on the local network, again and again until it is closed.
 *
 * @since 11.0.0
 */
public final class Search implements AutoCloseable
{
    /** The most games listed. */
    public static final int SHOWN = 4;
    /** Time between two searches, in seconds. */
    static final double PERIOD = 2.0;

    /** Asks the network, {@code null} without transport. */
    private final Discovery discovery;
    /** The games found by the last search. */
    private final List<ServerInfo> games = new ArrayList<>();
    /** Time before the next search, in seconds. */
    private double next;

    /**
     * Starts to look; without a network, nothing is ever found.
     *
     * @param link Opens the transport.
     * @param time The time.
     * @param log Where to tell that there is no network.
     */
    public Search(Link link, Clock time, Log log)
    {
        super();

        Discovery opened;
        try
        {
            opened = new Discovery(link.openSearch(), time);
        }
        catch (final NetworkException exception)
        {
            log.log(LogLevel.WARNING, "No transport to search the local network", exception);
            opened = null;
        }
        discovery = opened;
    }

    /**
     * Listens to the answers and asks again in its time.
     *
     * @param stepSeconds The time of the step, in seconds.
     */
    public void update(double stepSeconds)
    {
        if (discovery != null)
        {
            final boolean searching = discovery.isSearching();
            discovery.update();
            if (searching && !discovery.isSearching())
            {
                list(discovery.getServers());
            }
            next -= stepSeconds;
            if (next <= 0.0)
            {
                next = PERIOD;
                discovery.start();
                discovery.broadcast(UdpTransport.DEFAULT_PORT);
            }
        }
    }

    /**
     * Keeps the games that can be joined.
     *
     * @param servers The answers.
     */
    private void list(List<ServerInfo> servers)
    {
        games.clear();
        for (int i = 0; i < servers.size() && games.size() < SHOWN; i++)
        {
            final ServerInfo info = servers.get(i);
            if (info.isCompatible(Wire.join(info.getAddress())) && info.getPlayerCount() < info.getMaxPlayers())
            {
                games.add(info);
            }
        }
    }

    /**
     * Returns the number of games found.
     *
     * @return The number, {@link #SHOWN} at most.
     */
    public int getCount()
    {
        return games.size();
    }

    /**
     * Returns the name of a game found.
     *
     * @param index The index of the game.
     * @return The name.
     */
    public String getName(int index)
    {
        return games.get(index).getServerName();
    }

    /**
     * Returns where a game found waits.
     *
     * @param index The index of the game.
     * @return The address.
     */
    public NetAddress getAddress(int index)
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
