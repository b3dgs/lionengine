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
 * A peer writing and reading session packets by hand over a transport, to send what a session never sends (other
 * tokens, nonces, versions, malformed contents) and to read exactly what a session sends (ADR-0103).
 */
final class RawPeer implements AutoCloseable
{
    /** Buffers of the packets. */
    private final PacketBuffers buffers = new PacketBuffers();
    /** Holder of the session packets read. */
    private final SessionPacket packet = new SessionPacket();
    /** Holder of the requests read. */
    private final JoinRequest request = new JoinRequest();
    /** Holder of the information packets read. */
    private final InfoPacket info = new InfoPacket();
    /** Transport. */
    private final Transport transport;
    /** Cookie of the last challenge polled, {@code 0} before. */
    private long cookie;
    /** Nonce of the last challenge polled. */
    private long challenged;
    /** Sender of the last packet polled. */
    private NetAddress sender;

    /**
     * Creates a peer.
     *
     * @param transport The transport, owned by the peer.
     */
    RawPeer(Transport transport)
    {
        this.transport = transport;
    }

    /**
     * Sends a connect request of the protocol version of the engine, padded to {@code size}, with the cookie of the last
     * challenge polled if it answered the same nonce.
     *
     * @param target The destination.
     * @param config The configuration whose values the request carries.
     * @param nonce The nonce.
     * @param size The size of the request with its padding.
     */
    void request(NetAddress target, ClientConfig config, long nonce, int size)
    {
        long sent = 0L;
        if (nonce == challenged)
        {
            sent = cookie;
        }
        request(target, config, nonce, sent, size);
    }

    /**
     * Sends a connect request with a cookie.
     *
     * @param target The destination.
     * @param config The configuration whose values the request carries.
     * @param nonce The nonce.
     * @param sent The cookie.
     * @param size The size of the request with its padding.
     */
    void request(NetAddress target, ClientConfig config, long nonce, long sent, int size)
    {
        JoinRequest.write(buffers.beginJoin(PacketType.CONNECT_REQUEST), config, nonce, sent, size);
        buffers.seal();
        transport.send(buffers.getWriter(), target);
    }

    /**
     * Sends a connect request, updates the server and answers its challenge, as a client does: the server receives a
     * request with its cookie at its next update.
     *
     * @param server The server, updated once.
     * @param target Its address.
     * @param config The configuration whose values the request carries.
     * @param nonce The nonce.
     * @param size The size of the request with its padding.
     */
    void prove(NetworkServer server, NetAddress target, ClientConfig config, long nonce, int size)
    {
        request(target, config, nonce, 0L, size);
        server.update();
        pollChallenge();
        request(target, config, nonce, size);
    }

    /**
     * Polls one datagram and reads it as a challenge, whose cookie the next requests carry.
     *
     * @return The challenge read.
     * @throws AssertionError If the next datagram is not a challenge.
     */
    SessionPacket pollChallenge()
    {
        expect(PacketType.CONNECT_CHALLENGE);
        packet.readChallenge(buffers.getReader());
        cookie = packet.getCookie();
        challenged = packet.getNonce();
        return packet;
    }

    /**
     * Sends an information request with its padding.
     *
     * @param target The server.
     * @param nonce The nonce.
     * @param sequence The sequence of the request.
     * @param size The size of the request, padding included.
     */
    void info(NetAddress target, long nonce, int sequence, int size)
    {
        final NetWriter writer = buffers.begin(PacketType.INFO_REQUEST, 0L, sequence, AckWindow.INITIAL_ACK, 0);
        writer.writeInt(PacketCodec.PROTOCOL_VERSION);
        writer.writeLong(nonce);
        while (writer.getSize() < size)
        {
            writer.writeByte((byte) 0);
        }
        send(target);
    }

    /**
     * Polls an information answer.
     *
     * @return The answer read.
     * @throws AssertionError If another type or nothing.
     */
    InfoPacket pollInfo()
    {
        expect(PacketType.INFO_RESPONSE);
        if (info.readResponse(buffers.getReader()) != null)
        {
            throw new AssertionError("Malformed information answer");
        }
        return info;
    }

    /**
     * Polls an information request.
     *
     * @return The request read.
     * @throws AssertionError If another type or nothing.
     */
    InfoPacket pollInfoRequest()
    {
        expect(PacketType.INFO_REQUEST);
        info.readRequest(buffers.getReader());
        return info;
    }

    /**
     * Starts a packet, written then sent by {@link #send(NetAddress)}.
     *
     * @param type The type.
     * @param token The token.
     * @param sequence The sequence number.
     * @return The writer, for the content.
     */
    NetWriter begin(PacketType type, long token, int sequence)
    {
        return buffers.begin(type, token, sequence, AckWindow.INITIAL_ACK, 0);
    }

    /**
     * Seals and sends the packet started by {@link #begin(PacketType, long, int)}.
     *
     * @param target The destination.
     */
    void send(NetAddress target)
    {
        buffers.seal();
        transport.send(buffers.getWriter(), target);
    }

    /**
     * Sends the packet in the writer as it is, without sealing it.
     *
     * @param target The destination.
     */
    void sendUnsealed(NetAddress target)
    {
        transport.send(buffers.getWriter(), target);
    }

    /**
     * Sends a packet of a type with an empty content.
     *
     * @param target The destination.
     * @param type The type.
     * @param token The token.
     * @param sequence The sequence number.
     */
    void send(NetAddress target, PacketType type, long token, int sequence)
    {
        begin(type, token, sequence);
        send(target);
    }

    /**
     * Answers an acceptance, as a client does at once: an empty {@code DATA} packet with its token, whose sequence
     * number is older than the first ones of the tests. The server then joins the player.
     *
     * @param target The server.
     * @param token The token of the acceptance.
     */
    void answer(NetAddress target, long token)
    {
        send(target, PacketType.DATA, token, AckWindow.INITIAL_ACK - 1);
    }

    /**
     * Polls one datagram and opens it with the protocol version of the engine.
     *
     * @return Its type, or {@code null} if none waits or it does not open.
     */
    PacketType poll()
    {
        PacketType type = null;
        sender = transport.poll(buffers.getReader());
        if (sender != null && buffers.open() == null)
        {
            type = buffers.getHeader().getType();
        }
        return type;
    }

    /**
     * Polls one datagram and reads it as an acceptance.
     *
     * @return The acceptance read.
     * @throws AssertionError If the next datagram is not an acceptance.
     */
    SessionPacket pollAccept()
    {
        expect(PacketType.CONNECT_ACCEPT);
        packet.readAccept(buffers.getReader());
        return packet;
    }

    /**
     * Polls one datagram and reads it as a refusal.
     *
     * @return The refusal read.
     * @throws AssertionError If the next datagram is not a refusal.
     */
    SessionPacket pollReject()
    {
        expect(PacketType.CONNECT_REJECT);
        packet.readReject(buffers.getReader());
        return packet;
    }

    /**
     * Polls one datagram and reads it as a disconnection.
     *
     * @return The disconnection read.
     * @throws AssertionError If the next datagram is not a disconnection.
     */
    SessionPacket pollDisconnect()
    {
        expect(PacketType.DISCONNECT);
        packet.readDisconnect(buffers.getReader());
        return packet;
    }

    /**
     * Polls one datagram and reads it as a connect request.
     *
     * @return The request read.
     * @throws AssertionError If the next datagram is not a request.
     */
    JoinRequest pollRequest()
    {
        expect(PacketType.CONNECT_REQUEST);
        request.read(buffers.getReader());
        return request;
    }

    /**
     * Counts the datagrams waiting, by polling them.
     *
     * @return The number of datagrams polled.
     */
    int drain()
    {
        int count = 0;
        while (transport.poll(buffers.getReader()) != null)
        {
            count++;
        }
        return count;
    }

    /**
     * Returns the buffers.
     *
     * @return The buffers, holding the last packet polled or written.
     */
    PacketBuffers getBuffers()
    {
        return buffers;
    }

    /**
     * Returns the sender of the last packet polled.
     *
     * @return The sender, or {@code null}.
     */
    NetAddress getSender()
    {
        return sender;
    }

    /**
     * Returns the address of the peer.
     *
     * @return The address.
     */
    NetAddress getAddress()
    {
        return transport.getLocalAddress();
    }

    /**
     * Polls one datagram and checks its type.
     *
     * @param type The expected type.
     * @throws AssertionError If another type or nothing.
     */
    private void expect(PacketType type)
    {
        final PacketType polled = poll();
        if (polled != type)
        {
            throw new AssertionError("Expected " + type + " but polled " + polled);
        }
    }

    @Override
    public void close()
    {
        transport.close();
    }
}
