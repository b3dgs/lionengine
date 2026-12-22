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

import java.util.Arrays;

/**
 * State of one connection between a client and a server, on either side: the peer and the transport that reaches it,
 * the session token, the sequence numbers, the acknowledgements, the times of the last packets, the measurements and
 * the channels, and on a server the player and the rate limits of its chat and of its requests (REQ-NET-003,
 * REQ-NET-004, REQ-NET-006, REQ-NET-007, REQ-NET-010, REQ-NET-012, REQ-NET-014, ADR-0039, ADR-0103, ADR-0106, ADR-0108,
 * ADR-0109, ADR-0466).
 *
 * <p>
 * Packets with a sequence number ({@code DATA}, {@code DISCONNECT}) carry the token and acknowledge the packets of the
 * peer; join packets carry neither. The datagram size of the connection is the size of the padded connect request of
 * the client: the maximum payload of the client transport, which the server transport accepts, so that no packet of
 * either side exceeds what the other receives. Preallocated and reused: sending and receiving unreliable traffic
 * allocate nothing; a queued reliable message keeps a copy of its bytes. Runtime thread; not thread-safe.
 * </p>
 */
final class Connection
{
    /** Keepalive interval, in nanoseconds. */
    private static final long KEEPALIVE = Protocol.nanos(Protocol.KEEPALIVE_INTERVAL);
    /** Error message of a missing message. */
    private static final String ERROR_MESSAGE = "Missing message";
    /** Error message of a reliable message too large. */
    private static final String ERROR_RELIABLE_SIZE = "Reliable message over "
                                                      + Protocol.MAX_RELIABLE_SIZE
                                                      + " bytes: ";
    /** Error message of an unreliable message too large. */
    private static final String ERROR_UNRELIABLE_SIZE = "Unreliable message over the fragments of the connection: ";
    /** Error message of a stream out of range. */
    private static final String ERROR_STREAM = "Stream out of [0, 254]: ";

    /** Sequence numbers received from the peer. */
    private final AckWindow window = new AckWindow();
    /** Packets sent to the peer. */
    private final SentPackets sent = new SentPackets();
    /** Measurements. */
    private final ConnectionStats stats = new ConnectionStats();
    /** Reliable messages sent to the peer. */
    private final ReliableSender reliableOut = new ReliableSender();
    /** Reliable messages received from the peer. */
    private final ReliableReceiver reliableIn = new ReliableReceiver();
    /** Unreliable messages queued for the peer. */
    private final UnreliableSender unreliableOut = new UnreliableSender();
    /** Unreliable messages received from the peer. */
    private final UnreliableReceiver unreliableIn = new UnreliableReceiver();
    /** Rate limit of the chat of the player. */
    private final RateLimit chat = RateLimit.ofChat();
    /** Rate limit of the name and property requests of the player. */
    private final RateLimit requests;
    /** Transport reaching the peer. */
    private Transport transport;
    /** Address of the peer. */
    private NetAddress peer;
    /** Session token, {@code 0} before the acceptance. */
    private long token;
    /** Nonce of the join. */
    private long nonce;
    /** Player id, {@code 0} before the acceptance. */
    private int playerId;
    /** Player name, trimmed (server side). */
    private String name;
    /** {@code true} if the client joined through a host transport (server side). */
    private boolean host;
    /** Time of the start of the connection, in nanoseconds. */
    private long startTime;
    /** Server tick at the acceptance. */
    private int acceptTick;
    /** Sequence number of the next packet sent. */
    private int sequence;
    /** Time of the last packet sent, in nanoseconds. */
    private long lastSend;
    /** Time of the last packet received, in nanoseconds. */
    private long lastReceive;
    /** Datagram size of the connection, in bytes. */
    private int payload;
    /** Packets with a sequence number received since the last one sent. */
    private int received;
    /** {@code true} when reliable messages were received since the last packet sent. */
    private boolean ackDue;
    /** {@code true} once the reliable queue overflowed. */
    private boolean overflowed;
    /** {@code true} once the peer sent a session message that breaks the protocol. */
    private boolean broken;
    /** {@code true} once the session ended the connection. */
    private boolean ended;
    /** Player of the connection, on a server once the client answered its acceptance; {@code null} on a client. */
    private PlayerInfo player;

    /**
     * Creates a connection with the default request limit, started by {@link #start(Transport, NetAddress, long)}.
     */
    Connection()
    {
        this(ServerConfig.DEFAULT_REQUEST_BURST, ServerConfig.DEFAULT_REQUEST_RATE);
    }

    /**
     * Creates a connection, started by {@link #start(Transport, NetAddress, long)}.
     *
     * @param burst The name and property requests the player may send in a row.
     * @param rate The requests given back per second.
     */
    Connection(int burst, int rate)
    {
        requests = RateLimit.ofRequests(burst, rate);
    }

    /**
     * Starts the connection: forgets every previous packet, message and measure; the datagram size is the maximum
     * payload of the transport until {@link #setPayload(int)}.
     *
     * @param transport The transport reaching the peer.
     * @param peer The address of the peer.
     * @param now The current time, in nanoseconds.
     */
    void start(Transport transport, NetAddress peer, long now)
    {
        this.transport = transport;
        this.peer = peer;
        window.reset();
        sent.reset();
        stats.reset(now);
        token = 0L;
        nonce = 0L;
        playerId = 0;
        sequence = 0;
        startTime = now;
        lastSend = now;
        lastReceive = now;
        payload = transport.getMaxPayload();
        received = 0;
        ackDue = false;
        overflowed = false;
        broken = false;
        ended = false;
        player = null;
        host = false;
        chat.reset(now);
        requests.reset(now);
        reliableOut.reset();
        reliableIn.reset();
        unreliableOut.reset();
        unreliableIn.reset();
    }

    /**
     * Sets the datagram size of the connection: on the server, the size of the connect request of the client.
     *
     * @param size The size, at most the maximum payload of the transport.
     */
    void setPayload(int size)
    {
        payload = Math.min(size, transport.getMaxPayload());
    }

    /**
     * Queues a reliable message, cut into fragments when it does not fit a packet; discarded once the queue
     * overflowed.
     *
     * @param message The writer of the message (never {@code null}), copied.
     * @throws IllegalArgumentException If the message is {@code null} or over {@value Protocol#MAX_RELIABLE_SIZE}
     *             bytes.
     */
    void sendReliable(NetWriter message)
    {
        if (message == null)
        {
            throw new IllegalArgumentException(ERROR_MESSAGE);
        }
        if (message.getSize() > Protocol.MAX_RELIABLE_SIZE)
        {
            throw new IllegalArgumentException(ERROR_RELIABLE_SIZE + message.getSize());
        }
        if (!overflowed && !reliableOut.add(Arrays.copyOf(message.getBuffer(), message.getSize()), payload))
        {
            overflowed = true;
        }
    }

    /**
     * Queues an unreliable message for the next update, with the next sequence of its stream; discarded once the
     * reliable queue overflowed.
     *
     * @param stream The stream id of the game, in {@code [0, 254]}; stream {@value Protocol#SESSION_STREAM} is the
     *            session's.
     * @param message The writer of the message (never {@code null}), copied.
     * @throws IllegalArgumentException If the message is {@code null}, the stream out of range, or the message over
     *             {@value Protocol#MAX_FRAGMENTS} fragments of the connection.
     */
    void sendUnreliable(int stream, NetWriter message)
    {
        if (message == null)
        {
            throw new IllegalArgumentException(ERROR_MESSAGE);
        }
        if (stream < 0 || stream >= Protocol.GAME_STREAMS)
        {
            throw new IllegalArgumentException(ERROR_STREAM + stream);
        }
        final int length = message.getSize();
        final int fragmentSize = Entries.unreliableFragmentSize(payload);
        final int count = Entries.fragments(length, Entries.unreliableBytes(1, length), payload, fragmentSize);
        if (count > Protocol.MAX_FRAGMENTS)
        {
            throw new IllegalArgumentException(ERROR_UNRELIABLE_SIZE + length);
        }
        if (!overflowed)
        {
            unreliableOut.add(stream, message.getBuffer(), length);
        }
    }

    /**
     * Queues the round trips of the players on the session stream, sent once by the next update; at most
     * {@value SessionMessages#MAX_ROUND_TRIPS} bytes, within the fragments of every connection.
     *
     * @param message The writer of the message, copied.
     */
    void sendRoundTrips(NetWriter message)
    {
        if (!overflowed)
        {
            unreliableOut.add(Protocol.SESSION_STREAM, message.getBuffer(), message.getSize());
        }
    }

    /**
     * Marks the connection broken: its peer sent a session message that breaks the protocol; the session ends it with
     * {@link DisconnectReason#PROTOCOL_ERROR} once its packet is delivered.
     */
    void setBroken()
    {
        broken = true;
    }

    /**
     * Tells whether the peer sent a session message that breaks the protocol.
     *
     * @return {@code true} if broken.
     */
    boolean isBroken()
    {
        return broken;
    }

    /**
     * Marks the connection ended by its session: nothing received is delivered any more.
     */
    void end()
    {
        ended = true;
    }

    /**
     * Tells whether the session ended the connection.
     *
     * @return {@code true} from its end until the next {@link #start(Transport, NetAddress, long)}.
     */
    boolean isEnded()
    {
        return ended;
    }

    /**
     * Sets the player of the connection, on a server, once the client answered its acceptance.
     *
     * @param value The player.
     */
    void setPlayer(PlayerInfo value)
    {
        player = value;
    }

    /**
     * Returns the player of the connection, on a server.
     *
     * @return The player, {@code null} on a client and before the client answered.
     */
    PlayerInfo getPlayer()
    {
        return player;
    }

    /**
     * Sends the packet held by a writer as it is: a join packet, without sequence number.
     *
     * @param writer The writer of the sealed packet.
     * @param now The current time, in nanoseconds.
     */
    void send(NetWriter writer, long now)
    {
        transport.send(writer, peer);
        stats.sent(writer.getSize());
        lastSend = now;
    }

    /**
     * Starts a packet with a sequence number: its header carries the token, the sequence and the acknowledgements.
     *
     * @param buffers The buffers of the session.
     * @param type The type, {@link PacketType#DATA} or {@link PacketType#DISCONNECT}.
     * @return The writer, for the content.
     */
    NetWriter begin(PacketBuffers buffers, PacketType type)
    {
        return buffers.begin(type, token, sequence, window.getAck(), window.getAckBits());
    }

    /**
     * Seals and sends a packet started by {@link #begin(PacketBuffers, PacketType)}, recording its sequence number.
     *
     * @param buffers The buffers of the session.
     * @param now The current time, in nanoseconds.
     */
    void sendSequenced(PacketBuffers buffers, long now)
    {
        buffers.seal();
        send(buffers.getWriter(), now);
        sent.sent(sequence, now);
        sequence = Sequences.next(sequence);
        received = 0;
        ackDue = false;
    }

    /**
     * Sends an empty {@code DATA} packet if nothing was sent for the keepalive interval, or if reliable messages were
     * received since the last packet sent, so that the peer learns of them in the same update.
     *
     * @param buffers The buffers of the session.
     * @param now The current time, in nanoseconds.
     */
    void keepAlive(PacketBuffers buffers, long now)
    {
        if (ackDue || Protocol.elapsed(now, lastSend, KEEPALIVE))
        {
            acknowledge(buffers, now);
        }
    }

    /**
     * Sends an empty {@code DATA} packet at once, which acknowledges what was received.
     *
     * @param buffers The buffers of the session.
     * @param now The current time, in nanoseconds.
     */
    void acknowledge(PacketBuffers buffers, long now)
    {
        begin(buffers, PacketType.DATA);
        sendSequenced(buffers, now);
    }

    /**
     * Tells whether {@value Protocol#ACK_PACKETS} packets were received without one sent back: their acknowledgements
     * are to be sent at once, before older ones leave the 32 ack bits.
     *
     * @return {@code true} if an empty {@code DATA} packet is due now.
     */
    boolean isAckRequired()
    {
        return received >= Protocol.ACK_PACKETS;
    }

    /**
     * Records that reliable messages were received: a packet is due in the current update.
     */
    void setAckDue()
    {
        ackDue = true;
    }

    /**
     * Tells whether the reliable queue overflowed.
     *
     * @return {@code true} if a reliable message exceeded the queue: the connection ends with
     *         {@link DisconnectReason#OVERFLOW}.
     */
    boolean isOverflowed()
    {
        return overflowed;
    }

    /**
     * Sends {@code DISCONNECT} {@value Protocol#DISCONNECT_COPIES} times with a reason.
     *
     * @param buffers The buffers of the session.
     * @param reason The reason.
     * @param text The text, at most {@value Protocol#MAX_TEXT} characters.
     * @param now The current time, in nanoseconds.
     */
    void sendDisconnect(PacketBuffers buffers, DisconnectReason reason, String text, long now)
    {
        for (int i = 0; i < Protocol.DISCONNECT_COPIES; i++)
        {
            SessionPacket.writeDisconnect(begin(buffers, PacketType.DISCONNECT), reason, text);
            sendSequenced(buffers, now);
        }
    }

    /**
     * Checks the token of a received packet with a sequence number.
     *
     * @param header The header of the packet.
     * @return {@code null} if it is the token of the connection, {@link DropCause#TOKEN} otherwise.
     */
    DropCause checkToken(PacketHeader header)
    {
        DropCause cause = null;
        if (header.getToken() != token)
        {
            cause = DropCause.TOKEN;
        }
        return cause;
    }

    /**
     * Records a received packet with a sequence number whose token and content were checked: its sequence, then the
     * acknowledgements it carries.
     *
     * @param header The header of the packet.
     * @param now The current time, in nanoseconds.
     * @return {@code null} if recorded, {@link DropCause#DUPLICATE} if the sequence was refused.
     */
    DropCause receive(PacketHeader header, long now)
    {
        DropCause cause = null;
        if (window.receive(header.getSequence()))
        {
            sent.acknowledge(header.getAck(), header.getAckBits(), now, stats);
            reliableOut.acknowledge(header.getAck(), header.getAckBits());
            lastReceive = now;
            received++;
        }
        else
        {
            cause = DropCause.DUPLICATE;
        }
        return cause;
    }

    /**
     * Takes a chat message from the rate limit of the player: a token bucket of {@value Protocol#CHAT_BURST} messages
     * refilled at one per {@value Protocol#CHAT_INTERVAL} s, measured at the time of the last packet received.
     *
     * @return {@code true} if the message may be relayed, {@code false} if it exceeds the rate.
     */
    boolean takeChat()
    {
        return chat.take(lastReceive);
    }

    /**
     * Takes a name or property request from the rate limit of the player ({@link ServerConfig#getRequestBurst()} in a
     * row, {@link ServerConfig#getRequestRate()} per second), measured at the time of the last packet received.
     *
     * @return {@code true} if the request may be examined, {@code false} if it exceeds the rate.
     */
    boolean takeRequest()
    {
        return requests.take(lastReceive);
    }

    /**
     * Records a valid join packet from the peer, which keeps the connection alive.
     *
     * @param now The current time, in nanoseconds.
     */
    void touch(long now)
    {
        lastReceive = now;
    }

    /**
     * Checks whether the peer was silent for a duration.
     *
     * @param now The current time, in nanoseconds.
     * @param timeout The duration, in nanoseconds.
     * @return {@code true} if nothing valid was received for {@code timeout}.
     */
    boolean isSilent(long now, long timeout)
    {
        return Protocol.elapsed(now, lastReceive, timeout);
    }

    /**
     * Checks whether the connection started at least a duration ago, whatever was received since.
     *
     * @param now The current time, in nanoseconds.
     * @param duration The duration, in nanoseconds.
     * @return {@code true} if {@code duration} elapsed since its start.
     */
    boolean isOlder(long now, long duration)
    {
        return Protocol.elapsed(now, startTime, duration);
    }

    /**
     * Returns the time of the last packet sent.
     *
     * @return The time, in nanoseconds.
     */
    long getLastSend()
    {
        return lastSend;
    }

    /**
     * Sets the identity given at the acceptance.
     *
     * @param id The player id.
     * @param sessionToken The session token, not {@code 0}.
     * @param tick The server tick at the acceptance.
     */
    void accept(int id, long sessionToken, int tick)
    {
        playerId = id;
        token = sessionToken;
        acceptTick = tick;
    }

    /**
     * Sets the player name (server side).
     *
     * @param playerName The name, trimmed and valid.
     */
    void setName(String playerName)
    {
        name = playerName;
    }

    /**
     * Records that the client joined through a host transport (server side).
     *
     * @param value {@code true} if so.
     */
    void setHost(boolean value)
    {
        host = value;
    }

    /**
     * Tells whether the client joined through a host transport (server side).
     *
     * @return {@code true} if its player has the host flag.
     */
    boolean isHost()
    {
        return host;
    }

    /**
     * Sets the nonce of the join.
     *
     * @param value The nonce.
     */
    void setNonce(long value)
    {
        nonce = value;
    }

    /**
     * Returns the nonce of the join.
     *
     * @return The nonce.
     */
    long getNonce()
    {
        return nonce;
    }

    /**
     * Returns the session token.
     *
     * @return The token, {@code 0} before the acceptance.
     */
    long getToken()
    {
        return token;
    }

    /**
     * Returns the player id.
     *
     * @return The id, {@code 0} before the acceptance.
     */
    int getPlayerId()
    {
        return playerId;
    }

    /**
     * Returns the player name (server side).
     *
     * @return The name, trimmed.
     */
    String getName()
    {
        return name;
    }

    /**
     * Returns the server tick at the acceptance.
     *
     * @return The tick.
     */
    int getAcceptTick()
    {
        return acceptTick;
    }

    /**
     * Returns the transport reaching the peer.
     *
     * @return The transport.
     */
    Transport getTransport()
    {
        return transport;
    }

    /**
     * Returns the address of the peer.
     *
     * @return The address.
     */
    NetAddress getPeer()
    {
        return peer;
    }

    /**
     * Returns the measurements.
     *
     * @return The measurements, updated in place.
     */
    ConnectionStats getStats()
    {
        return stats;
    }

    /**
     * Returns the sequence number of the next packet sent: the one of the open packet while it is written.
     *
     * @return The sequence number.
     */
    int getSequence()
    {
        return sequence;
    }

    /**
     * Returns the datagram size of the connection.
     *
     * @return The size, in bytes.
     */
    int getPayload()
    {
        return payload;
    }

    /**
     * Returns the reliable messages sent to the peer.
     *
     * @return The reliable sender.
     */
    ReliableSender getReliableOut()
    {
        return reliableOut;
    }

    /**
     * Returns the reliable messages received from the peer.
     *
     * @return The reliable receiver.
     */
    ReliableReceiver getReliableIn()
    {
        return reliableIn;
    }

    /**
     * Returns the unreliable messages queued for the peer.
     *
     * @return The unreliable sender.
     */
    UnreliableSender getUnreliableOut()
    {
        return unreliableOut;
    }

    /**
     * Returns the unreliable messages received from the peer.
     *
     * @return The unreliable receiver.
     */
    UnreliableReceiver getUnreliableIn()
    {
        return unreliableIn;
    }
}
