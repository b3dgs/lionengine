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
package com.b3dgs.lionengine.network;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.RandomSource;

/**
 * A server and its clients over one {@link LoopbackNetwork}, on a controllable time, with seeded tokens and nonces:
 * the fixture of the session tests (ADR-0103).
 */
final class SessionRig implements AutoCloseable
{
    /** Game id of the tests. */
    static final String GAME = "test:arena";
    /** Game version of the tests. */
    static final int VERSION = 3;
    /** Server name of the tests. */
    static final String SERVER_NAME = "Test server";
    /** One step at 60 Hz, in nanoseconds. */
    static final long STEP = 16_666_667L;
    /** Steps after which a client is connected or refused, without loss: the challenge, then the answer. */
    static final int JOIN_STEPS = 2;
    /** Seed of the server tokens. */
    static final long SERVER_SEED = 1L;

    /**
     * Returns the default server configuration of the tests.
     *
     * @return The configuration.
     */
    static ServerConfig serverConfig()
    {
        return new ServerConfig(SERVER_NAME, GAME, VERSION);
    }

    /**
     * Creates a server whose session tokens come from a source of the tests.
     *
     * @param config The configuration.
     * @param transport The transport, owned by the server.
     * @param time The time source.
     * @param tokens The source of the session tokens.
     * @return The server.
     */
    static NetworkServer server(ServerConfig config, Transport transport, Clock time, TokenSource tokens)
    {
        final NetworkServer server = new NetworkServer(config, transport, time);
        server.getJoins().setTokens(tokens);
        return server;
    }

    /**
     * Returns a token source from a seed.
     *
     * @param seed The seed.
     * @return The source.
     */
    static TokenSource seeded(long seed)
    {
        final RandomSource random = new RandomSource(seed);
        return random::nextLong;
    }

    /** Time of the sessions. */
    private final ControllableNetworkTime time = new ControllableNetworkTime();
    /** Network of the sessions. */
    private final LoopbackNetwork network = new LoopbackNetwork();
    /** Clients being updated. */
    private final List<NetworkClient> clients = new ArrayList<>();
    /** Conditions of every transport, or {@code null} for none. */
    private final NetworkConditions conditions;
    /** Server. */
    private final NetworkServer server;
    /** Address of the server. */
    private final NetAddress address;
    /** Seed of the next client nonces. */
    private long nextSeed = SERVER_SEED + 1L;
    /** {@code true} while the server is updated. */
    private boolean serverRunning = true;

    /**
     * Creates a rig with the default server configuration.
     */
    SessionRig()
    {
        this(serverConfig());
    }

    /**
     * Creates a rig.
     *
     * @param config The server configuration.
     */
    SessionRig(ServerConfig config)
    {
        this(config, null);
    }

    /**
     * Creates a rig whose transports receive under network conditions: each transport draws from the seed of the
     * conditions plus its own offset.
     *
     * @param config The server configuration.
     * @param conditions The conditions, or {@code null} for none.
     */
    SessionRig(ServerConfig config, NetworkConditions conditions)
    {
        this.conditions = conditions;
        final Transport transport = condition(network.open(UdpTransport.DEFAULT_PORT), 0L);
        address = transport.getLocalAddress();
        server = server(config, transport, time, seeded(SERVER_SEED));
    }

    /**
     * Returns the default client configuration of the tests.
     *
     * @param name The player name.
     * @return The configuration.
     */
    ClientConfig clientConfig(String name)
    {
        return new ClientConfig(address, name, GAME, VERSION);
    }

    /**
     * Creates a client, updated by {@link #step()}.
     *
     * @param config The configuration.
     * @return The client, disconnected.
     */
    NetworkClient client(ClientConfig config)
    {
        return client(config, condition(network.open(UdpTransport.EPHEMERAL_PORT), nextSeed));
    }

    /**
     * Wraps a transport with the conditions of the rig.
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
        return conditioned;
    }

    /**
     * Creates a client on a transport, updated by {@link #step()}.
     *
     * @param config The configuration.
     * @param transport The transport.
     * @return The client, disconnected.
     */
    NetworkClient client(ClientConfig config, Transport transport)
    {
        final NetworkClient client = new NetworkClient(config, transport, time, seeded(nextSeed));
        nextSeed++;
        clients.add(client);
        return client;
    }

    /**
     * Creates a client, connects it with a log and runs until it is connected or refused; the server then takes the
     * answer of the client, which makes it a player.
     *
     * @param name The player name.
     * @param log The log of its changes.
     * @return The client.
     */
    NetworkClient join(String name, EventLog log)
    {
        final NetworkClient client = client(clientConfig(name));
        client.addConnectionListener(log);
        client.connect();
        for (int i = 0; i < JOIN_STEPS && client.getState() == ConnectionState.CONNECTING; i++)
        {
            step();
        }
        server.update();
        return client;
    }

    /**
     * Closes a client and stops updating it.
     *
     * @param client The client.
     */
    void close(NetworkClient client)
    {
        clients.remove(client);
        client.close();
    }

    /**
     * Stops updating a client without closing it, as if it crashed.
     *
     * @param client The client.
     */
    void freeze(NetworkClient client)
    {
        clients.remove(client);
    }

    /**
     * Stops or resumes updating the server.
     *
     * @param running {@code false} to stop updating the server, as if it crashed.
     */
    void setServerRunning(boolean running)
    {
        serverRunning = running;
    }

    /**
     * Advances the time by one step, then updates the server and the clients.
     */
    void step()
    {
        time.advance(STEP);
        if (serverRunning)
        {
            server.update();
        }
        for (int i = 0; i < clients.size(); i++)
        {
            clients.get(i).update();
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

    /**
     * Opens a transport on the network of the rig.
     *
     * @param port The port, {@code 0} for an ephemeral one.
     * @return The transport.
     */
    Transport open(int port)
    {
        return network.open(port);
    }

    /**
     * Opens a transport of a maximum payload on the network of the rig.
     *
     * @param port The port, {@code 0} for an ephemeral one.
     * @param maxPayload The maximum payload, in bytes.
     * @return The transport.
     */
    Transport open(int port, int maxPayload)
    {
        return network.open(port, maxPayload);
    }

    /**
     * Returns the server.
     *
     * @return The server.
     */
    NetworkServer getServer()
    {
        return server;
    }

    /**
     * Returns the address of the server.
     *
     * @return The address.
     */
    NetAddress getAddress()
    {
        return address;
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

    @Override
    public void close()
    {
        for (final NetworkClient client : clients)
        {
            client.close();
        }
        clients.clear();
        server.close();
    }
}
