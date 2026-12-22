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
import com.b3dgs.lionengine.network.ConditionedTransport;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.ControllableNetworkTime;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.MessageType;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * A server world and its client worlds over one {@link LoopbackNetwork}, on a controllable time, optionally under
 * simulated network conditions: the fixture of the replication tests (ADR-0113, ADR-0115).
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
    private static final int JOIN_STEPS = 600;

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
         * @param gameTypes The game message types.
         */
        ServerSide(Transport transport, ControllableNetworkTime time, int interval, MessageType<?>... gameTypes)
        {
            super();
            final ServerConfig config = new ServerConfig("Test", GAME, VERSION).withSnapshotInterval(interval);
            session = new NetworkServer(schema.configure(config, gameTypes), transport, time);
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
        /** The kinds and sizes of the snapshots received. */
        final SnapshotKinds kinds = new SnapshotKinds();

        /**
         * Creates a client side.
         *
         * @param name The player name.
         * @param server The server address.
         * @param transport The transport.
         * @param time The time.
         * @param gameTypes The game message types.
         */
        ClientSide(String name,
                   NetAddress server,
                   Transport transport,
                   ControllableNetworkTime time,
                   MessageType<?>... gameTypes)
        {
            super();
            final ClientConfig config = new ClientConfig(server, name, GAME, VERSION);
            session = new NetworkClient(schema.configure(config, gameTypes), transport, time);
            replica = new ClientWorld(world, session, schema);
            bind(replica::register, replica.getReplicated());
            session.addMessageListener(schema.getSnapshotType(), kinds);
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
    /** The conditions of every transport, {@code null} for none. */
    private final NetworkConditions conditions;
    /** The game message types. */
    private final MessageType<?>[] gameTypes;
    /** The transports with a delay that can change, empty without. */
    private final List<DelayedTransport> delayed = new ArrayList<>();
    /** The delay of the transports, in seconds, negative for none. */
    private final double delay;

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
        this(interval, null);
    }

    /**
     * Creates a rig whose transports receive under network conditions: the server transport draws from the seed of the
     * conditions, the transport of the client joined {@code n}-th from that seed plus {@code n}.
     *
     * @param interval The snapshot interval, in ticks.
     * @param conditions The conditions, {@code null} for none.
     * @param gameTypes The game message types of both sides.
     */
    ReplicationRig(int interval, NetworkConditions conditions, MessageType<?>... gameTypes)
    {
        this(interval, conditions, -1.0, gameTypes);
    }

    /**
     * Creates a rig whose transports receive with a delay that can change ({@link #setDelay(double)}), without loss,
     * jitter, duplication or reordering.
     *
     * @param interval The snapshot interval, in ticks.
     * @param delay The delay of every transport, in seconds.
     */
    ReplicationRig(int interval, double delay)
    {
        this(interval, null, delay);
    }

    /**
     * Creates a rig.
     *
     * @param interval The snapshot interval, in ticks.
     * @param conditions The conditions, {@code null} for none.
     * @param delay The delay of every transport, in seconds, negative for none.
     * @param gameTypes The game message types of both sides.
     */
    private ReplicationRig(int interval, NetworkConditions conditions, double delay, MessageType<?>... gameTypes)
    {
        this.conditions = conditions;
        this.delay = delay;
        this.gameTypes = gameTypes.clone();
        final Transport transport = condition(network.open(UdpTransport.DEFAULT_PORT), 0);
        address = transport.getLocalAddress();
        server = new ServerSide(transport, time, interval, gameTypes);
    }

    /**
     * Changes the delay of every transport of a rig created with a delay.
     *
     * @param seconds The delay, in seconds.
     */
    void setDelay(double seconds)
    {
        for (int i = 0; i < delayed.size(); i++)
        {
            delayed.get(i).setDelay(seconds);
        }
    }

    /**
     * Applies the conditions to a transport, if any.
     *
     * @param transport The transport.
     * @param offset The offset of its seed.
     * @return The conditioned transport, or {@code transport} without conditions.
     */
    private Transport condition(Transport transport, long offset)
    {
        Transport conditioned = transport;
        if (conditions != null)
        {
            final NetworkConditions own = new NetworkConditions(conditions.latency(),
                                                                conditions.jitter(),
                                                                conditions.loss(),
                                                                conditions.duplication(),
                                                                conditions.reordering(),
                                                                conditions.seed() + offset);
            conditioned = new ConditionedTransport(transport, own, time);
        }
        if (delay >= 0.0)
        {
            final DelayedTransport late = new DelayedTransport(conditioned, time, delay);
            delayed.add(late);
            conditioned = late;
        }
        return conditioned;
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
     * Joins a client and steps until it is connected and the server has its player.
     *
     * @param name The player name.
     * @param maxPayload The largest datagram of its transport.
     * @return The client.
     */
    ClientSide join(String name, int maxPayload)
    {
        final Transport transport = condition(network.open(UdpTransport.EPHEMERAL_PORT, maxPayload),
                                              clients.size() + 1L);
        final ClientSide client = new ClientSide(name, address, transport, time, gameTypes);
        clients.add(client);
        client.session.connect();
        for (int i = 0; i < JOIN_STEPS && !isPlayer(client); i++)
        {
            step();
        }
        if (!isPlayer(client))
        {
            throw new IllegalStateException("Client not connected: " + name);
        }
        return client;
    }

    /**
     * Tells whether a client is connected and among the players of the server.
     *
     * @param client The client.
     * @return {@code true} if so.
     */
    private boolean isPlayer(ClientSide client)
    {
        return client.session.getState() == ConnectionState.CONNECTED
               && server.session.getPlayers().has(client.session.getPlayerId());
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
