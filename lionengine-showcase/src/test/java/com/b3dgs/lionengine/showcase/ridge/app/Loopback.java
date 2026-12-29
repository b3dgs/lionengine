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
package com.b3dgs.lionengine.showcase.ridge.app;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.network.ConditionedTransport;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.showcase.ridge.app.net.Link;

/**
 * A network in memory between the machines of a test, with the delays and the losses of a real one.
 */
public final class Loopback implements Link
{
    /** A local network that loses a packet from time to time. */
    public static final NetworkConditions LAN = new NetworkConditions(0.005, 0.002, 0.02, 0.0, 0.0, 11L);

    /** The network. */
    private final LoopbackNetwork network = new LoopbackNetwork();
    /** The time. */
    private final Clock time;
    /** The number of transports opened. */
    private int opened;

    /**
     * Creates the network.
     *
     * @param time The time.
     */
    public Loopback(Clock time)
    {
        super();

        this.time = time;
    }

    /**
     * Opens a transport.
     *
     * @param port The port.
     * @return The transport.
     */
    private Transport open(int port)
    {
        opened++;
        return new ConditionedTransport(network.open(port), LAN.withSeed(opened), time);
    }

    @Override
    public Transport openHost()
    {
        return open(UdpTransport.DEFAULT_PORT);
    }

    @Override
    public Transport openGuest()
    {
        return open(UdpTransport.EPHEMERAL_PORT);
    }

    @Override
    public Transport openSearch()
    {
        return network.open(UdpTransport.EPHEMERAL_PORT);
    }
}
