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
 * The writer, reader, header and codec of a session, allocated once and reused for every packet (REQ-NET-016,
 * ADR-0103).
 *
 * <p>
 * The writer and the reader hold {@value UdpTransport#HIGHEST_MAX_PAYLOAD} bytes, the largest datagram of any
 * transport. Runtime thread; not thread-safe.
 * </p>
 */
final class PacketBuffers
{
    /** Writer of the packet being sent. */
    private final NetWriter writer = new NetWriter(UdpTransport.HIGHEST_MAX_PAYLOAD);
    /** Reader of the packet being received. */
    private final NetReader reader = new NetReader(UdpTransport.HIGHEST_MAX_PAYLOAD);
    /** Header of the packet being sent or received. */
    private final PacketHeader header = new PacketHeader();
    /** Codec of the protocol. */
    private final PacketCodec codec = new PacketCodec();

    /**
     * Creates the buffers.
     */
    PacketBuffers()
    {
        super();
    }

    /**
     * Starts a packet in the writer: its header, the checksum written by {@link #seal()}.
     *
     * @param type The type.
     * @param token The session token, {@code 0} for a join packet.
     * @param sequence The sequence number.
     * @param ack The newest sequence number received.
     * @param ackBits The sequence numbers received before the ack.
     * @return The writer, for the content.
     */
    NetWriter begin(PacketType type, long token, int sequence, int ack, int ackBits)
    {
        header.set(type, token, sequence, ack, ackBits);
        PacketCodec.begin(writer, header);
        return writer;
    }

    /**
     * Starts a join packet, without token nor sequence: sequence {@code 0}, no ack.
     *
     * @param type The type.
     * @return The writer, for the content.
     */
    NetWriter beginJoin(PacketType type)
    {
        return begin(type, 0L, 0, AckWindow.INITIAL_ACK, 0);
    }

    /**
     * Writes the checksum of the packet in the writer.
     */
    void seal()
    {
        codec.seal(writer);
    }

    /**
     * Writes the checksum of the packet in the writer, salted with another protocol version.
     *
     * @param version The protocol version.
     */
    void seal(int version)
    {
        codec.seal(writer, version);
    }

    /**
     * Opens the packet loaded in the reader, filling the header.
     *
     * @return {@code null} if it can be read, otherwise the cause of its drop.
     */
    DropCause open()
    {
        return codec.open(reader, header);
    }

    /**
     * Checks whether the packet loaded in the reader, refused for its checksum, is a connect or information request of
     * another protocol version.
     *
     * @return {@link PacketType#CONNECT_REQUEST} or {@link PacketType#INFO_REQUEST} if so, {@code null} otherwise.
     */
    PacketType getForeignRequest()
    {
        return codec.getForeignRequest(reader);
    }

    /**
     * Returns the writer.
     *
     * @return The writer.
     */
    NetWriter getWriter()
    {
        return writer;
    }

    /**
     * Returns the reader.
     *
     * @return The reader.
     */
    NetReader getReader()
    {
        return reader;
    }

    /**
     * Returns the header.
     *
     * @return The header of the packet being sent or received.
     */
    PacketHeader getHeader()
    {
        return header;
    }
}
