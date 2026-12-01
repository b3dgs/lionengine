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
 * of every client identical to its own, relays their chat, exchanges game messages with them, ends them, and tells its
 * information to whoever asks (REQ-NET-001, REQ-NET-003, REQ-NET-004, REQ-NET-005, REQ-NET-006, REQ-NET-007,
 * REQ-NET-008, REQ-NET-009, REQ-NET-010, REQ-NET-011, REQ-NET-012, REQ-NET-013, REQ-NET-014, ADR-0039, ADR-0103,
 * ADR-0106, ADR-0108, ADR-0109, ADR-0110).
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
 * <li>Chat: a message of a player passes the rate limit of the player (a burst of 5, then 1 per second; an excess
 * message is dropped and its sender told, {@link ChatListener#onChatLimited(int, String)}), then the
 * {@link ChatFilter}, then reaches every client when it is for everyone, otherwise its target and its sender, with the
 * server tick of {@link #setTick(int)}; the server sends its own with {@link #sendChat(int, String)}. The
 * {@link ChatListener}s of the server receive every message it relays.</li>
 * <li>Game messages: the {@link MessageType}s of {@link ServerConfig#withMessageTypes(MessageType...)}, sent to one
 * player, to every player or to every player but one, and received from the clients by the {@link MessageListener}s of
 * their type. Reliable messages arrive once and in order among the player events, resent at most every 0.1 s until
 * acknowledged, at most 1,024 queued per connection (fragments included), beyond which the connection ends with
 * {@link DisconnectReason#OVERFLOW}; unreliable messages arrive at most once, a message older than the last one
 * delivered of its type being dropped. A client that sends an invalid message (a reader failed or bytes left after the
 * codec, an unknown type), or breaks the order of the reliable fragments, is ended with
 * {@link DisconnectReason#PROTOCOL_ERROR}.</li>
 * <li>Information ({@link ServerInfo}): an information request of a {@link Discovery}, padded to 512 bytes, from any
 * address and through any transport of the server, is answered through that transport with the server name, the game
 * id and version, the content hash, the protocol version, the number of players, the maximum and the joinable state,
 * in at most 512 bytes; a request of another protocol version is answered too, sealed with its version. At most one
 * answer per address every 0.1 s, a request over this limit being dropped ({@link DropCause#LIMIT}). On Android, a
 * hosting device receives the broadcast requests only while it holds the Wi-Fi multicast lock, a capability of the
 * platform that the game acquires while the server runs ({@code com.b3dgs.lionengine.platform.MulticastLock}).</li>
 * <li>Checks: a packet whose sender has no connection ({@link DropCause#ADDRESS}), whose token is not the one of the
 * connection ({@link DropCause#TOKEN}), or otherwise invalid is dropped and counted, per connection in
 * {@link #getStats(int)}, or in {@link #getDrops(DropCause)} for a sender without a connection.</li>
 * </ul>
 *
 * <p>
 * Driving: the game calls {@link #update()} once per step on the runtime thread; it polls every transport, processes
 * the received packets, then sends what is due; nothing blocks and no thread is started. In steady state (connected
 * clients exchanging keepalives and unreliable game messages whose codec allocates nothing, the round trips broadcast)
 * it allocates nothing. Not thread-safe. {@link #close()} sends {@link DisconnectReason#SERVER_SHUTDOWN} three times
 * to every connection and closes the transports.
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
    /** Channels of the connections. */
    private final Channels channels = new Channels(buffers);
    /** Packets dropped from senders without a connection, by cause ordinal. */
    private final int[] drops = new int[DropCause.values().length];
    /** Configuration. */
    private final ServerConfig config;
    /** Time source. */
    private final NetworkTime time;
    /** Players. */
    private final ServerPlayers players;
    /** Joins. */
    private final ServerJoins joins;
    /** Timeout, in nanoseconds. */
    private final long timeout;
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
        if (config == null || transport == null || time == null)
        {
            throw new IllegalArgumentException(ERROR_NULL);
        }
        this.config = config;
        this.time = time;
        connections = new Connections(config.getMaxPlayers());
        players = new ServerPlayers(connections, config.getServerName(), config.getMessageTypes());
        joins = new ServerJoins(config, buffers, connections, players, TokenSource.secure());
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
     * Registers a listener of a game message type, called after those registered before it for this type.
     *
     * @param <T> The message type.
     * @param type The type, registered in the configuration.
     * @param listener The listener, not registered yet for this type.
     * @throws IllegalArgumentException If an argument is {@code null}, the type is not registered in the configuration,
     *             or the listener is already registered for it.
     */
    public <T> void addMessageListener(MessageType<T> type, MessageListener<T> listener)
    {
        players.getMessages().addListener(type, listener);
    }

    /**
     * Unregisters a listener of a game message type.
     *
     * @param <T> The message type.
     * @param type The type, registered in the configuration.
     * @param listener A listener registered for this type.
     * @throws IllegalArgumentException If the type is not registered in the configuration, or the listener is not
     *             registered for it ({@code null} included).
     */
    public <T> void removeMessageListener(MessageType<T> type, MessageListener<T> listener)
    {
        players.getMessages().removeListener(type, listener);
    }

    /**
     * Sends a game message to a player: the codec writes it at once, the next {@link #update()} sends it.
     *
     * @param <T> The message type.
     * @param playerId The player id.
     * @param type The type, registered in the configuration.
     * @param message The message (never {@code null}): at most 65,536 bytes written by the codec for a reliable type,
     *            at most the datagram size of the connection less 27 bytes for an unreliable one (1,173 at the
     *            default 1,200).
     * @throws IllegalArgumentException If no connected player has this id, an argument is {@code null}, the type is
     *             not registered in the configuration, or the message is too large.
     * @throws IllegalStateException If the server is closed.
     */
    public <T> void send(int playerId, MessageType<T> type, T message)
    {
        players.send(connection(playerId), type, message);
    }

    /**
     * Sends a game message to every connected player: the codec writes it once, the next {@link #update()} sends it;
     * nothing is sent if it is too large for one of them.
     *
     * @param <T> The message type.
     * @param type The type, registered in the configuration.
     * @param message The message (never {@code null}), with the limits of {@link #send(int, MessageType, Object)}
     *            for every player.
     * @throws IllegalArgumentException If an argument is {@code null}, the type is not registered in the configuration,
     *             or the message is too large for a player.
     * @throws IllegalStateException If the server is closed.
     */
    public <T> void sendToAll(MessageType<T> type, T message)
    {
        checkOpen();
        players.sendToAll(type, message, PlayerInfo.SERVER_ID);
    }

    /**
     * Sends a game message to every connected player but one, for example to relay the message of a player to the
     * others: the codec writes it once, the next {@link #update()} sends it; nothing is sent if it is too large for
     * one of them.
     *
     * @param <T> The message type.
     * @param playerId The id of the player excluded, connected or not.
     * @param type The type, registered in the configuration.
     * @param message The message (never {@code null}), with the limits of {@link #send(int, MessageType, Object)}
     *            for every target.
     * @throws IllegalArgumentException If an argument is {@code null}, the type is not registered in the configuration,
     *             or the message is too large for a target.
     * @throws IllegalStateException If the server is closed.
     */
    public <T> void sendToAllExcept(int playerId, MessageType<T> type, T message)
    {
        checkOpen();
        players.sendToAll(type, message, playerId);
    }

    /**
     * Registers a chat listener, called after those registered before it.
     *
     * @param listener The listener, not registered yet.
     * @throws IllegalArgumentException If {@code null} or already registered.
     */
    public void addChatListener(ChatListener listener)
    {
        players.getListeners().add(listener);
    }

    /**
     * Unregisters a chat listener.
     *
     * @param listener A registered listener.
     * @throws IllegalArgumentException If not registered, {@code null} included.
     */
    public void removeChatListener(ChatListener listener)
    {
        players.getListeners().remove(listener);
    }

    /**
     * Sets the chat filter, asked for every message of a player that passed the rate limit and whose target is
     * connected.
     *
     * @param filter The filter, or {@code null} (the default) to relay the messages unchanged.
     */
    public void setChatFilter(ChatFilter filter)
    {
        players.getChat().setFilter(filter);
    }

    /**
     * Sends a chat message of the server (sender {@value PlayerInfo#SERVER_ID}, the server name), neither filtered nor
     * limited, with the current tick; reported to the chat listeners of the server at once.
     *
     * @param targetId The target: {@link ChatMessage#EVERYONE}, or the id of a connected player.
     * @param text The text, 1 to {@value ChatMessage#MAX_LENGTH} UTF-16 code units without control character or
     *            unpaired surrogate.
     * @throws IllegalArgumentException If the text is invalid, or the target is neither everyone nor a connected
     *             player.
     * @throws IllegalStateException If the server is closed.
     */
    public void sendChat(int targetId, String text)
    {
        checkOpen();
        players.getChat().send(players.getServerName(), targetId, text);
        players.flush();
    }

    /**
     * Sets the authenticator, asked for every request that passes the other checks.
     *
     * @param authenticator The authenticator, or {@code null} (the default) to accept every such request.
     */
    public void setAuthenticator(Authenticator authenticator)
    {
        joins.getAdmission().setAuthenticator(authenticator);
    }

    /**
     * Opens or closes joining: when closed, new requests are refused with {@link RejectReason#NOT_JOINABLE}; the
     * connected players stay.
     *
     * @param joinable {@code true} to accept new players (the default).
     */
    public void setJoinable(boolean joinable)
    {
        joins.getAdmission().setJoinable(joinable);
    }

    /**
     * Tells whether joining is open.
     *
     * @return {@code true} if new players are accepted.
     */
    public boolean isJoinable()
    {
        return joins.getAdmission().isJoinable();
    }

    /**
     * Sets the server tick, sent to each client at its acceptance and carried by the chat messages relayed from now
     * on; {@code multiplayer} sets it every step, a game without ticks leaves it at {@code 0}.
     *
     * @param tick The tick.
     */
    public void setTick(int tick)
    {
        joins.setTick(tick);
        players.getChat().setTick(tick);
    }

    /**
     * Returns the server tick.
     *
     * @return The tick, {@code 0} until set.
     */
    public int getTick()
    {
        return joins.getTick();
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
        final Connection connection = connections.find(playerId);
        ConnectionStats stats = null;
        if (connection != null)
        {
            stats = connection.getStats();
        }
        return stats;
    }

    /**
     * Returns the largest unreliable game message a connected player receives: what a codec may write for it in
     * {@link #send(int, MessageType, Object)} with an unreliable type (a reliable one takes up to 65,536 bytes).
     *
     * <p>
     * A sender sizes a message with it before sending, so that a message too large for a player is left out rather
     * than refused by an exception; {@code multiplayer} does so for its snapshots (ADR-0113).
     * </p>
     *
     * @param playerId The player id.
     * @return The bytes: the datagram size of the connection less 27 bytes (1,173 at the default 1,200, from 485 to
     *         1,445).
     * @throws IllegalArgumentException If no connected player has this id.
     * @throws IllegalStateException If the server is closed.
     */
    public int getMaxUnreliableSize(int playerId)
    {
        return GameMessages.maxUnreliableSize(connection(playerId));
    }

    /**
     * Returns the largest message of {@link Delivery#UNRELIABLE_FRAGMENTED} a connected player receives in a number of
     * fragments: what a codec may write for it in {@link #send(int, MessageType, Object)}.
     *
     * <p>
     * A sender limits the fragments of a large unreliable message with it, a message being lost whole when one of its
     * fragments is lost; {@code multiplayer} does so for its snapshots (ADR-0114).
     * </p>
     *
     * @param playerId The player id.
     * @param fragments The fragments, in {@code [1, 255]}.
     * @return The bytes: one datagram of the connection less 27 bytes for one fragment (as
     *         {@link #getMaxUnreliableSize(int)}), otherwise the fragments times the fragment size of the connection
     *         (its datagram size less 29 bytes, 1,171 at the default 1,200), at most 65,536.
     * @throws IllegalArgumentException If no connected player has this id, or the fragments are out of range.
     * @throws IllegalStateException If the server is closed.
     */
    public int getMaxFragmentedSize(int playerId, int fragments)
    {
        if (fragments < 1 || fragments > Protocol.MAX_FRAGMENTS)
        {
            throw new IllegalArgumentException("Fragments out of [1, 255]: " + fragments);
        }
        return GameMessages.maxFragmentedSize(connection(playerId), fragments);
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
     * Returns the players, for the tests of the package (their channel listener of bytes).
     *
     * @return The players.
     */
    ServerPlayers getServerPlayers()
    {
        return players;
    }

    /**
     * Returns the joins, for the tests of the package (their source of session tokens).
     *
     * @return The joins.
     */
    ServerJoins getJoins()
    {
        return joins;
    }

    /**
     * Polls every transport and processes the received packets (joins, data, leaves), then ends the silent connections
     * and sends the keepalives due. Once per step, on the runtime thread.
     *
     * @throws IllegalStateException If the server is closed, if the authenticator or the property validator returns
     *             a refusal text longer than 128 characters, or if the chat filter returns an invalid text.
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
            joins.expire(now);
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
        else if (cause == DropCause.CHECKSUM)
        {
            cause = joins.foreign(transports.get(index), sender, now);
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
            case INFO_REQUEST -> cause = joins.info(transports.get(index), sender, now);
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
        final Transport transport = transports.get(index);
        final boolean host = hostTransports.contains(transport);
        return joins.request(transport, addresses.get(index), sender, connection, host, now);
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
            cause = joins.readDisconnect(connection, now);
            if (cause == null)
            {
                remove(connection);
                players.leave(connection, joins.getDisconnectReason(), joins.getDisconnectText());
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
     * Returns the connection of a player, to send to it (also used by the tests of the package to send bytes).
     *
     * @param playerId The player id.
     * @return The connection.
     * @throws IllegalStateException If the server is closed.
     * @throws IllegalArgumentException If no connected player has this id.
     */
    Connection connection(int playerId)
    {
        checkOpen();
        final Connection connection = connections.find(playerId);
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
