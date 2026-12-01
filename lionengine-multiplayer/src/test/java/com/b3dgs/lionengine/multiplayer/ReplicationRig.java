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
package com.b3dgs.lionengine.multiplayer;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.ControllableNetworkTime;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * A server world and its client worlds over one {@link LoopbackNetwork}, on a controllable time: the fixture of the
 * replication tests (ADR-0113).
 */
final class ReplicationRig implements AutoCloseable
{
    /** One step at 60 Hz, in seconds. */
    static final double STEP = 1.0 / 60.0;
    /** One step at 60 Hz, in nanoseconds. */
    static final long STEP_NANOS = 16_666_667L;
    /** Game id of the tests. */
    static final String GAME = "test:arena";
    /** Game version of the tests. */
    static final int VERSION = 1;
    /** Most steps a join takes. */
    private static final int JOIN_STEPS = 10;

    /**
     * The server side: its session and its server world.
     */
    static final class ServerSide extends Side
    {
        /** The session. */
        final NetworkServer session;
        /** The server world. */
        final ServerWorld replica;

        /**
         * Creates the server side.
         *
         * @param transport The transport.
         * @param time The time.
         * @param interval The snapshot interval.
         */
        ServerSide(Transport transport, ControllableNetworkTime time, int interval)
        {
            super();
            final ServerConfig config = new ServerConfig("Test", GAME, VERSION).withSnapshotInterval(interval);
            session = new NetworkServer(schema.configure(config), transport, time);
            replica = new ServerWorld(world, session, schema);
            bind(replica::register, replica.getReplicated());
        }

        /**
         * Creates a ball through the server world, with a position and a velocity.
         *
         * @param ownerId The owner.
         * @param x The horizontal position.
         * @param velocityX The horizontal velocity.
         * @return The object.
         */
        long ball(int ownerId, double x, double velocityX)
        {
            final long objectId = replica.create(TestTraits.BALL, ownerId);
            transforms.add(objectId).setPosition(x, 0.0);
            moves.add(objectId).setVelocity(velocityX, 0.0);
            return objectId;
        }
    }

    /**
     * A client side: its session and its client world.
     */
    static final class ClientSide extends Side
    {
        /** The session. */
        final NetworkClient session;
        /** The client world. */
        final ClientWorld replica;

        /**
         * Creates a client side.
         *
         * @param name The player name.
         * @param server The server address.
         * @param transport The transport.
         * @param time The time.
         */
        ClientSide(String name, NetAddress server, Transport transport, ControllableNetworkTime time)
        {
            super();
            final ClientConfig config = new ClientConfig(server, name, GAME, VERSION);
            session = new NetworkClient(schema.configure(config), transport, time);
            replica = new ClientWorld(world, session, schema);
            bind(replica::register, replica.getReplicated());
        }
    }

    /** Time of the sessions. */
    private final ControllableNetworkTime time = new ControllableNetworkTime();
    /** Network of the sessions. */
    private final LoopbackNetwork network = new LoopbackNetwork();
    /** The clients, updated after the server. */
    private final List<ClientSide> clients = new ArrayList<>();
    /** The server address. */
    private final NetAddress address;
    /** The server. */
    private final ServerSide server;

    /**
     * Creates a rig with the default snapshot interval.
     */
    ReplicationRig()
    {
        this(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL);
    }

    /**
     * Creates a rig.
     *
     * @param interval The snapshot interval, in ticks.
     */
    ReplicationRig(int interval)
    {
        final Transport transport = network.open(UdpTransport.DEFAULT_PORT);
        address = transport.getLocalAddress();
        server = new ServerSide(transport, time, interval);
    }

    /**
     * Returns the server side.
     *
     * @return The server.
     */
    ServerSide getServer()
    {
        return server;
    }

    /**
     * Returns the network.
     *
     * @return The network.
     */
    LoopbackNetwork getNetwork()
    {
        return network;
    }

    /**
     * Returns the time.
     *
     * @return The time.
     */
    ControllableNetworkTime getTime()
    {
        return time;
    }

    /**
     * Returns the server address.
     *
     * @return The address.
     */
    NetAddress getAddress()
    {
        return address;
    }

    /**
     * Joins a client with the default datagram size and steps until it is connected.
     *
     * @param name The player name.
     * @return The client.
     */
    ClientSide join(String name)
    {
        return join(name, UdpTransport.DEFAULT_MAX_PAYLOAD);
    }

    /**
     * Joins a client and steps until it is connected.
     *
     * @param name The player name.
     * @param maxPayload The largest datagram of its transport.
     * @return The client.
     */
    ClientSide join(String name, int maxPayload)
    {
        final ClientSide client = new ClientSide(name,
                                                 address,
                                                 network.open(UdpTransport.EPHEMERAL_PORT, maxPayload),
                                                 time);
        clients.add(client);
        client.session.connect();
        for (int i = 0; i < JOIN_STEPS && client.session.getState() != ConnectionState.CONNECTED; i++)
        {
            step();
        }
        if (client.session.getState() != ConnectionState.CONNECTED)
        {
            throw new IllegalStateException("Client not connected: " + name);
        }
        return client;
    }

    /**
     * Runs one step: the time, the server world, then each client world.
     */
    void step()
    {
        time.advance(STEP_NANOS);
        server.replica.update(STEP);
        for (int i = 0; i < clients.size(); i++)
        {
            clients.get(i).replica.update(STEP);
        }
    }

    /**
     * Runs steps.
     *
     * @param steps The number of steps.
     */
    void run(int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            step();
        }
    }

    @Override
    public void close()
    {
        for (int i = 0; i < clients.size(); i++)
        {
            clients.get(i).session.close();
        }
        server.session.close();
    }
}
