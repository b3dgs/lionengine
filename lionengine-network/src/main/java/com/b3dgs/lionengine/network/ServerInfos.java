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

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Information answers of a server: the {@code INFO_REQUEST} packets of any sender, of this protocol version or of
 * another one, answered by {@code INFO_RESPONSE} through the transport they came from, at most once per 0.1 s per
 * address (REQ-NET-013, ADR-0039 sections 11 and 12, ADR-0110).
 *
 * <p>
 * A request shorter than {@value Protocol#INFO_REQUEST_SIZE} bytes (not padded) is dropped as
 * {@link DropCause#MALFORMED}, one with a token as {@link DropCause#TOKEN}; the answer fits in
 * {@value Protocol#INFO_REQUEST_SIZE} bytes, so that no answer is larger than its request. A request of another
 * protocol version, recognized by its frozen prefix, is answered with the frozen layout of {@link InfoPacket} sealed
 * with its version. Rate limit against reflection: the time of the last answer to each address is kept for
 * {@value Protocol#INFO_INTERVAL} s; a request from an address answered more recently, or from a new address while
 * {@value Protocol#INFO_ADDRESSES} addresses are kept, is dropped as {@link DropCause#LIMIT}. Runtime thread; not
 * thread-safe.
 * </p>
 */
final class ServerInfos
{
    /** Time of the last answer to each address, in nanoseconds. */
    private final Map<NetAddress, Long> answered = new HashMap<>();
    /** Holder of a received request. */
    private final InfoPacket packet = new InfoPacket();
    /** Configuration of the server. */
    private final ServerConfig config;
    /** Buffers of the packets. */
    private final PacketBuffers buffers;
    /** Connections, counted as players. */
    private final Connections connections;
    /** Players, for the server name. */
    private final ServerPlayers players;
    /** Join decisions, for the joinable state. */
    private final Admission admission;
    /** Shortest time between two answers to one address, in nanoseconds. */
    private final long interval = Protocol.nanos(Protocol.INFO_INTERVAL);

    /**
     * Creates the information answers of a server.
     *
     * @param config The configuration of the server.
     * @param buffers The buffers of the packets.
     * @param connections The connections.
     * @param players The players.
     * @param admission The join decisions.
     */
    ServerInfos(ServerConfig config,
                PacketBuffers buffers,
                Connections connections,
                ServerPlayers players,
                Admission admission)
    {
        this.config = config;
        this.buffers = buffers;
        this.connections = connections;
        this.players = players;
        this.admission = admission;
    }

    /**
     * Processes an information request of this protocol version, opened in the buffers.
     *
     * @param transport The transport it came from.
     * @param sender Its sender.
     * @param now The current time, in nanoseconds.
     * @return {@code null} if answered, otherwise the cause of its drop.
     */
    DropCause request(Transport transport, NetAddress sender, long now)
    {
        final PacketHeader header = buffers.getHeader();
        final DropCause cause;
        if (buffers.getReader().getSize() < Protocol.INFO_REQUEST_SIZE)
        {
            cause = DropCause.MALFORMED;
        }
        else if (header.getToken() != 0L)
        {
            cause = DropCause.TOKEN;
        }
        else if (packet.readRequest(buffers.getReader()) != null)
        {
            cause = DropCause.MALFORMED;
        }
        else
        {
            final int sequence = header.getSequence();
            cause = answer(transport, sender, sequence, packet.getNonce(), PacketCodec.PROTOCOL_VERSION, now);
        }
        return cause;
    }

    /**
     * Processes an information request of another protocol version, loaded in the reader of the buffers and refused
     * for its checksum: answered with the frozen layout, sealed with its version.
     *
     * @param transport The transport it came from.
     * @param sender Its sender.
     * @param now The current time, in nanoseconds.
     * @return {@code null} if answered, {@link DropCause#LIMIT} if over the rate limit.
     */
    DropCause foreignRequest(Transport transport, NetAddress sender, long now)
    {
        final byte[] request = buffers.getReader().getBuffer();
        final int version = PacketCodec.getInt(request, Protocol.VERSION_OFFSET);
        final long nonce = PacketCodec.getLong(request, Protocol.NONCE_OFFSET);
        final int sequence = PacketCodec.getInt(request, Protocol.SEQUENCE_OFFSET) >>> Short.SIZE;
        return answer(transport, sender, sequence, nonce, version, now);
    }

    /**
     * Forgets the answer times older than the rate limit interval.
     *
     * @param now The current time, in nanoseconds.
     */
    void expire(long now)
    {
        if (!answered.isEmpty())
        {
            final Iterator<Long> iterator = answered.values().iterator();
            while (iterator.hasNext())
            {
                if (Protocol.elapsed(now, iterator.next().longValue(), interval))
                {
                    iterator.remove();
                }
            }
        }
    }

    /**
     * Answers a request, unless over the rate limit.
     *
     * @param transport The transport it came from.
     * @param sender Its sender.
     * @param sequence The sequence of the request, acknowledged by the answer.
     * @param nonce The nonce of the request, echoed by the answer.
     * @param version The protocol version of the request, salting the answer.
     * @param now The current time, in nanoseconds.
     * @return {@code null} if answered, {@link DropCause#LIMIT} if over the rate limit.
     */
    private DropCause answer(Transport transport, NetAddress sender, int sequence, long nonce, int version, long now)
    {
        DropCause cause = null;
        if (isLimited(sender, now))
        {
            cause = DropCause.LIMIT;
        }
        else
        {
            final NetWriter writer = buffers.begin(PacketType.INFO_RESPONSE, 0L, 0, sequence, 0);
            InfoPacket.writeResponse(writer,
                                     nonce,
                                     config,
                                     players.getServerName(),
                                     connections.size(),
                                     admission.isJoinable());
            buffers.seal(version);
            transport.sendInformation(writer, sender);
        }
        return cause;
    }

    /**
     * Applies the rate limit to an address, keeping the time of the answer when it is not limited.
     *
     * @param sender The address.
     * @param now The current time, in nanoseconds.
     * @return {@code true} if the request must not be answered.
     */
    private boolean isLimited(NetAddress sender, long now)
    {
        final Long last = answered.get(sender);
        final boolean limited;
        if (last == null)
        {
            limited = answered.size() >= Protocol.INFO_ADDRESSES;
        }
        else
        {
            limited = !Protocol.elapsed(now, last.longValue(), interval);
        }
        if (!limited)
        {
            answered.put(sender, Long.valueOf(now));
        }
        return limited;
    }
}
