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

import java.util.Map;

/**
 * Joins of a server: the connect requests checked by {@link Admission}, the acceptances with their player
 * ids and session tokens, the answers to repeated requests, the requests of another protocol version, and the
 * information requests answered by {@link ServerInfos} (REQ-NET-005, REQ-NET-006, REQ-NET-013, REQ-NET-014, ADR-0039
 * sections 4, 5 and 11, ADR-0103, ADR-0108, ADR-0110, ADR-0466, ADR-0474).
 *
 * <p>
 * A request from an address without connection must carry the cookie of this server for its address and nonce
 * ({@link JoinCookies}); otherwise it is answered by a {@code CONNECT_CHALLENGE} with that cookie, smaller than the
 * request, and nothing is kept: a request whose sender address is spoofed takes no player slot, no refusal and no call
 * of the {@link Authenticator}. With its cookie, it is answered by the kept refusal of its nonce or checked; an
 * accepted one creates its connection (player id from {@code 1}, never reused; a token from the {@link TokenSource},
 * never {@code 0} nor the token of another connection), answered by {@code CONNECT_ACCEPT}. A request from the address
 * of a connection receives the same acceptance for the same nonce, and is dropped otherwise.
 * </p>
 *
 * <p>
 * The acceptance is answered too: until the client sends a packet carrying its token ({@link #confirm(Connection)}),
 * nothing but the acceptance, once per request, is sent to it, no larger than the request, and its player has not
 * joined; without answer for {@value Protocol#ANSWER_TIMEOUT} s (or the timeout of the server if shorter), whatever is
 * received meanwhile, the server ends the connection and frees its player slot.
 * </p>
 */
final class ServerJoins
{
    /** Configuration. */
    private final ServerConfig config;
    /** Buffers of the packets. */
    private final PacketBuffers buffers;
    /** Connections, in acceptance order. */
    private final Connections connections;
    /** Players. */
    private final ServerPlayers players;
    /** Source of the session tokens. */
    private TokenSource tokens;
    /** Cookies of the challenges. */
    private JoinCookies cookies;
    /** Join decisions. */
    private final Admission admission;
    /** Information answers. */
    private final ServerInfos infos;
    /** Longest time without answer to an acceptance, in nanoseconds. */
    private final long answerTimeout;
    /** Id of the next accepted player. */
    private int nextPlayerId = 1;
    /** Server tick, sent at the acceptance. */
    private int tick;

    /**
     * Creates the joins of a server.
     *
     * @param config The configuration.
     * @param buffers The buffers of the packets.
     * @param connections The connections.
     * @param players The players.
     * @param tokens The source of the session tokens and of the secret of the cookies.
     */
    ServerJoins(ServerConfig config,
                PacketBuffers buffers,
                Connections connections,
                ServerPlayers players,
                TokenSource tokens)
    {
        this.config = config;
        this.buffers = buffers;
        this.connections = connections;
        this.players = players;
        this.tokens = tokens;
        cookies = new JoinCookies(tokens);
        admission = new Admission(config);
        infos = new ServerInfos(config, buffers, connections, players, admission);
        answerTimeout = Protocol.nanos(Math.min(config.getTimeout(), Protocol.ANSWER_TIMEOUT));
    }

    /**
     * Replaces the source of the session tokens and draws another secret of the cookies from it, for the tests of the
     * package (a seeded source).
     *
     * @param value The source (never {@code null}).
     */
    void setTokens(TokenSource value)
    {
        tokens = value;
        cookies = new JoinCookies(value);
    }

    /**
     * Returns the join decisions.
     *
     * @return The admission.
     */
    Admission getAdmission()
    {
        return admission;
    }

    /**
     * Forgets the refusals older than the timeout and the information answer times older than their rate limit.
     *
     * @param now The current time, in nanoseconds.
     */
    void expire(long now)
    {
        admission.expire(now);
        infos.expire(now);
    }

    /**
     * Processes an information request, opened in the buffers.
     *
     * @param transport The transport it came from.
     * @param sender Its sender.
     * @param now The current time, in nanoseconds.
     * @return {@code null} if answered, otherwise the cause of its drop.
     */
    DropCause info(Transport transport, NetAddress sender, long now)
    {
        return infos.request(transport, sender, now);
    }

    /**
     * Answers a packet refused for its checksum when it is a connect or information request of another protocol
     * version: a {@code CONNECT_REJECT} with {@link RejectReason#PROTOCOL_MISMATCH} or the information of the server,
     * sealed with its version.
     *
     * @param transport The transport it came from.
     * @param sender Its sender.
     * @param now The current time, in nanoseconds.
     * @return {@code null} if answered, otherwise the cause of its drop.
     */
    DropCause foreign(Transport transport, NetAddress sender, long now)
    {
        final PacketType type = buffers.getForeignRequest();
        DropCause cause = DropCause.CHECKSUM;
        if (type == PacketType.CONNECT_REQUEST)
        {
            transport.send(SessionPacket.writeForeignReject(buffers), sender);
            cause = null;
        }
        else if (type == PacketType.INFO_REQUEST)
        {
            cause = infos.foreignRequest(transport, sender, now);
        }
        return cause;
    }

    /**
     * Sets the server tick, sent at the acceptance.
     *
     * @param value The tick.
     */
    void setTick(int value)
    {
        tick = value;
    }

    /**
     * Returns the server tick.
     *
     * @return The tick.
     */
    int getTick()
    {
        return tick;
    }

    /**
     * Processes a connect request, opened in the buffers.
     *
     * @param transport The transport it came from.
     * @param addresses The connections by address of this transport.
     * @param sender Its sender.
     * @param connection The connection of the sender, or {@code null}.
     * @param host {@code true} if the transport gives the host flag.
     * @param now The current time, in nanoseconds.
     * @return {@code null} if answered, otherwise the cause of its drop.
     */
    DropCause request(Transport transport,
                      Map<NetAddress, Connection> addresses,
                      NetAddress sender,
                      Connection connection,
                      boolean host,
                      long now)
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
        else if (!admission.read(buffers.getReader()))
        {
            cause = DropCause.MALFORMED;
        }
        else if (connection == null)
        {
            join(transport, addresses, sender, host, now);
        }
        else
        {
            cause = repeat(connection, admission.getNonce(), now);
        }
        return cause;
    }

    /**
     * Answers the request of an address without connection: a challenge without its cookie, the kept refusal for the
     * same nonce, otherwise the checks.
     *
     * @param transport The transport it came from.
     * @param addresses The connections by address of this transport.
     * @param sender Its sender.
     * @param host {@code true} if the transport gives the host flag.
     * @param now The current time, in nanoseconds.
     */
    private void join(Transport transport,
                      Map<NetAddress, Connection> addresses,
                      NetAddress sender,
                      boolean host,
                      long now)
    {
        final long nonce = admission.getNonce();
        if (!cookies.isValid(admission.getCookie(), sender, nonce, now))
        {
            final NetWriter writer = buffers.beginJoin(PacketType.CONNECT_CHALLENGE);
            SessionPacket.writeChallenge(writer, nonce, cookies.create(sender, nonce, now));
            buffers.seal();
            transport.send(writer, sender);
        }
        else if (admission.admit(sender, connections, now))
        {
            accept(transport, addresses, sender, host, now);
        }
        else
        {
            final NetWriter writer = buffers.beginJoin(PacketType.CONNECT_REJECT);
            admission.writeRejection(writer);
            buffers.seal();
            transport.send(writer, sender);
        }
    }

    /**
     * Accepts a request: creates its connection and answers it; its player joins once the client answered.
     *
     * @param transport The transport it came from.
     * @param addresses The connections by address of this transport.
     * @param sender Its sender.
     * @param host {@code true} if the transport gives the host flag.
     * @param now The current time, in nanoseconds.
     */
    private void accept(Transport transport,
                        Map<NetAddress, Connection> addresses,
                        NetAddress sender,
                        boolean host,
                        long now)
    {
        admission.forget(sender);
        final Connection connection = new Connection(config.getRequestBurst(), config.getRequestRate());
        connection.start(transport, sender, now);
        connection.setPayload(buffers.getReader().getSize());
        connection.setNonce(admission.getNonce());
        connection.accept(nextPlayerId, drawToken(), tick);
        connection.setName(admission.getAdmittedName());
        connection.setHost(host);
        nextPlayerId++;
        connection.getStats().attempt();
        connection.getStats().received(buffers.getReader().getSize());
        connections.add(connection);
        addresses.put(sender, connection);
        sendAccept(connection, now);
    }

    /**
     * Takes a packet of a client with its token: the first one answers its acceptance, and its player joins.
     *
     * @param connection The connection of the client.
     */
    void confirm(Connection connection)
    {
        if (connection.getPlayer() == null)
        {
            connections.confirm(connection);
            players.join(connection);
        }
    }

    /**
     * Finds an accepted connection whose client did not answer in time.
     *
     * @param now The current time, in nanoseconds.
     * @return The connection, or {@code null} if none.
     */
    Connection findUnanswered(long now)
    {
        Connection found = null;
        for (int i = 0; found == null && i < connections.getPendingCount(); i++)
        {
            if (connections.getPending(i).isOlder(now, answerTimeout))
            {
                found = connections.getPending(i);
            }
        }
        return found;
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
     * Draws a session token: not {@code 0}, not the token of another connection.
     *
     * @return The token.
     */
    private long drawToken()
    {
        long token = tokens.nextLong();
        while (token == 0L || connections.isTokenTaken(token))
        {
            token = tokens.nextLong();
        }
        return token;
    }
}
