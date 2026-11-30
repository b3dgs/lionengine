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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Server session: accepts or refuses the clients that join it, keeps their connections alive, keeps the player list
 * of every client identical to its own, exchanges messages with them and ends them (REQ-NET-001, REQ-NET-003,
 * REQ-NET-004, REQ-NET-005, REQ-NET-006, REQ-NET-007, REQ-NET-008, REQ-NET-009, REQ-NET-012, REQ-NET-014, ADR-0039,
 * ADR-0103, ADR-0106, ADR-0108).
 *
 * <p>
 * The server owns its transports: the one given at construction (usually a {@link UdpTransport} on
 * {@link UdpTransport#DEFAULT_PORT}), those added with {@link #addTransport(Transport)} (another socket) and those
 * added with {@link #addHostTransport(Transport)} (a host adds the loopback transport its own client joins through,
 * whose players have the host flag); it answers each client through the transport its request came from. Time comes
 * from the {@link NetworkTime} given at construction.
 * </p>
 *
 * <ul>
 * <li>Joining: a connect request is checked in the order of {@link RejectReason}; the first failure is answered by
 * {@code CONNECT_REJECT} with its reason, kept for the timeout so that the same request (same address and nonce)
 * receives the same answer; an accepted request is answered by {@code CONNECT_ACCEPT} with the player id (from
 * {@code 1}, never reused), a random session token, the server tick, the step rate, the snapshot interval and the
 * server name, and a repeated request receives the same acceptance. One connection per address of a transport:
 * another request from the address of a connection is dropped ({@link DropCause#TOKEN}) until that connection ends;
 * the same address on two transports (two loopback networks) is two peers. A request of another
 * protocol version is refused with {@link RejectReason#PROTOCOL_MISMATCH}; a request shorter than 512 bytes (not
 * padded) is dropped.</li>
 * <li>Liveness: an empty {@code DATA} packet is sent to a connection when nothing was sent to it for 0.1 s; a
 * connection without any valid packet for the timeout ({@link ServerConfig#getTimeout()}) ends with
 * {@link DisconnectReason#TIMEOUT}, sent three times; a {@code DISCONNECT} of a client ends its connection.</li>
 * <li>Players ({@link #getPlayers()}): each accepted client is a player, removed when its connection ends; every change
 * (joined, left with its reason, renamed, property set or removed) is sent reliably to every client in the order the
 * server makes it, then reported to the {@link PlayerListener}s of the server; the round trips are sent to every client
 * once per second. Administration: {@link #kick(int, String)}, {@link #setJoinable(boolean)},
 * {@link #setServerName(String)}, {@link #setProperty(int, String, String)}, {@link #removeProperty(int, String)};
 * the requests of the players are checked like a join for a name, by the {@link PropertyValidator} for a
 * property.</li>
 * <li>Messages (package-private until the game messages): reliable messages delivered once and in order, resent at
 * most every 0.1 s until acknowledged, at most 256 in flight and 1,024 queued per connection, beyond which the
 * connection ends with {@link DisconnectReason#OVERFLOW}; unreliable messages on streams, newest wins; both
 * fragmented to the datagram size of the connection. A client that breaks the order of the reliable fragments is
 * ended with {@link DisconnectReason#PROTOCOL_ERROR}.</li>
 * <li>Checks: a packet whose sender has no connection ({@link DropCause#ADDRESS}), whose token is not the one of the
 * connection ({@link DropCause#TOKEN}), or otherwise invalid is dropped and counted, per connection in
 * {@link #getStats(int)}, or in {@link #getDrops(DropCause)} for a sender without a connection.</li>
 * </ul>
 *
 * <p>
 * Driving: the game calls {@link #update()} once per step on the runtime thread; it polls every transport, processes
 * the received packets, then sends what is due; nothing blocks and no thread is started. In steady state (connected
 * clients exchanging keepalives and unreliable messages, the round trips broadcast) it allocates nothing. Not
 * thread-safe. {@link #close()} sends {@link DisconnectReason#SERVER_SHUTDOWN} three times to every connection and
 * closes the transports.
 * </p>
 *
 * @since 11.0.0
 */
public final class NetworkServer implements AutoCloseable
{
    /** Error message of a missing argument. */
    private static final String ERROR_NULL = "Missing argument";
    /** Error message of a closed session. */
    private static final String ERROR_CLOSED = "Server closed";
    /** No text. */
    private static final String NO_TEXT = "";
    /** Error message of an unknown player. */
    private static final String ERROR_PLAYER = "No connected player with id ";

    /** Transports, the first one given at construction. */
    private final List<Transport> transports = new ArrayList<>();
    /** Transports whose players have the host flag. */
    private final Set<Transport> hostTransports = new HashSet<>();
    /** Connections, in acceptance order. */
    private final Connections connections;
    /** Connections by address, one map per transport, in the order of {@link #transports}. */
    private final List<Map<NetAddress, Connection>> addresses = new ArrayList<>();
    /** Buffers of the packets. */
    private final PacketBuffers buffers = new PacketBuffers();
    /** Holder of a received {@code DISCONNECT}. */
    private final SessionPacket packet = new SessionPacket();
    /** Channels of the connections. */
    private final Channels channels = new Channels(buffers);
    /** Packets dropped from senders without a connection, by cause ordinal. */
    private final int[] drops = new int[DropCause.values().length];
    /** Configuration. */
    private final ServerConfig config;
    /** Time source. */
    private final NetworkTime time;
    /** Source of the session tokens. */
    private final TokenSource tokens;
    /** Join decisions. */
    private final Admission admission;
    /** Players. */
    private final ServerPlayers players;
    /** Timeout, in nanoseconds. */
    private final long timeout;
    /** Id of the next accepted player. */
    private int nextPlayerId = 1;
    /** Server tick, sent at the acceptance. */
    private int tick;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates a server listening on a transport, with session tokens from {@link java.security.SecureRandom}.
     *
     * @param config The configuration (never {@code null}).
     * @param transport The transport (never {@code null}), owned by the server from now on.
     * @param time The time source (never {@code null}), for example {@code System::nanoTime}.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public NetworkServer(ServerConfig config, Transport transport, NetworkTime time)
    {
        this(config, transport, time, TokenSource.secure());
    }

    /**
     * Creates a server with a source of session tokens, for the tests of this package.
     *
     * @param config The configuration (never {@code null}).
     * @param transport The transport (never {@code null}), owned by the server from now on.
     * @param time The time source (never {@code null}).
     * @param tokens The source of the session tokens (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    NetworkServer(ServerConfig config, Transport transport, NetworkTime time, TokenSource tokens)
    {
        if (config == null || transport == null || time == null || tokens == null)
        {
            throw new IllegalArgumentException(ERROR_NULL);
        }
        this.config = config;
        this.time = time;
        this.tokens = tokens;
        admission = new Admission(config);
        connections = new Connections(config.getMaxPlayers());
        players = new ServerPlayers(connections, config.getServerName());
        channels.setListener(players);
        timeout = Protocol.nanos(config.getTimeout());
        transports.add(transport);
        addresses.add(new HashMap<>());
    }

    /**
     * Adds a transport the server listens on too, for example the loopback transport of a host's own client; the
     * server answers each client through the transport its request came from.
     *
     * @param transport The transport (never {@code null}), not added yet, owned by the server from now on.
     * @throws IllegalArgumentException If {@code null} or already added.
     * @throws IllegalStateException If the server is closed.
     */
    public void addTransport(Transport transport)
    {
        checkOpen();
        if (transport == null || indexOf(transport) >= 0)
        {
            throw new IllegalArgumentException("Transport missing or already added");
        }
        transports.add(transport);
        addresses.add(new HashMap<>());
    }

    /**
     * Adds a transport the server listens on too, whose players have the host flag: the loopback transport of a host's
     * own client. Nothing a client sends gives the flag, so that a remote client cannot claim it.
     *
     * @param transport The transport (never {@code null}), not added yet, owned by the server from now on.
     * @throws IllegalArgumentException If {@code null} or already added.
     * @throws IllegalStateException If the server is closed.
     */
    public void addHostTransport(Transport transport)
    {
        addTransport(transport);
        hostTransports.add(transport);
    }

    /**
     * Returns the player list, the same on every client.
     *
     * @return The list, owned by the server, updated in place.
     */
    public PlayerList getPlayers()
    {
        return players.getList();
    }

    /**
     * Registers a player listener, called after those registered before it.
     *
     * @param listener The listener, not registered yet.
     * @throws IllegalArgumentException If {@code null} or already registered.
     */
    public void addPlayerListener(PlayerListener listener)
    {
        players.getListeners().add(listener);
    }

    /**
     * Unregisters a player listener.
     *
     * @param listener A registered listener.
     * @throws IllegalArgumentException If not registered, {@code null} included.
     */
    public void removePlayerListener(PlayerListener listener)
    {
        players.getListeners().remove(listener);
    }

    /**
     * Sets the property validator, asked for every property change a player requests.
     *
     * @param validator The validator, or {@code null} (the default) to accept every valid request.
     */
    public void setPropertyValidator(PropertyValidator validator)
    {
        players.setValidator(validator);
    }

    /**
     * Sets a property of a player, sent to every client and reported to the player listeners at once; nothing if the
     * property already has this value. Not checked by the {@link PropertyValidator}.
     *
     * @param playerId The player id.
     * @param key The key, matching {@code [a-z][a-z0-9_-]*} with at most {@value PlayerInfo#MAX_KEY_LENGTH} characters.
     * @param value The value, at most {@value PlayerInfo#MAX_VALUE_LENGTH} UTF-16 code units without unpaired
     *            surrogate (may be empty).
     * @throws IllegalArgumentException If no connected player has this id, the key or the value is invalid, or the
     *             key is new and the player already has {@value PlayerInfo#MAX_PROPERTIES} properties.
     * @throws IllegalStateException If the server is closed.
     */
    public void setProperty(int playerId, String key, String value)
    {
        players.setProperty(connection(playerId), key, value);
        players.flush();
    }

    /**
     * Removes a property of a player, sent to every client and reported to the player listeners at once; nothing if
     * the player has no such property.
     *
     * @param playerId The player id.
     * @param key The key, matching {@code [a-z][a-z0-9_-]*} with at most {@value PlayerInfo#MAX_KEY_LENGTH} characters.
     * @throws IllegalArgumentException If no connected player has this id or the key is invalid.
     * @throws IllegalStateException If the server is closed.
     */
    public void removeProperty(int playerId, String key)
    {
        players.removeProperty(connection(playerId), key);
        players.flush();
    }

    /**
     * Kicks a player: sends {@link DisconnectReason#KICKED} with the text three times to it, removes it, sends its
     * left message with the reason and the text to the other clients, and reports it to the player listeners at once.
     *
     * @param playerId The player id.
     * @param text The text (empty for none), at most 128 characters without unpaired surrogate.
     * @throws IllegalArgumentException If no connected player has this id, or the text is {@code null}, too long or
     *             holds an unpaired surrogate.
     * @throws IllegalStateException If the server is closed.
     */
    public void kick(int playerId, String text)
    {
        checkOpen();
        if (text == null || text.length() > Protocol.MAX_TEXT || NetWriter.utf8Bytes(text) < 0L)
        {
            throw new IllegalArgumentException("Kick text missing, over 128 characters or with an unpaired surrogate");
        }
        final Connection connection = connection(playerId);
        connection.sendDisconnect(buffers, DisconnectReason.KICKED, text, time.nanoTime());
        remove(connection);
        players.leave(connection, DisconnectReason.KICKED, text);
        players.flush();
    }

    /**
     * Sets the name of the server, sent to every client ({@link NetworkClient#getServerName()}) and to the clients
     * accepted later; nothing if it is the same.
     *
     * @param name The name, with the rules of a player name: 1 to {@value ServerConfig#MAX_NAME_LENGTH} UTF-16 code
     *            units after trimming, without control character; kept trimmed.
     * @throws IllegalArgumentException If the name is invalid.
     * @throws IllegalStateException If the server is closed.
     */
    public void setServerName(String name)
    {
        checkOpen();
        players.setServerName(name);
    }

    /**
     * Returns the name of the server.
     *
     * @return The name, from the configuration until {@link #setServerName(String)}.
     */
    public String getServerName()
    {
        return players.getServerName();
    }

    /**
     * Sets the authenticator, asked for every request that passes the other checks.
     *
     * @param authenticator The authenticator, or {@code null} (the default) to accept every such request.
     */
    public void setAuthenticator(Authenticator authenticator)
    {
        admission.setAuthenticator(authenticator);
    }

    /**
     * Opens or closes joining: when closed, new requests are refused with {@link RejectReason#NOT_JOINABLE}; the
     * connected players stay.
     *
     * @param joinable {@code true} to accept new players (the default).
     */
    public void setJoinable(boolean joinable)
    {
        admission.setJoinable(joinable);
    }

    /**
     * Tells whether joining is open.
     *
     * @return {@code true} if new players are accepted.
     */
    public boolean isJoinable()
    {
        return admission.isJoinable();
    }

    /**
     * Sets the server tick, sent to each client at its acceptance; {@code multiplayer} sets it every step, a game
     * without ticks leaves it at {@code 0}.
     *
     * @param tick The tick.
     */
    public void setTick(int tick)
    {
        this.tick = tick;
    }

    /**
     * Returns the server tick.
     *
     * @return The tick, {@code 0} until set.
     */
    public int getTick()
    {
        return tick;
    }

    /**
     * Returns the configuration.
     *
     * @return The configuration.
     */
    public ServerConfig getConfig()
    {
        return config;
    }

    /**
     * Returns the number of connected players.
     *
     * @return The number of accepted connections not ended yet.
     */
    public int getConnectionCount()
    {
        return connections.size();
    }

    /**
     * Returns the measurements of the connection of a player, without allocation.
     *
     * @param playerId The player id.
     * @return The measurements, updated in place while the player is connected, or {@code null} if no connected player
     *         has this id.
     */
    public ConnectionStats getStats(int playerId)
    {
        final Connection connection = find(playerId);
        ConnectionStats stats = null;
        if (connection != null)
        {
            stats = connection.getStats();
        }
        return stats;
    }

    /**
     * Returns the packets dropped from senders without a connection.
     *
     * @param cause The cause (never {@code null}).
     * @return The count since the creation; the drops of a connected sender are in its {@link #getStats(int)}.
     * @throws IllegalArgumentException If {@code cause} is {@code null}.
     */
    public int getDrops(DropCause cause)
    {
        if (cause == null)
        {
            throw new IllegalArgumentException(ERROR_NULL);
        }
        return drops[cause.ordinal()];
    }

    /**
     * Sets the listener of the messages, called during {@link #update()}.
     *
     * @param listener The listener, or {@code null} to drop the messages.
     */
    void setChannelListener(ChannelListener listener)
    {
        players.setGameListener(listener);
    }

    /**
     * Queues a reliable message for a player, sent by the next updates until acknowledged; discarded once the queue of
     * the player overflowed (the next update ends its connection with {@link DisconnectReason#OVERFLOW}).
     *
     * @param playerId The player id.
     * @param message The writer of the message (never {@code null}), copied, at most 65,536 bytes.
     * @throws IllegalArgumentException If no connected player has this id, or the message is {@code null} or too
     *             large.
     * @throws IllegalStateException If the server is closed.
     */
    void sendReliable(int playerId, NetWriter message)
    {
        connection(playerId).sendReliable(message);
    }

    /**
     * Queues an unreliable message for a player, sent once by the next update with the next sequence of its stream.
     *
     * @param playerId The player id.
     * @param stream The stream id, in {@code [0, 254]} (stream {@value Protocol#SESSION_STREAM} is the session's).
     * @param message The writer of the message (never {@code null}), copied, at most 255 fragments of the connection.
     * @throws IllegalArgumentException If no connected player has this id, the stream is out of range, or the message
     *             is {@code null} or too large.
     * @throws IllegalStateException If the server is closed.
     */
    void sendUnreliable(int playerId, int stream, NetWriter message)
    {
        connection(playerId).sendUnreliable(stream, message);
    }

    /**
     * Polls every transport and processes the received packets (joins, data, leaves), then ends the silent connections
     * and sends the keepalives due. Once per step, on the runtime thread.
     *
     * @throws IllegalStateException If the server is closed, or if the authenticator or the property validator returns
     *             a refusal text longer than 128 characters.
     * @throws IllegalArgumentException If the authenticator or the property validator returns a refusal text with an
     *             unpaired surrogate.
     * @throws NetworkException If a socket fails while receiving.
     */
    public void update()
    {
        checkOpen();
        final long now = time.nanoTime();
        for (int i = 0; !closed && i < transports.size(); i++)
        {
            poll(i, now);
        }
        if (!closed)
        {
            maintain(now);
            admission.expire(now);
        }
        if (!closed)
        {
            players.flush();
        }
    }

    /**
     * Sends {@link DisconnectReason#SERVER_SHUTDOWN} three times to every connection, then closes every transport and
     * reports every player left with {@link DisconnectReason#SERVER_SHUTDOWN} to the player listeners; the messages not
     * sent are dropped, and a listener that closes the server stops the delivery. Idempotent.
     *
     * @throws NetworkException If a transport cannot be closed; every transport is closed all the same, the first
     *             failure thrown with the others suppressed.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            channels.stop();
            final long now = time.nanoTime();
            for (int i = 0; i < connections.size(); i++)
            {
                connections.get(i).sendDisconnect(buffers, DisconnectReason.SERVER_SHUTDOWN, NO_TEXT, now);
            }
            connections.clear();
            for (int i = 0; i < addresses.size(); i++)
            {
                addresses.get(i).clear();
            }
            players.shutdown();
            try
            {
                TransportChecks.closeAll(transports);
            }
            finally
            {
                players.flush();
            }
        }
    }

    /**
     * Polls a transport until it has no datagram left or the server is closed.
     *
     * @param index The index of the transport.
     * @param now The current time, in nanoseconds.
     */
    private void poll(int index, long now)
    {
        final Transport transport = transports.get(index);
        NetAddress sender = transport.poll(buffers.getReader());
        while (sender != null)
        {
            receive(index, sender, now);
            if (!closed)
            {
                players.flush();
            }
            sender = next(transport);
        }
    }

    /**
     * Polls the next datagram of a transport, unless the server closed.
     *
     * @param transport The transport.
     * @return The sender of the datagram loaded in the reader, or {@code null} if none or closed.
     */
    private NetAddress next(Transport transport)
    {
        NetAddress sender = null;
        if (!closed)
        {
            sender = transport.poll(buffers.getReader());
        }
        return sender;
    }

    /**
     * Processes a received datagram.
     *
     * @param index The index of the transport it came from.
     * @param sender Its sender.
     * @param now The current time, in nanoseconds.
     */
    private void receive(int index, NetAddress sender, long now)
    {
        final Connection connection = addresses.get(index).get(sender);
        if (connection != null)
        {
            connection.getStats().received(buffers.getReader().getSize());
        }
        DropCause cause = buffers.open();
        if (cause == null)
        {
            cause = process(index, sender, connection, now);
        }
        else if (cause == DropCause.CHECKSUM && buffers.isForeignRequest())
        {
            transports.get(index).send(SessionPacket.writeForeignReject(buffers), sender);
            cause = null;
        }
        if (cause != null)
        {
            drop(connection, cause);
        }
    }

    /**
     * Processes an opened packet by type.
     *
     * @param index The index of the transport it came from.
     * @param sender Its sender.
     * @param connection The connection of the sender, or {@code null}.
     * @param now The current time, in nanoseconds.
     * @return {@code null} if processed, otherwise the cause of its drop.
     */
    private DropCause process(int index, NetAddress sender, Connection connection, long now)
    {
        final DropCause cause;
        switch (buffers.getHeader().getType())
        {
            case CONNECT_REQUEST -> cause = request(index, sender, connection, now);
            case DATA -> cause = data(connection, now);
            case DISCONNECT -> cause = disconnect(connection, now);
            default -> cause = DropCause.UNEXPECTED;
        }
        return cause;
    }

    /**
     * Processes a connect request.
     *
     * @param index The index of the transport it came from.
     * @param sender Its sender.
     * @param connection The connection of the sender, or {@code null}.
     * @param now The current time, in nanoseconds.
     * @return {@code null} if answered, otherwise the cause of its drop.
     */
    private DropCause request(int index, NetAddress sender, Connection connection, long now)
    {
        DropCause cause = null;
        if (buffers.getReader().getSize() < Protocol.MIN_REQUEST)
        {
            cause = DropCause.MALFORMED;
        }
        else if (buffers.getHeader().getToken() != 0L)
        {
            cause = DropCause.TOKEN;
        }
        else
        {
            if (!admission.read(buffers.getReader()))
            {
                cause = DropCause.MALFORMED;
            }
            else if (connection == null)
            {
                join(index, sender, now);
            }
            else
            {
                cause = repeat(connection, admission.getNonce(), now);
            }
        }
        return cause;
    }

    /**
     * Answers the request of an address without connection: the kept refusal for the same nonce, otherwise the checks.
     *
     * @param index The index of the transport it came from.
     * @param sender Its sender.
     * @param now The current time, in nanoseconds.
     */
    private void join(int index, NetAddress sender, long now)
    {
        if (admission.admit(sender, connections, now))
        {
            accept(index, sender, now);
        }
        else
        {
            final NetWriter writer = buffers.beginJoin(PacketType.CONNECT_REJECT);
            admission.writeRejection(writer);
            buffers.seal();
            transports.get(index).send(writer, sender);
        }
    }

    /**
     * Accepts a request: creates its connection and answers it.
     *
     * @param index The index of the transport it came from.
     * @param sender Its sender.
     * @param now The current time, in nanoseconds.
     */
    private void accept(int index, NetAddress sender, long now)
    {
        admission.forget(sender);
        final Connection connection = new Connection();
        connection.start(transports.get(index), sender, now);
        connection.setPayload(buffers.getReader().getSize());
        connection.setNonce(admission.getNonce());
        connection.accept(nextPlayerId, drawToken(), tick);
        nextPlayerId++;
        connection.getStats().attempt();
        connection.getStats().received(buffers.getReader().getSize());
        connections.add(connection);
        addresses.get(index).put(sender, connection);
        sendAccept(connection, now);
        players.join(connection, admission.getAdmittedName(), hostTransports.contains(transports.get(index)));
    }

    /**
     * Answers a request from the address of a connection: the same acceptance for the same nonce.
     *
     * @param connection The connection.
     * @param nonce The nonce of the request.
     * @param now The current time, in nanoseconds.
     * @return {@code null} if answered, {@link DropCause#TOKEN} for another nonce.
     */
    private DropCause repeat(Connection connection, long nonce, long now)
    {
        DropCause cause = null;
        if (nonce == connection.getNonce())
        {
            connection.getStats().attempt();
            connection.touch(now);
            sendAccept(connection, now);
        }
        else
        {
            cause = DropCause.TOKEN;
        }
        return cause;
    }

    /**
     * Sends the acceptance of a connection.
     *
     * @param connection The connection.
     * @param now The current time, in nanoseconds.
     */
    private void sendAccept(Connection connection, long now)
    {
        final NetWriter writer = buffers.beginJoin(PacketType.CONNECT_ACCEPT);
        SessionPacket.writeAccept(writer, connection, config, players.getServerName());
        buffers.seal();
        connection.send(buffers.getWriter(), now);
    }

    /**
     * Processes a {@code DATA} packet: token, entries, sequence and acknowledgements, then its messages.
     *
     * @param connection The connection of the sender, or {@code null}.
     * @param now The current time, in nanoseconds.
     * @return {@code null} if processed, otherwise the cause of its drop.
     */
    private DropCause data(Connection connection, long now)
    {
        DropCause cause = DropCause.ADDRESS;
        if (connection != null)
        {
            cause = connection.checkToken(buffers.getHeader());
            if (cause == null)
            {
                cause = channels.read(buffers.getReader(), connection);
            }
            if (cause == null)
            {
                cause = connection.receive(buffers.getHeader(), now);
            }
            if (cause == null)
            {
                deliver(connection, now);
            }
        }
        return cause;
    }

    /**
     * Delivers the messages of a {@code DATA} packet; ends the connection of a client that broke the protocol (the
     * order of the reliable fragments or a session message), or acknowledges at once when many packets came without
     * one sent back; nothing more once the connection ended during the delivery (a listener kicked the player).
     *
     * @param connection The connection of the sender.
     * @param now The current time, in nanoseconds.
     */
    private void deliver(Connection connection, long now)
    {
        final boolean delivered = channels.deliver(connection,
                                                   connection.getPlayerId(),
                                                   buffers.getReader().getBuffer(),
                                                   now);
        final boolean open = !closed && !connection.isEnded();
        if (open && (!delivered || connection.isBroken()))
        {
            connection.sendDisconnect(buffers, DisconnectReason.PROTOCOL_ERROR, NO_TEXT, now);
            remove(connection);
            players.leave(connection, DisconnectReason.PROTOCOL_ERROR, NO_TEXT);
        }
        else if (open && connection.isAckRequired())
        {
            connection.acknowledge(buffers, now);
        }
    }

    /**
     * Processes a {@code DISCONNECT} packet: ends the connection of its sender.
     *
     * @param connection The connection of the sender, or {@code null}.
     * @param now The current time, in nanoseconds.
     * @return {@code null} if processed, otherwise the cause of its drop.
     */
    private DropCause disconnect(Connection connection, long now)
    {
        DropCause cause = DropCause.ADDRESS;
        if (connection != null)
        {
            cause = connection.checkToken(buffers.getHeader());
            if (cause == null)
            {
                cause = packet.readDisconnect(buffers.getReader());
            }
            if (cause == null)
            {
                cause = connection.receive(buffers.getHeader(), now);
            }
            if (cause == null)
            {
                remove(connection);
                players.leave(connection, packet.getDisconnectReason(), packet.getText());
            }
        }
        return cause;
    }

    /**
     * Ends the silent and overflowed connections, sends what is due to the others and measures the byte rates.
     *
     * @param now The current time, in nanoseconds.
     */
    private void maintain(long now)
    {
        players.broadcastRoundTrips(now);
        for (int i = connections.size() - 1; i >= 0; i--)
        {
            final Connection connection = connections.get(i);
            if (connection.isSilent(now, timeout))
            {
                connection.sendDisconnect(buffers, DisconnectReason.TIMEOUT, NO_TEXT, now);
                remove(connection);
                players.leave(connection, DisconnectReason.TIMEOUT, NO_TEXT);
            }
            else if (connection.isOverflowed())
            {
                connection.sendDisconnect(buffers, DisconnectReason.OVERFLOW, NO_TEXT, now);
                remove(connection);
                players.leave(connection, DisconnectReason.OVERFLOW, NO_TEXT);
            }
            else
            {
                channels.flush(connection, now);
                connection.getStats().measureRates(now);
            }
        }
    }

    /**
     * Removes a connection, marked ended; the caller then removes its player with
     * {@link ServerPlayers#leave(Connection, DisconnectReason, String)}.
     *
     * @param connection The connection.
     */
    private void remove(Connection connection)
    {
        connections.remove(connection);
        addresses.get(indexOf(connection.getTransport())).remove(connection.getPeer());
        connection.end();
    }

    /**
     * Finds the connection of a player.
     *
     * @param playerId The player id.
     * @return The connection, or {@code null} if no connected player has this id.
     */
    private Connection find(int playerId)
    {
        Connection found = null;
        for (int i = 0; found == null && i < connections.size(); i++)
        {
            final Connection connection = connections.get(i);
            if (connection.getPlayerId() == playerId)
            {
                found = connection;
            }
        }
        return found;
    }

    /**
     * Returns the connection of a player, to send to it.
     *
     * @param playerId The player id.
     * @return The connection.
     * @throws IllegalStateException If the server is closed.
     * @throws IllegalArgumentException If no connected player has this id.
     */
    private Connection connection(int playerId)
    {
        checkOpen();
        final Connection connection = find(playerId);
        if (connection == null)
        {
            throw new IllegalArgumentException(ERROR_PLAYER + playerId);
        }
        return connection;
    }

    /**
     * Finds a transport.
     *
     * @param transport The transport.
     * @return Its index, or {@code -1} if not added.
     */
    private int indexOf(Transport transport)
    {
        int index = -1;
        for (int i = 0; index < 0 && i < transports.size(); i++)
        {
            if (transports.get(i) == transport)
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Counts a dropped packet.
     *
     * @param connection The connection of its sender, or {@code null}.
     * @param cause The cause.
     */
    private void drop(Connection connection, DropCause cause)
    {
        if (connection == null)
        {
            drops[cause.ordinal()]++;
        }
        else
        {
            connection.getStats().drop(cause);
        }
    }

    /**
     * Draws a session token: not {@code 0}, not the token of another connection.
     *
     * @return The token.
     */
    private long drawToken()
    {
        long token = tokens.nextLong();
        while (token == 0L || isLive(token))
        {
            token = tokens.nextLong();
        }
        return token;
    }

    /**
     * Checks whether a token belongs to a connection.
     *
     * @param token The token.
     * @return {@code true} if a connection has it.
     */
    private boolean isLive(long token)
    {
        boolean live = false;
        for (int i = 0; !live && i < connections.size(); i++)
        {
            live = connections.get(i).getToken() == token;
        }
        return live;
    }

    /**
     * Checks that the server is open.
     *
     * @throws IllegalStateException If closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED);
        }
    }
}
