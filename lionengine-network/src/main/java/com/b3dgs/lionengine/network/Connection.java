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
 * State of one connection between a client and a server, on either side: the peer and the transport that reaches it,
 * the session token, the sequence numbers, the acknowledgements, the times of the last packets and the measurements
 * (REQ-NET-003, REQ-NET-006, REQ-NET-012, REQ-NET-014, ADR-0039, ADR-0103).
 *
 * <p>
 * Packets with a sequence number ({@code DATA}, {@code DISCONNECT}) carry the token and acknowledge the packets of the
 * peer; join packets carry neither. Preallocated and reused: sending and receiving allocate nothing. Runtime thread;
 * not thread-safe.
 * </p>
 */
final class Connection
{
    /** Keepalive interval, in nanoseconds. */
    private static final long KEEPALIVE = Protocol.nanos(Protocol.KEEPALIVE_INTERVAL);

    /** Sequence numbers received from the peer. */
    private final AckWindow window = new AckWindow();
    /** Packets sent to the peer. */
    private final SentPackets sent = new SentPackets();
    /** Measurements. */
    private final ConnectionStats stats = new ConnectionStats();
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
    /** Player name compared for uniqueness (server side). */
    private String key;
    /** Server tick at the acceptance. */
    private int acceptTick;
    /** Sequence number of the next packet sent. */
    private int sequence;
    /** Time of the last packet sent, in nanoseconds. */
    private long lastSend;
    /** Time of the last packet received, in nanoseconds. */
    private long lastReceive;

    /**
     * Creates a connection, started by {@link #start(Transport, NetAddress, long)}.
     */
    Connection()
    {
        super();
    }

    /**
     * Starts the connection: forgets every previous packet and measure.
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
        lastSend = now;
        lastReceive = now;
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
    }

    /**
     * Sends an empty {@code DATA} packet if nothing was sent for the keepalive interval.
     *
     * @param buffers The buffers of the session.
     * @param now The current time, in nanoseconds.
     */
    void keepAlive(PacketBuffers buffers, long now)
    {
        if (Protocol.elapsed(now, lastSend, KEEPALIVE))
        {
            begin(buffers, PacketType.DATA);
            sendSequenced(buffers, now);
        }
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
            lastReceive = now;
        }
        else
        {
            cause = DropCause.DUPLICATE;
        }
        return cause;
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
        key = Names.key(playerName);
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
     * Returns the player name compared for uniqueness (server side).
     *
     * @return The lower-case form of the name.
     */
    String getKey()
    {
        return key;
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
}
