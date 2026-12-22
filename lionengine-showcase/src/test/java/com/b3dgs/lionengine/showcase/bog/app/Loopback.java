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

import com.b3dgs.lionengine.network.ConditionedTransport;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * A local network of the tests (ADR-0288): the transports of a {@link LoopbackNetwork}, each under the conditions of
 * the network from a seed of its own, on the time of the test.
 */
final class Loopback implements Lan
{
    /** A local network: 5 ms of latency, 2 ms of jitter, nothing lost. */
    static final NetworkConditions LAN = new NetworkConditions(0.005, 0.002, 0.0, 0.0, 0.0, 11L);
    /** A distant network: 100 ms of latency, 5 % lost. */
    static final NetworkConditions DISTANT = new NetworkConditions(0.1, 0.0, 0.05, 0.0, 0.0, 13L);

    /** The network. */
    private final LoopbackNetwork network = new LoopbackNetwork();
    /** The conditions. */
    private final NetworkConditions conditions;
    /** The time. */
    private final NetworkTime time;
    /** The address of the server, {@code null} until opened. */
    private NetAddress server;
    /** The transports opened. */
    private int opened;

    /**
     * Creates the network.
     *
     * @param conditions The conditions of each transport.
     * @param time The time.
     */
    Loopback(NetworkConditions conditions, NetworkTime time)
    {
        this.conditions = conditions;
        this.time = time;
    }

    @Override
    public Transport open(int port)
    {
        opened++;
        final NetworkConditions own = new NetworkConditions(conditions.latency(),
                                                            conditions.jitter(),
                                                            conditions.loss(),
                                                            conditions.duplication(),
                                                            conditions.reordering(),
                                                            conditions.seed() + opened);
        final Transport transport = new ConditionedTransport(network.open(port), own, time);
        if (port == UdpTransport.DEFAULT_PORT)
        {
            server = transport.getLocalAddress();
        }
        return transport;
    }

    @Override
    public Transport openBroadcast()
    {
        return network.open(UdpTransport.EPHEMERAL_PORT);
    }

    @Override
    public List<String> getAddresses()
    {
        return List.of(LOOPBACK);
    }

    /**
     * Returns the address of the server.
     *
     * @return The address, {@code null} until a host opened it.
     */
    NetAddress getServer()
    {
        return server;
    }
}
