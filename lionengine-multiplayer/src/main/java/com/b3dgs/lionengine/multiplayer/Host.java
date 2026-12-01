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

import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.platform.MulticastLock;
import com.b3dgs.lionengine.platform.Platform;

/**
 * A game hosted by one of its players: the server and the host player's own client in one process, the host player
 * being an ordinary client connected through the loopback transport (REQ-MP-014, REQ-MP-015, ADR-0038 sections 14 and
 * 15, ADR-0117, ADR-0130).
 *
 * <p>
 * <b>Sessions.</b> The constructor creates the {@link NetworkServer} on the transport the other players reach (a
 * {@link UdpTransport} at the game port), a {@link LoopbackNetwork} of its own whose server end is added as the host
 * transport ({@link NetworkServer#addHostTransport(Transport)}), and the host player's {@link NetworkClient} on its
 * other end, then connects that client and updates both sessions until the server accepts it: the host player is the
 * first player of the session ({@link #getPlayerId()}). The configurations come from the {@code configure} methods of
 * the schema, the host's client configuration naming {@link #LOOPBACK_ADDRESS} as its server. The host player has no
 * hidden advantage: it runs the same client code as every other player, with the same interpolation delay and the same
 * prediction, and the host process holds two worlds, the second mostly of proxies.
 * </p>
 *
 * <p>
 * <b>Worlds.</b> {@link #attach(World, ReplicationSchema, World, ReplicationSchema)} starts a level: it closes the
 * worlds of the previous level, then creates the {@link ServerWorld} and the host's {@link ClientWorld} with the next
 * world epoch ({@link ServerWorld#FIRST_EPOCH} first), which the game sends to the other players in its level-change
 * message ({@link ServerWorld#getEpoch()}) so that they create their client worlds with it. {@link #detach()} closes
 * them (a lobby). The game owns the two {@link World}s and builds the two schemas with the factories of each side.
 * </p>
 *
 * <p>
 * <b>Step.</b> {@link #update(double)}, once per loop step on the runtime thread, updates the server world then the
 * host's client world, or both sessions alone while no world is attached. The session runs at time scale 1.0: pausing
 * the host's loop stalls the session, and the other players time out after the timeout of the configuration; a game
 * pause in network play is a state of the server sent to the clients (ADR-0038 section 15).
 * </p>
 *
 * <p>
 * <b>Multicast lock.</b> A server answers the information requests a {@code Discovery} broadcasts on the local network;
 * a device that receives broadcasts only while it holds a lock (Android) needs the platform's {@link MulticastLock}
 * capability held meanwhile. The host acquires it once the server is created and releases it when it closes; a
 * platform without the capability ({@code null}, the desktop) needs nothing (ADR-0117).
 * </p>
 *
 * <p>
 * A dedicated server needs no host: it runs a {@link ServerWorld} on its own {@link NetworkServer}, on the headless
 * platform with no rendering. Not thread-safe: created and used on the runtime thread only (ADR-0018).
 * </p>
 *
 * @since 11.0.0
 */
public final class Host implements AutoCloseable
{
    /**
     * The server address of the host's own client: the server end of the host's loopback network, the discard-only host
     * {@code 100::} of every loopback transport at the port {@link UdpTransport#DEFAULT_PORT}.
     */
    public static final NetAddress LOOPBACK_ADDRESS = loopbackAddress();
    /** The largest number of session updates the host's client takes to be accepted. */
    public static final int MAX_JOIN_UPDATES = 16;

    /** Error message of a missing argument. */
    private static final String ERROR_MISSING = "Missing configuration, transport, time or platform";

    /**
     * Returns the address of a loopback transport at {@link UdpTransport#DEFAULT_PORT}: the server end of the host's
     * loopback network.
     *
     * @return The address.
     */
    private static NetAddress loopbackAddress()
    {
        try (Transport transport = new LoopbackNetwork().open(UdpTransport.DEFAULT_PORT))
        {
            return transport.getLocalAddress();
        }
    }

    /**
     * Connects the host's client: updates both sessions until the server accepts it.
     *
     * @param server The server.
     * @param client The client.
     * @throws IllegalStateException If not accepted after {@value #MAX_JOIN_UPDATES} updates.
     */
    private static void join(NetworkServer server, NetworkClient client)
    {
        client.connect();
        for (int i = 0; i < MAX_JOIN_UPDATES && client.getState() != ConnectionState.CONNECTED; i++)
        {
            server.update();
            client.update();
        }
        if (client.getState() != ConnectionState.CONNECTED)
        {
            throw new IllegalStateException("Host client not accepted by its server");
        }
    }

    /**
     * Creates the host's client and connects it to the server.
     *
     * @param server The server, its sessions closed by the caller if this fails.
     * @param config The configuration of the host's client.
     * @param time The time source.
     * @return The connected client.
     * @throws IllegalArgumentException If the configuration is refused.
     * @throws IllegalStateException If the client is not accepted.
     */
    private static NetworkClient connect(NetworkServer server, ClientConfig config, NetworkTime time)
    {
        final LoopbackNetwork loopback = new LoopbackNetwork();
        server.addHostTransport(loopback.open(UdpTransport.DEFAULT_PORT));
        final NetworkClient client = new NetworkClient(config, loopback.open(UdpTransport.EPHEMERAL_PORT), time);
        try
        {
            join(server, client);
        }
        catch (final IllegalStateException exception)
        {
            client.close();
            throw exception;
        }
        return client;
    }

    /** The server. */
    private final NetworkServer server;
    /** The host player's client. */
    private final NetworkClient client;
    /** The multicast lock of the platform, {@code null} if none. */
    private final MulticastLock lock;
    /** The server world of the level, {@code null} if none. */
    private ServerWorld serverWorld;
    /** The host's client world of the level, {@code null} if none. */
    private ClientWorld clientWorld;
    /** The epoch of the next level. */
    private int nextEpoch = ServerWorld.FIRST_EPOCH;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates the server and the host player's client, connects the client, and acquires the multicast lock of the
     * platform if it has one.
     *
     * @param serverConfig The configuration of the server (never {@code null}), from the {@code configure} method of
     *            the schema.
     * @param hostConfig The configuration of the host player's client (never {@code null}), from the {@code configure}
     *            method of the schema, with the same game types, its server address {@link #LOOPBACK_ADDRESS}.
     * @param transport The transport the other players reach (never {@code null}), owned by the host from now on.
     * @param time The time source of both sessions (never {@code null}), for example {@code System::nanoTime}.
     * @param platform The platform (never {@code null}), whose {@link MulticastLock} capability is held while the host
     *            serves.
     * @throws IllegalArgumentException If an argument is {@code null}, or the server address of the host's client is
     *             not {@link #LOOPBACK_ADDRESS}; the transport is then not owned.
     * @throws IllegalStateException If the server does not accept the host's client (configurations of different game
     *             ids, versions or content); the sessions are closed.
     */
    public Host(ServerConfig serverConfig,
                ClientConfig hostConfig,
                Transport transport,
                NetworkTime time,
                Platform platform)
    {
        if (serverConfig == null || hostConfig == null || transport == null)
        {
            throw new IllegalArgumentException(ERROR_MISSING);
        }
        if (time == null || platform == null)
        {
            throw new IllegalArgumentException(ERROR_MISSING);
        }
        if (!LOOPBACK_ADDRESS.equals(hostConfig.getServer()))
        {
            throw new IllegalArgumentException("Host client server address is not " + LOOPBACK_ADDRESS);
        }
        server = new NetworkServer(serverConfig, transport, time);
        try
        {
            client = connect(server, hostConfig, time);
        }
        catch (final IllegalArgumentException | IllegalStateException exception)
        {
            server.close();
            throw exception;
        }
        lock = platform.getCapability(MulticastLock.class);
        if (lock != null)
        {
            lock.acquire();
        }
    }

    /**
     * Starts a level: closes the worlds of the previous level, then creates the server world and the host's client
     * world of the two worlds with the next world epoch ({@link ServerWorld#FIRST_EPOCH} first, then one more at each
     * attach).
     *
     * @param serverWorld The world of the server (never {@code null}), its replication traits not registered yet.
     * @param serverSchema The schema of the server side (never {@code null}), whose {@code configure} method made the
     *            configuration of the server.
     * @param hostWorld The world of the host player's client (never {@code null}), its replication traits not
     *            registered yet.
     * @param hostSchema The schema of the client side (never {@code null}), of the same registrations.
     * @throws IllegalArgumentException If an argument is {@code null} or a schema did not make the configuration of its
     *             session.
     * @throws IllegalStateException If closed, if a world failed or is flushing, or if the epochs are exhausted.
     */
    public void attach(World serverWorld, ReplicationSchema serverSchema, World hostWorld, ReplicationSchema hostSchema)
    {
        checkOpen();
        if (nextEpoch == Integer.MAX_VALUE)
        {
            throw new IllegalStateException("World epochs exhausted");
        }
        detach();
        final ServerWorld createdServer = new ServerWorld(serverWorld, server, serverSchema, nextEpoch);
        try
        {
            clientWorld = new ClientWorld(hostWorld, client, hostSchema, nextEpoch);
        }
        catch (final IllegalArgumentException | IllegalStateException exception)
        {
            createdServer.close();
            throw exception;
        }
        this.serverWorld = createdServer;
        nextEpoch++;
    }

    /**
     * Ends the level: closes the server world and the host's client world, if attached. The sessions stay open, for a
     * lobby or the next level. Idempotent.
     */
    public void detach()
    {
        if (serverWorld != null)
        {
            serverWorld.close();
            clientWorld.close();
            serverWorld = null;
            clientWorld = null;
        }
    }

    /**
     * Runs one step: the server world, then the host's client world, or both sessions while no world is attached.
     *
     * @param stepSeconds The step duration, in seconds, as {@link World#update(double)} takes it.
     * @throws IllegalStateException If closed, or as {@link ServerWorld#update(double)} and
     *             {@link ClientWorld#update(double)}.
     * @throws IllegalArgumentException If the step duration is refused by a world.
     */
    public void update(double stepSeconds)
    {
        checkOpen();
        if (serverWorld == null)
        {
            server.update();
            client.update();
        }
        else
        {
            serverWorld.update(stepSeconds);
            clientWorld.update(stepSeconds);
        }
    }

    /**
     * Tells whether a level is attached.
     *
     * @return {@code true} between {@link #attach(World, ReplicationSchema, World, ReplicationSchema)} and
     *         {@link #detach()}.
     */
    public boolean isAttached()
    {
        return serverWorld != null;
    }

    /**
     * Returns the server world of the level.
     *
     * @return The server world, whose {@link ServerWorld#getEpoch()} the game sends to the other players.
     * @throws IllegalStateException If no level is attached.
     */
    public ServerWorld getServerWorld()
    {
        checkAttached();
        return serverWorld;
    }

    /**
     * Returns the host player's client world of the level.
     *
     * @return The client world.
     * @throws IllegalStateException If no level is attached.
     */
    public ClientWorld getClientWorld()
    {
        checkAttached();
        return clientWorld;
    }

    /**
     * Returns the server session: players, game messages to the other players, discovery answers.
     *
     * @return The server, owned by the host.
     */
    public NetworkServer getServer()
    {
        return server;
    }

    /**
     * Returns the host player's client session.
     *
     * @return The client, owned by the host.
     */
    public NetworkClient getClient()
    {
        return client;
    }

    /**
     * Returns the id of the host player: the first player of the session.
     *
     * @return The player id.
     */
    public int getPlayerId()
    {
        return client.getPlayerId();
    }

    /**
     * Closes the host: the worlds of the level, the host's client, then the server (the other players are told it shut
     * down), and releases the multicast lock. Idempotent.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            detach();
            client.close();
            server.close();
            if (lock != null)
            {
                lock.release();
            }
        }
    }

    /**
     * Checks that this host is open.
     *
     * @throws IllegalStateException If closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException("Host closed");
        }
    }

    /**
     * Checks that a level is attached.
     *
     * @throws IllegalStateException If none.
     */
    private void checkAttached()
    {
        if (serverWorld == null)
        {
            throw new IllegalStateException("No level attached");
        }
    }
}
