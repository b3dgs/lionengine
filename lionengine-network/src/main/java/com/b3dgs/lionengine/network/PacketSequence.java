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
 * Sequence numbers of a connection in both directions: numbers the packets sent, records the ones received, and tells
 * when their acknowledgements are due (REQ-NET-003, REQ-NET-004, ADR-0103, ADR-0106). Allocates nothing once created.
 * Runtime thread; not thread-safe.
 */
final class PacketSequence
{
    /** Sequence numbers received from the peer. */
    private final AckWindow window = new AckWindow();
    /** Packets sent to the peer. */
    private final SentPackets sentPackets = new SentPackets();
    /** Sequence number of the next packet sent. */
    private int sequence;
    /** Packets received since the last one sent. */
    private int received;
    /** {@code true} when reliable messages were received since the last packet sent. */
    private boolean ackDue;

    /**
     * Creates the sequence of a connection, no packet sent nor received.
     */
    PacketSequence()
    {
        super();
    }

    /**
     * Forgets every packet, for a new connection.
     */
    void reset()
    {
        window.reset();
        sentPackets.reset();
        sequence = 0;
        received = 0;
        ackDue = false;
    }

    /**
     * Starts the next packet: its header carries the token, the sequence and the acknowledgements.
     *
     * @param buffers The buffers of the session.
     * @param type The type, {@link PacketType#DATA} or {@link PacketType#DISCONNECT}.
     * @param token The session token.
     * @return The writer, for the content.
     */
    NetWriter begin(PacketBuffers buffers, PacketType type, long token)
    {
        return buffers.begin(type, token, sequence, window.getAck(), window.getAckBits());
    }

    /**
     * Records that the packet started was sent, with the acknowledgements of every packet received.
     *
     * @param now The current time, in nanoseconds.
     */
    void sent(long now)
    {
        sentPackets.sent(sequence, now);
        sequence = Sequences.next(sequence);
        received = 0;
        ackDue = false;
    }

    /**
     * Records a received packet: its sequence, then the acknowledgements it carries.
     *
     * @param header The header of the packet.
     * @param now The current time, in nanoseconds.
     * @param stats The measurements of the connection, given the round trips.
     * @return {@code false} if its sequence was refused, received before or too old: nothing changes then.
     */
    boolean receive(PacketHeader header, long now, ConnectionStats stats)
    {
        final boolean recorded = window.receive(header.getSequence());
        if (recorded)
        {
            sentPackets.acknowledge(header.getAck(), header.getAckBits(), now, stats);
            received++;
        }
        return recorded;
    }

    /**
     * Records that reliable messages were received: a packet is due in the current update.
     */
    void setAckDue()
    {
        ackDue = true;
    }

    /**
     * Tells whether reliable messages were received since the last packet sent.
     *
     * @return {@code true} if a packet is due in the current update.
     */
    boolean isAckDue()
    {
        return ackDue;
    }

    /**
     * Tells whether {@value Protocol#ACK_PACKETS} packets were received without one sent back.
     *
     * @return {@code true} if a packet is due at once.
     */
    boolean isAckRequired()
    {
        return received >= Protocol.ACK_PACKETS;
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
}
