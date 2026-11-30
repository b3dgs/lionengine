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
 * Client session: joins a server, keeps the connection alive, holds the player list of the server, exchanges messages
 * with the server and leaves it (REQ-NET-001, REQ-NET-003, REQ-NET-004, REQ-NET-005, REQ-NET-006, REQ-NET-007,
 * REQ-NET-008, REQ-NET-009, REQ-NET-012, REQ-NET-014, ADR-0039, ADR-0103, ADR-0106, ADR-0108).
 *
 * <p>
 * The client owns its transport (usually a {@link UdpTransport} on an ephemeral port, or a loopback transport for a
 * host's own client) and reads time from the {@link NetworkTime} given at construction.
 * </p>
 *
 * <ul>
 * <li>Joining: {@link #connect()} moves from {@link ConnectionState#DISCONNECTED} to
 * {@link ConnectionState#CONNECTING} and sends a connect request padded to the maximum payload of the transport, with
 * a new random nonce; it is resent every 0.5 s until the server answers with this nonce: {@code CONNECT_ACCEPT} moves
 * to {@link ConnectionState#CONNECTED}, {@code CONNECT_REJECT} back to {@link ConnectionState#DISCONNECTED} with its
 * {@link RejectReason}; without answer for the timeout ({@link ClientConfig#getTimeout()}) the attempt ends with
 * {@link DisconnectReason#TIMEOUT}.</li>
 * <li>Liveness: an empty {@code DATA} packet is sent when nothing was sent for 0.1 s; without any valid packet from
 * the server for the timeout the connection ends with {@link DisconnectReason#TIMEOUT}, sent three times; a
 * {@code DISCONNECT} of the server ends it with its reason.</li>
 * <li>Players ({@link #getPlayers()}): the list of the server, filled after the acceptance by its reliable messages
 * (a joined event for each player already there, then for the client itself), changed in the order of the server,
 * with the round trips once per second, and emptied when the connection ends (a left event for each player, with the
 * reason of the end, before the connection listeners are told); every change reaches the {@link PlayerListener}s.
 * The client requests a name ({@link #requestName(String)}) or a property change
 * ({@link #requestProperty(String, String)}); the server applies it for everyone or refuses it to the client alone.
 * A server whose session messages break the protocol is left with {@link DisconnectReason#PROTOCOL_ERROR}.</li>
 * <li>Messages (package-private until the game messages): reliable messages delivered once and in order, resent at
 * most every 0.1 s until acknowledged, at most 256 in flight and 1,024 queued, beyond which the connection ends with
 * {@link DisconnectReason#OVERFLOW}; unreliable messages on streams, newest wins; both fragmented to the maximum
 * payload of the transport. A server that breaks the order of the reliable fragments is left with
 * {@link DisconnectReason#PROTOCOL_ERROR}.</li>
 * <li>Checks: a packet from another address than the server ({@link DropCause#ADDRESS}), with another token or nonce
 * ({@link DropCause#TOKEN}), unexpected in the state ({@link DropCause#UNEXPECTED}, also every packet while
 * disconnected) or otherwise invalid is dropped and counted in {@link #getStats()}.</li>
 * </ul>
 *
 * <p>
 * Driving: the game calls {@link #update()} once per step on the runtime thread; it polls the transport, processes the
 * received packets, then sends what is due; nothing blocks and no thread is started. In steady state (connected,
 * exchanging keepalives and unreliable messages) it allocates nothing. Not thread-safe. {@link #close()} sends
 * {@link DisconnectReason#QUIT} three times when connected and closes the transport; the messages not sent are
 * dropped, and a listener that closes the client stops the delivery.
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

    /** Connection and player listeners. */
    private final SessionListeners listeners = new SessionListeners();
    /** Buffers of the packets. */
    private final PacketBuffers buffers = new PacketBuffers();
    /** Holder of a received session packet. */
    private final SessionPacket packet = new SessionPacket();
    /** Connection to the server, reused by each join. */
    private final Connection connection = new Connection();
    /** Channels of the connection. */
    private final Channels channels = new Channels(buffers);
    /** Players. */
    private final ClientPlayers players = new ClientPlayers(listeners, connection);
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
        JoinRequest.write(buffers.beginJoin(PacketType.CONNECT_REQUEST), config, 0L, transport.getMaxPayload());
        this.config = config;
        this.transport = transport;
        this.time = time;
        this.tokens = tokens;
        timeout = Protocol.nanos(config.getTimeout());
        channels.setListener(players);
    }

    /**
     * Registers a connection listener, called after those registered before it.
     *
     * @param listener The listener, not registered yet.
     * @throws IllegalArgumentException If {@code null} or already registered.
     */
    public void addListener(ConnectionListener listener)
    {
        listeners.add(listener);
    }

    /**
     * Unregisters a connection listener.
     *
     * @param listener A registered listener.
     * @throws IllegalArgumentException If not registered, {@code null} included.
     */
    public void removeListener(ConnectionListener listener)
    {
        listeners.remove(listener);
    }

    /**
     * Registers a player listener, called after those registered before it.
     *
     * @param listener The listener, not registered yet.
     * @throws IllegalArgumentException If {@code null} or already registered.
     */
    public void addPlayerListener(PlayerListener listener)
    {
        listeners.add(listener);
    }

    /**
     * Unregisters a player listener.
     *
     * @param listener A registered listener.
     * @throws IllegalArgumentException If not registered, {@code null} included.
     */
    public void removePlayerListener(PlayerListener listener)
    {
        listeners.remove(listener);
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
     * {@link PlayerListener#onNameRefused(String, RejectReason)} with {@link RejectReason#NAME_INVALID} or
     * {@link RejectReason#NAME_TAKEN}; the current name changes nothing.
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
     * leaves the player at most {@value PlayerInfo#MAX_PROPERTIES} properties and its {@link PropertyValidator}
     * accepts it: every peer then reports {@link PlayerListener#onPropertyChanged(PlayerInfo, String, String)};
     * refused, only this client reports {@link PlayerListener#onPropertyRefused(String, String, String)}.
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
     * Starts joining the server: clears the measurements, draws a new nonce, sends the first connect request and
     * reports {@link ConnectionState#CONNECTING} to the listeners.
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
        stepRate = 0;
        snapshotInterval = 0;
        players.setServerName(NO_TEXT);
        connectStart = now;
        state = ConnectionState.CONNECTING;
        sendRequest(now);
        listeners.deliver(ConnectionState.CONNECTING, null, null, NO_TEXT);
    }

    /**
     * Polls the transport and processes the received packets, then ends a silent connection or a join attempt without
     * answer, and sends the connect request or the keepalive due. Once per step, on the runtime thread.
     *
     * @throws IllegalStateException If the client is closed.
     * @throws NetworkException If the socket fails while receiving.
     */
    public void update()
    {
        checkOpen();
        final long now = time.nanoTime();
        NetAddress sender = transport.poll(buffers.getReader());
        while (sender != null)
        {
            receive(sender, now);
            listeners.flush();
            if (closed)
            {
                sender = null;
            }
            else
            {
                sender = transport.poll(buffers.getReader());
            }
        }
        if (state == ConnectionState.CONNECTING)
        {
            connecting(now);
        }
        else if (state == ConnectionState.CONNECTED)
        {
            connected(now);
        }
    }

    /**
     * Leaves: sends {@link DisconnectReason#QUIT} three times when connected, closes the transport and reports
     * {@link ConnectionState#DISCONNECTED} with {@link DisconnectReason#QUIT} to the listeners when connecting or
     * connected, after a left event for each player of the list. Idempotent.
     *
     * @throws NetworkException If the transport cannot be closed; the client is closed all the same.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            channels.stop();
            if (state == ConnectionState.CONNECTED)
            {
                connection.sendDisconnect(buffers, DisconnectReason.QUIT, NO_TEXT, time.nanoTime());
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
     * Sets the listener of the messages, called during {@link #update()}.
     *
     * @param listener The listener, or {@code null} to drop the messages.
     */
    void setChannelListener(ChannelListener listener)
    {
        players.setGameListener(listener);
    }

    /**
     * Queues a reliable message for the server, sent by the next updates until acknowledged; discarded once the queue
     * overflowed (the next update ends the connection with {@link DisconnectReason#OVERFLOW}).
     *
     * @param message The writer of the message (never {@code null}), copied, at most 65,536 bytes.
     * @throws IllegalArgumentException If the message is {@code null} or too large.
     * @throws IllegalStateException If the client is closed or not connected.
     */
    void sendReliable(NetWriter message)
    {
        checkConnected();
        connection.sendReliable(message);
    }

    /**
     * Queues an unreliable message for the server, sent once by the next update with the next sequence of its stream.
     *
     * @param stream The stream id, in {@code [0, 254]} (stream {@value Protocol#SESSION_STREAM} is the session's).
     * @param message The writer of the message (never {@code null}), copied, at most 255 fragments of the connection.
     * @throws IllegalArgumentException If the stream is out of range, or the message is {@code null} or too large.
     * @throws IllegalStateException If the client is closed or not connected.
     */
    void sendUnreliable(int stream, NetWriter message)
    {
        checkConnected();
        connection.sendUnreliable(stream, message);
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
            stats.received(buffers.getReader().getSize());
            DropCause cause = buffers.open();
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
        switch (buffers.getHeader().getType())
        {
            case CONNECT_ACCEPT -> cause = accepted(now);
            case CONNECT_REJECT -> cause = rejected();
            case DATA -> cause = data(now);
            case DISCONNECT -> cause = disconnected(now);
            default -> cause = DropCause.UNEXPECTED;
        }
        return cause;
    }

    /**
     * Processes a {@code CONNECT_ACCEPT}: the first one with the nonce of the join connects, a repeated one keeps the
     * connection alive.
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
                listeners.deliver(ConnectionState.CONNECTED, null, null, NO_TEXT);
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
                deliver(now);
            }
        }
        return cause;
    }

    /**
     * Delivers the messages of a {@code DATA} packet; leaves a server that broke the protocol (the order of the
     * reliable fragments or a session message), or acknowledges at once when many packets came without one sent
     * back.
     *
     * @param now The current time, in nanoseconds.
     */
    private void deliver(long now)
    {
        final boolean delivered = channels.deliver(connection, SERVER_ID, buffers.getReader().getBuffer(), now);
        if (state == ConnectionState.CONNECTED && (!delivered || connection.isBroken()))
        {
            leave(DisconnectReason.PROTOCOL_ERROR, now);
        }
        else if (state == ConnectionState.CONNECTED && connection.isAckRequired())
        {
            connection.acknowledge(buffers, now);
        }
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
            cause = connection.checkToken(buffers.getHeader());
            if (cause == null)
            {
                cause = packet.readDisconnect(buffers.getReader());
            }
            if (cause == null)
            {
                cause = connection.receive(buffers.getHeader(), now);
            }
        }
        if (cause == null)
        {
            end(packet.getDisconnectReason(), packet.getText());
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
     * Ends a silent or overflowed connection, or sends what is due.
     *
     * @param now The current time, in nanoseconds.
     */
    private void connected(long now)
    {
        if (connection.isSilent(now, timeout))
        {
            leave(DisconnectReason.TIMEOUT, now);
        }
        else if (connection.isOverflowed())
        {
            leave(DisconnectReason.OVERFLOW, now);
        }
        else
        {
            channels.flush(connection, now);
            connection.getStats().measureRates(now);
        }
    }

    /**
     * Sends a connect request.
     *
     * @param now The current time, in nanoseconds.
     */
    private void sendRequest(long now)
    {
        final NetWriter writer = buffers.beginJoin(PacketType.CONNECT_REQUEST);
        JoinRequest.write(writer, config, connection.getNonce(), transport.getMaxPayload());
        buffers.seal();
        connection.send(writer, now);
        connection.getStats().attempt();
    }

    /**
     * Ends the attempt refused by the {@code CONNECT_REJECT} read in {@link #packet} and reports it with its reason.
     */
    private void refused()
    {
        state = ConnectionState.DISCONNECTED;
        listeners.deliver(ConnectionState.DISCONNECTED, packet.getRejectReason(), null, packet.getText());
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
        players.end(reason, text);
        listeners.deliver(ConnectionState.DISCONNECTED, null, reason, text);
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
     * Ends the connection: sends {@code DISCONNECT} three times with a reason, then reports it.
     *
     * @param reason The reason.
     * @param now The current time, in nanoseconds.
     */
    private void leave(DisconnectReason reason, long now)
    {
        connection.sendDisconnect(buffers, reason, NO_TEXT, now);
        end(reason, NO_TEXT);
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
