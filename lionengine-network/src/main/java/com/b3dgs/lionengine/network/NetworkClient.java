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

/**
 * Client session: joins a server, keeps the connection alive, holds the player list of the server, chats, exchanges
 * game messages with the server and leaves it (REQ-NET-001, REQ-NET-003, REQ-NET-004, REQ-NET-005, REQ-NET-006,
 * REQ-NET-007, REQ-NET-008, REQ-NET-009, REQ-NET-010, REQ-NET-011, REQ-NET-012, REQ-NET-014, ADR-0039, ADR-0103,
 * ADR-0106, ADR-0108, ADR-0109, ADR-0466).
 *
 * <p>
 * The client owns its transport (usually a {@link UdpTransport} on an ephemeral port, or a loopback transport for a
 * host's own client) and reads time from the {@link NetworkTime} given at construction.
 * </p>
 *
 * <ul>
 * <li>Joining: {@link #connect()} moves from {@link ConnectionState#DISCONNECTED} to {@link ConnectionState#CONNECTING}
 * and sends a connect request padded to the maximum payload of the transport, with a new random nonce; it is resent
 * every 0.5 s until the server answers with this nonce: {@code CONNECT_CHALLENGE} gives a cookie, with which the
 * request is sent again at once and from then on, the proof that this client receives what is sent to its address;
 * {@code CONNECT_ACCEPT} moves to
 * {@link ConnectionState#CONNECTED} and is answered at once, which makes the client a player of the server,
 * {@code CONNECT_REJECT} back to {@link ConnectionState#DISCONNECTED} with its {@link RejectReason}; without answer for
 * the timeout ({@link ClientConfig#getTimeout()}) the attempt ends with {@link DisconnectReason#TIMEOUT}.</li>
 * <li>Liveness: an empty {@code DATA} packet is sent when nothing was sent for 0.1 s; without any valid packet from
 * the server for the timeout the connection ends with {@link DisconnectReason#TIMEOUT}, sent three times; a
 * {@code DISCONNECT} of the server ends it with its reason; {@link #disconnect()} leaves the server, and
 * {@link #connect()} then joins it again.</li>
 * <li>Players ({@link #getPlayers()}): the list of the server, filled after the acceptance by its reliable messages
 * (a joined event for each player already there, then for the client itself), changed in the order of the server,
 * with the round trips once per second, and emptied when the connection ends (a left event for each player, with the
 * reason of the end, before the connection listeners are told); every change reaches the {@link PlayerListener}s.
 * The client requests a name ({@link #requestName(String)}) or a property change
 * ({@link #requestProperty(String, String)}); the server applies it for everyone or refuses it to the client alone.
 * A server whose session messages break the protocol is left with {@link DisconnectReason#PROTOCOL_ERROR}.</li>
 * <li>Chat: {@link #sendChat(int, String)} sends a message to the server, which relays it to everyone or to one player
 * after its rate limit and its filter; the {@link ChatListener}s receive the messages for everyone, for the client and
 * those it sent, its own coming back as relayed, and the notice of a message dropped by the rate limit.</li>
 * <li>Game messages: the {@link MessageType}s of {@link ClientConfig#withMessageTypes(MessageType...)}, sent to the
 * server with {@link #send(MessageType, Object)} and received from it by the {@link MessageListener}s of their type.
 * Reliable messages arrive once and in order among the player events, resent at most every 0.1 s until acknowledged,
 * at most 1,024 queued (fragments included), beyond which the connection ends with
 * {@link DisconnectReason#OVERFLOW}; unreliable messages arrive at most once, a message older than the last one
 * delivered of its type being dropped. A server that sends an invalid message or breaks the order of the reliable
 * fragments is left with {@link DisconnectReason#PROTOCOL_ERROR}.</li>
 * <li>Checks: a packet from another address than the server ({@link DropCause#ADDRESS}), with another token or nonce
 * ({@link DropCause#TOKEN}), unexpected in the state ({@link DropCause#UNEXPECTED}, also every packet while
 * disconnected) or otherwise invalid is dropped and counted in {@link #getStats()}.</li>
 * </ul>
 *
 * <p>
 * Driving: the game calls {@link #update()} once per step on the runtime thread; it polls the transport, processes the
 * received packets, at most 2,048, the others waiting for the next update, then sends what is due; nothing blocks and
 * no thread is started. In steady state (connected, exchanging keepalives and unreliable game messages whose codec
 * allocates nothing) it allocates nothing. Not thread-safe. {@link #close()} sends {@link DisconnectReason#QUIT} three
 * times when connected and closes the transport; the messages not sent are dropped, and a listener that closes the
 * client stops the delivery.
 * </p>
 *
 * @since 11.0.0
 */
public final class NetworkClient implements AutoCloseable
{
    /** Interval between two connect requests, in nanoseconds. */
    private static final long RESEND = Protocol.nanos(Protocol.RESEND_INTERVAL);
    /** Error message of a missing argument. */
    private static final String ERROR_NULL = "Missing argument";
    /** No text. */
    private static final String NO_TEXT = "";
    /** Player id of the server, sender of every message a client receives. */
    private static final int SERVER_ID = 0;

    /** Buffers of the packets. */
    private final PacketBuffers buffers;
    /** Holder of a received session packet. */
    private final SessionPacket packet = new SessionPacket();
    /** Connection to the server, reused by each join. */
    private final Connection connection = new Connection();
    /** Reception and maintenance of the connection. */
    private final SessionLink link;
    /** Players. */
    private final ClientPlayers players;
    /** Configuration. */
    private final ClientConfig config;
    /** Transport. */
    private final Transport transport;
    /** Time source. */
    private final NetworkTime time;
    /** Source of the nonces. */
    private final TokenSource tokens;
    /** Timeout, in nanoseconds. */
    private final long timeout;
    /** State. */
    private ConnectionState state = ConnectionState.DISCONNECTED;
    /** Time of the start of the join attempt, in nanoseconds. */
    private long connectStart;
    /** Cookie of the last challenge of the join attempt, {@code 0} before. */
    private long cookie;
    /** Step rate given at the acceptance, in Hz. */
    private int stepRate;
    /** Snapshot interval given at the acceptance, in ticks. */
    private int snapshotInterval;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates a disconnected client, with nonces from {@link java.security.SecureRandom}.
     *
     * @param config The configuration (never {@code null}).
     * @param transport The transport (never {@code null}), owned by the client once created.
     * @param time The time source (never {@code null}), for example {@code System::nanoTime}.
     * @throws IllegalArgumentException If an argument is {@code null}, or the connect request does not fit the maximum
     *             payload of the transport (authentication data too large) or holds an unpaired surrogate; the
     *             transport is then not taken.
     */
    public NetworkClient(ClientConfig config, Transport transport, NetworkTime time)
    {
        this(config, transport, time, TokenSource.secure());
    }

    /**
     * Creates a disconnected client with a source of nonces, for the tests of this package.
     *
     * @param config The configuration (never {@code null}).
     * @param transport The transport (never {@code null}), owned by the client once created.
     * @param time The time source (never {@code null}).
     * @param tokens The source of the nonces (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, or the connect request does not fit the maximum
     *             payload of the transport or holds an unpaired surrogate.
     */
    NetworkClient(ClientConfig config, Transport transport, NetworkTime time, TokenSource tokens)
    {
        if (config == null || transport == null || time == null || tokens == null)
        {
            throw new IllegalArgumentException(ERROR_NULL);
        }
        this.config = config;
        this.transport = transport;
        this.time = time;
        this.tokens = tokens;
        timeout = Protocol.nanos(config.getTimeout());
        players = new ClientPlayers(connection, config.getMessageTypes());
        link = new SessionLink(players);
        buffers = link.getBuffers();
        JoinRequest.write(buffers.beginJoin(PacketType.CONNECT_REQUEST), config, 0L, 0L, transport.getMaxPayload());
    }

    /**
     * Registers a connection listener, called after those registered before it.
     *
     * @param listener The listener, not registered yet.
     * @throws IllegalArgumentException If {@code null} or already registered.
     */
    public void addConnectionListener(ConnectionListener listener)
    {
        players.getListeners().add(listener);
    }

    /**
     * Unregisters a connection listener.
     *
     * @param listener A registered listener.
     * @throws IllegalArgumentException If not registered, {@code null} included.
     */
    public void removeConnectionListener(ConnectionListener listener)
    {
        players.getListeners().remove(listener);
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
     * Returns the player list of the server.
     *
     * @return The list, owned by the client, updated in place; empty until the server sent it after the acceptance and
     *         once the connection ended.
     */
    public PlayerList getPlayers()
    {
        return players.getList();
    }

    /**
     * Requests a new name for the player of the client. The server checks it like the name of a join: accepted, every
     * peer reports {@link PlayerListener#onPlayerRenamed(PlayerInfo, String)}; refused, only this client reports
     * {@link PlayerListener#onNameRefused(String, RejectReason)} with {@link RejectReason#NAME_INVALID},
     * {@link RejectReason#NAME_TAKEN}, or {@link RejectReason#RATE_LIMITED} over the request limit of the server
     * ({@link ServerConfig#withRequestLimit(int, int)}); the current name changes nothing.
     *
     * @param name The name, as given (trimmed and checked by the server), at most {@value Protocol#MAX_TEXT} UTF-16
     *            code units without unpaired surrogate.
     * @throws IllegalArgumentException If the name is {@code null}, too long or holds an unpaired surrogate.
     * @throws IllegalStateException If the client is closed or not connected.
     */
    public void requestName(String name)
    {
        checkConnected();
        if (name == null || name.length() > Protocol.MAX_TEXT || NetWriter.utf8Bytes(name) < 0L)
        {
            throw new IllegalArgumentException("Name missing, over 128 characters or with an unpaired surrogate");
        }
        players.requestName(name);
    }

    /**
     * Requests a property change for the player of the client. The server applies it when it changes the property,
     * leaves the player at most {@value PlayerInfo#MAX_PROPERTIES} properties, is within the request limit
     * ({@link ServerConfig#withRequestLimit(int, int)}) and its {@link PropertyValidator} accepts it: every peer then
     * reports {@link PlayerListener#onPropertyChanged(PlayerInfo, String, String)}; refused, only this client reports
     * {@link PlayerListener#onPropertyRefused(String, String, String)}.
     *
     * @param key The key, matching {@code [a-z][a-z0-9_-]*} with at most {@value PlayerInfo#MAX_KEY_LENGTH} characters.
     * @param value The value, at most {@value PlayerInfo#MAX_VALUE_LENGTH} UTF-16 code units without unpaired
     *            surrogate (may be empty), or {@code null} to remove the property.
     * @throws IllegalArgumentException If the key or the value is invalid.
     * @throws IllegalStateException If the client is closed or not connected.
     */
    public void requestProperty(String key, String value)
    {
        checkConnected();
        players.requestProperty(key, value);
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
     * Sends a game message to the server: the codec writes it at once, the next {@link #update()} sends it.
     *
     * @param <T> The message type.
     * @param type The type, registered in the configuration.
     * @param message The message (never {@code null}): at most 65,536 bytes written by the codec for a reliable type,
     *            at most the maximum payload of the transport less 27 bytes for an unreliable one (1,173 at the
     *            default 1,200).
     * @throws IllegalArgumentException If an argument is {@code null}, the type is not registered in the configuration,
     *             or the message is too large.
     * @throws IllegalStateException If the client is closed or not connected.
     */
    public <T> void send(MessageType<T> type, T message)
    {
        checkConnected();
        players.send(type, message);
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
     * Sends a chat message to the server, which relays it after its rate limit (a burst of 5, then 1 per second; an
     * excess message is dropped and reported by {@link ChatListener#onChatLimited(int, String)}) and its filter; a
     * message to a player who is no longer connected is dropped.
     *
     * @param targetId The target: {@link ChatMessage#EVERYONE}, or a player id.
     * @param text The text, 1 to {@value ChatMessage#MAX_LENGTH} UTF-16 code units without control character or
     *            unpaired surrogate.
     * @throws IllegalArgumentException If the target is negative or the text is invalid.
     * @throws IllegalStateException If the client is closed or not connected.
     */
    public void sendChat(int targetId, String text)
    {
        checkConnected();
        players.getChat().send(targetId, text);
    }

    /**
     * Starts joining the server: clears the measurements, draws a new nonce, sends the first connect request and
     * reports {@link ConnectionListener#onConnecting()} to the listeners.
     *
     * @throws IllegalStateException If the client is closed, connecting or connected.
     */
    public void connect()
    {
        checkOpen();
        if (state != ConnectionState.DISCONNECTED)
        {
            throw new IllegalStateException("Client already connecting or connected");
        }
        final long now = time.nanoTime();
        connection.start(transport, config.getServer(), now);
        connection.setNonce(drawNonce());
        cookie = 0L;
        stepRate = 0;
        snapshotInterval = 0;
        players.setServerName(NO_TEXT);
        connectStart = now;
        state = ConnectionState.CONNECTING;
        sendRequest(now);
        players.getListeners().deliver(ConnectionEvent.connecting());
    }

    /**
     * Polls the transport and processes the received packets, at most 2,048, then ends a silent connection or a join
     * attempt without answer, and sends the connect request or the keepalive due. Once per step, on the runtime thread.
     *
     * @throws IllegalStateException If the client is closed.
     * @throws NetworkException If the socket fails while receiving.
     */
    public void update()
    {
        checkOpen();
        final long now = time.nanoTime();
        NetAddress sender = link.poll(transport);
        for (int polled = 1; sender != null; polled++)
        {
            receive(sender, now);
            players.getListeners().flush();
            sender = null;
            if (!closed && polled < Protocol.UPDATE_PACKETS)
            {
                sender = link.poll(transport);
            }
        }
        if (state == ConnectionState.CONNECTING)
        {
            connecting(now);
        }
        else if (state == ConnectionState.CONNECTED)
        {
            leave(link.maintain(connection, now, timeout), now);
        }
    }

    /**
     * Leaves the server and keeps the client usable: sends {@link DisconnectReason#QUIT} three times when connected and
     * reports {@link ConnectionListener#onDisconnected(DisconnectReason, String)} with this reason when connecting or
     * connected, after a left event for each player of the list; nothing when disconnected. The messages not sent are
     * dropped, the transport stays open, and {@link #connect()} joins again.
     *
     * @throws IllegalStateException If the client is closed.
     */
    public void disconnect()
    {
        disconnect(DisconnectReason.QUIT);
    }

    /**
     * Leaves the server for a reason, as {@link #disconnect()}, for a layer above the session that finds that the
     * server broke its own protocol: {@code multiplayer} leaves with {@link DisconnectReason#PROTOCOL_ERROR} a server
     * that sends an invalid snapshot.
     *
     * @param reason The reason sent to the server and reported to the listeners (never {@code null}).
     * @throws IllegalArgumentException If {@code reason} is {@code null}.
     * @throws IllegalStateException If the client is closed.
     */
    public void disconnect(DisconnectReason reason)
    {
        checkOpen();
        if (reason == null)
        {
            throw new IllegalArgumentException(ERROR_NULL);
        }
        if (state == ConnectionState.CONNECTED)
        {
            leave(reason, time.nanoTime());
        }
        else if (state == ConnectionState.CONNECTING)
        {
            end(reason, NO_TEXT);
        }
    }

    /**
     * Leaves for good: sends {@link DisconnectReason#QUIT} three times when connected, closes the transport and reports
     * {@link ConnectionListener#onDisconnected(DisconnectReason, String)} with {@link DisconnectReason#QUIT} to the
     * listeners when connecting or connected, after a left event for each player of the list. Idempotent.
     *
     * @throws NetworkException If the transport cannot be closed; the client is closed all the same.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            link.getChannels().stop();
            players.getMessages().stop();
            if (state == ConnectionState.CONNECTED)
            {
                link.disconnect(connection, DisconnectReason.QUIT, NO_TEXT, time.nanoTime());
            }
            try
            {
                transport.close();
            }
            finally
            {
                if (state != ConnectionState.DISCONNECTED)
                {
                    end(DisconnectReason.QUIT, NO_TEXT);
                }
            }
        }
    }

    /**
     * Returns what the client does with its connection, for the tests of the package.
     *
     * @return The link.
     */
    SessionLink getLink()
    {
        return link;
    }

    /**
     * Returns the connection to send to, for the tests of the package (to send bytes).
     *
     * @return The connection.
     * @throws IllegalStateException If the client is closed or not connected.
     */
    Connection connected()
    {
        checkConnected();
        return connection;
    }

    /**
     * Returns the state.
     *
     * @return The state.
     */
    public ConnectionState getState()
    {
        return state;
    }

    /**
     * Returns the player id given by the server at the acceptance.
     *
     * @return The id, from {@code 1}; {@code 0} before the acceptance; kept after the end until the next
     *         {@link #connect()}.
     */
    public int getPlayerId()
    {
        return connection.getPlayerId();
    }

    /**
     * Returns the server tick at the acceptance.
     *
     * @return The tick, {@code 0} before the acceptance.
     */
    public int getAcceptTick()
    {
        return connection.getAcceptTick();
    }

    /**
     * Returns the step rate of the server, given at the acceptance.
     *
     * @return The step rate, in Hz, {@code 0} before the acceptance.
     */
    public int getStepRate()
    {
        return stepRate;
    }

    /**
     * Returns the snapshot interval of the server, given at the acceptance.
     *
     * @return The snapshot interval, in ticks, {@code 0} before the acceptance.
     */
    public int getSnapshotInterval()
    {
        return snapshotInterval;
    }

    /**
     * Returns the name of the server, given at the acceptance and changed by
     * {@link NetworkServer#setServerName(String)}.
     *
     * @return The server name, empty before the acceptance.
     */
    public String getServerName()
    {
        return players.getServerName();
    }

    /**
     * Returns the measurements of the current or last connection, without allocation.
     *
     * @return The measurements, updated in place, cleared by {@link #connect()}.
     */
    public ConnectionStats getStats()
    {
        return connection.getStats();
    }

    /**
     * Returns the configuration.
     *
     * @return The configuration.
     */
    public ClientConfig getConfig()
    {
        return config;
    }

    /**
     * Processes a received datagram.
     *
     * @param sender Its sender.
     * @param now The current time, in nanoseconds.
     */
    private void receive(NetAddress sender, long now)
    {
        final ConnectionStats stats = connection.getStats();
        if (state == ConnectionState.DISCONNECTED)
        {
            stats.drop(DropCause.UNEXPECTED);
        }
        else if (sender.equals(config.getServer()))
        {
            link.count(connection);
            DropCause cause = link.open();
            if (cause == null)
            {
                cause = process(now);
            }
            if (cause != null)
            {
                stats.drop(cause);
            }
        }
        else
        {
            stats.drop(DropCause.ADDRESS);
        }
    }

    /**
     * Processes an opened packet of the server by type.
     *
     * @param now The current time, in nanoseconds.
     * @return {@code null} if processed, otherwise the cause of its drop.
     */
    private DropCause process(long now)
    {
        final DropCause cause;
        switch (link.getType())
        {
            case CONNECT_CHALLENGE -> cause = challenged(now);
            case CONNECT_ACCEPT -> cause = accepted(now);
            case CONNECT_REJECT -> cause = rejected();
            case DATA -> cause = data(now);
            case DISCONNECT -> cause = disconnected(now);
            default -> cause = DropCause.UNEXPECTED;
        }
        return cause;
    }

    /**
     * Processes a {@code CONNECT_CHALLENGE} while connecting: sends the request again at once with its cookie; a
     * repeated challenge, of the cookie already sent, changes nothing.
     *
     * @param now The current time, in nanoseconds.
     * @return {@code null} if processed, otherwise the cause of its drop.
     */
    private DropCause challenged(long now)
    {
        DropCause cause = DropCause.UNEXPECTED;
        if (state == ConnectionState.CONNECTING)
        {
            cause = checkJoinPacket();
            if (cause == null)
            {
                cause = checkNonce(packet.readChallenge(buffers.getReader()));
            }
        }
        if (cause == null && packet.getCookie() != cookie)
        {
            cookie = packet.getCookie();
            sendRequest(now);
        }
        return cause;
    }

    /**
     * Processes a {@code CONNECT_ACCEPT}: the first one with the nonce of the join connects and is answered at once by
     * a packet with its token, before a listener takes its time, since the server waits for it to join the player; a
     * repeated one keeps the connection alive.
     *
     * @param now The current time, in nanoseconds.
     * @return {@code null} if processed, otherwise the cause of its drop.
     */
    private DropCause accepted(long now)
    {
        DropCause cause = checkJoinPacket();
        if (cause == null)
        {
            cause = checkNonce(packet.readAccept(buffers.getReader()));
        }
        if (cause == null)
        {
            connection.touch(now);
            if (state == ConnectionState.CONNECTING)
            {
                connection.accept(packet.getPlayerId(), packet.getToken(), packet.getTick());
                stepRate = packet.getStepRate();
                snapshotInterval = packet.getSnapshotInterval();
                players.setServerName(packet.getServerName());
                state = ConnectionState.CONNECTED;
                connection.acknowledge(buffers, now);
                players.getListeners().deliver(ConnectionEvent.connected());
            }
        }
        return cause;
    }

    /**
     * Processes a {@code CONNECT_REJECT} while connecting: ends the attempt with its reason.
     *
     * @return {@code null} if processed, otherwise the cause of its drop.
     */
    private DropCause rejected()
    {
        DropCause cause = DropCause.UNEXPECTED;
        if (state == ConnectionState.CONNECTING)
        {
            cause = checkJoinPacket();
            if (cause == null)
            {
                cause = checkNonce(packet.readReject(buffers.getReader()));
            }
        }
        if (cause == null)
        {
            refused();
        }
        return cause;
    }

    /**
     * Processes a {@code DATA} packet while connected: token, entries, sequence and acknowledgements, then its
     * messages.
     *
     * @param now The current time, in nanoseconds.
     * @return {@code null} if processed, otherwise the cause of its drop.
     */
    private DropCause data(long now)
    {
        DropCause cause = DropCause.UNEXPECTED;
        if (state == ConnectionState.CONNECTED)
        {
            cause = link.readData(connection, now);
        }
        if (cause == null)
        {
            leave(link.deliver(connection, SERVER_ID, now), now);
        }
        return cause;
    }

    /**
     * Processes a {@code DISCONNECT} while connected: ends the connection with its reason.
     *
     * @param now The current time, in nanoseconds.
     * @return {@code null} if processed, otherwise the cause of its drop.
     */
    private DropCause disconnected(long now)
    {
        DropCause cause = DropCause.UNEXPECTED;
        if (state == ConnectionState.CONNECTED)
        {
            cause = link.readDisconnect(connection, now);
        }
        if (cause == null)
        {
            end(link.getDisconnectReason(), link.getDisconnectText());
        }
        return cause;
    }

    /**
     * Checks the token of a join answer, which carries none.
     *
     * @return {@code null} if the token is {@code 0}, {@link DropCause#TOKEN} otherwise.
     */
    private DropCause checkJoinPacket()
    {
        DropCause cause = null;
        if (buffers.getHeader().getToken() != 0L)
        {
            cause = DropCause.TOKEN;
        }
        return cause;
    }

    /**
     * Checks a join answer read in {@link #packet}: its content, then its nonce.
     *
     * @param read The cause of the drop found when reading it, {@code null} if well-formed.
     * @return {@code null} if valid, otherwise the cause of its drop.
     */
    private DropCause checkNonce(DropCause read)
    {
        DropCause cause = read;
        if (cause == null && packet.getNonce() != connection.getNonce())
        {
            cause = DropCause.TOKEN;
        }
        return cause;
    }

    /**
     * Ends the join attempt without answer, or resends the request when due.
     *
     * @param now The current time, in nanoseconds.
     */
    private void connecting(long now)
    {
        if (Protocol.elapsed(now, connectStart, timeout))
        {
            end(DisconnectReason.TIMEOUT, NO_TEXT);
        }
        else
        {
            if (Protocol.elapsed(now, connection.getLastSend(), RESEND))
            {
                sendRequest(now);
            }
            connection.getStats().measureRates(now);
        }
    }

    /**
     * Sends a connect request, with the cookie of the last challenge.
     *
     * @param now The current time, in nanoseconds.
     */
    private void sendRequest(long now)
    {
        JoinRequest.write(buffers.beginJoin(PacketType.CONNECT_REQUEST),
                          config,
                          connection.getNonce(),
                          cookie,
                          transport.getMaxPayload());
        buffers.seal();
        connection.send(buffers.getWriter(), now);
        connection.getStats().attempt();
    }

    /**
     * Ends the attempt refused by the {@code CONNECT_REJECT} read in {@link #packet} and reports it with its reason.
     */
    private void refused()
    {
        state = ConnectionState.DISCONNECTED;
        players.getListeners().deliver(ConnectionEvent.rejected(packet.getRejectReason(), packet.getText()));
    }

    /**
     * Ends the attempt or the connection and reports it, after a left event for each player of the list.
     *
     * @param reason The reason.
     * @param text The text, empty when none.
     */
    private void end(DisconnectReason reason, String text)
    {
        state = ConnectionState.DISCONNECTED;
        connection.end();
        link.getChannels().cancel();
        players.end(reason, text);
        players.getListeners().deliver(ConnectionEvent.disconnected(reason, text));
    }

    /**
     * Draws a nonce, not {@code 0}.
     *
     * @return The nonce.
     */
    private long drawNonce()
    {
        long nonce = tokens.nextLong();
        while (nonce == 0L)
        {
            nonce = tokens.nextLong();
        }
        return nonce;
    }

    /**
     * Ends the connection, if it has to end: sends {@code DISCONNECT} three times with a reason, then reports it.
     *
     * @param reason The reason, or {@code null} to keep the connection.
     * @param now The current time, in nanoseconds.
     */
    private void leave(DisconnectReason reason, long now)
    {
        if (reason != null)
        {
            link.disconnect(connection, reason, NO_TEXT, now);
            end(reason, NO_TEXT);
        }
    }

    /**
     * Checks that the client is connected, to send a message.
     *
     * @throws IllegalStateException If closed or not connected.
     */
    private void checkConnected()
    {
        checkOpen();
        if (state != ConnectionState.CONNECTED)
        {
            throw new IllegalStateException("Client not connected");
        }
    }

    /**
     * Checks that the client is open.
     *
     * @throws IllegalStateException If closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException("Client closed");
        }
    }
}
