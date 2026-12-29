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

import java.util.List;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.network.NetworkException;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.network.websocket.WebSocketServerTransport;

/**
 * The UDP sockets of the machine, its host reached by the players in a web page too: it listens on WebSocket, on the
 * TCP port of the same number (ADR-0580). Out of the web build, where nothing listens.
 */
final class WebHostLan implements Lan
{
    /** The UDP sockets. */
    private final Lan udp;
    /** The log. */
    private final Log log;
    /** The time. */
    private final Clock time;
    /** The TCP port. */
    private final int port;

    /**
     * Creates the transports of a machine.
     *
     * @param log The log of the game.
     * @param time The time.
     * @param port The TCP port, {@link UdpTransport#DEFAULT_PORT} but in the tests.
     */
    WebHostLan(Log log, Clock time, int port)
    {
        this.log = log;
        this.time = time;
        this.port = port;
        udp = Lan.udp(log);
    }

    @Override
    public Transport open(int port)
    {
        return udp.open(port);
    }

    @Override
    public Transport openBroadcast()
    {
        return udp.openBroadcast();
    }

    @Override
    public List<String> getAddresses()
    {
        return udp.getAddresses();
    }

    /**
     * Listens on WebSocket; the match is hosted without when the port is in use, which the log tells.
     */
    @Override
    public List<Transport> openBeside()
    {
        List<Transport> opened = List.of();
        try
        {
            opened = List.of(WebSocketServerTransport.open(port, UdpTransport.DEFAULT_MAX_PAYLOAD, time));
        }
        catch (final NetworkException exception)
        {
            log.log(LogLevel.WARNING, "No player in a web page can join", exception);
        }
        return opened;
    }
}
