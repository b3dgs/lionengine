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
 * What the two sides of a session do alike with a connection: they receive its {@code DATA} and {@code DISCONNECT}
 * packets with the same checks, deliver its messages, and maintain it at every update (REQ-NET-003, REQ-NET-004,
 * REQ-NET-006, ADR-0103, ADR-0106, ADR-0466).
 *
 * <p>
 * Each session ends a connection its own way, for the reason the methods return: a server removes its player, a client
 * reports it to its listeners. The link owns the buffers of the session, which polls its transports into them.
 * Allocates nothing in steady state. Runtime thread; not thread-safe.
 * </p>
 */
final class SessionLink
{
    /** Holder of a received {@code DISCONNECT}. */
    private final SessionPacket packet = new SessionPacket();
    /** Buffers of the packets. */
    private final PacketBuffers buffers = new PacketBuffers();
    /** Channels of the connections. */
    private final Channels channels = new Channels(buffers);

    /**
     * Creates the link of a session.
     *
     * @param listener The listener of the messages of its connections.
     */
    SessionLink(ChannelListener listener)
    {
        channels.setListener(listener);
    }

    /**
     * Returns the buffers of the session.
     *
     * @return The buffers of the packet received and of the packet written.
     */
    PacketBuffers getBuffers()
    {
        return buffers;
    }

    /**
     * Returns the channels.
     *
     * @return The channels.
     */
    Channels getChannels()
    {
        return channels;
    }

    /**
     * Polls a transport into the buffers.
     *
     * @param transport The transport.
     * @return The sender of the packet received, {@code null} if none waits.
     */
    NetAddress poll(Transport transport)
    {
        return transport.poll(buffers.getReader());
    }

    /**
     * Opens the packet polled.
     *
     * @return {@code null} if its header is valid, otherwise the cause of its drop.
     */
    DropCause open()
    {
        return buffers.open();
    }

    /**
     * Returns the type of the packet opened.
     *
     * @return The type.
     */
    PacketType getType()
    {
        return buffers.getHeader().getType();
    }

    /**
     * Counts the packet polled in the measurements of the connection of its sender.
     *
     * @param connection The connection.
     */
    void count(Connection connection)
    {
        connection.getStats().received(buffers.getReader().getSize());
    }

    /**
     * Tells a peer that the session ends its connection.
     *
     * @param connection The connection.
     * @param reason The reason.
     * @param text The text, at most {@value Protocol#MAX_TEXT} characters.
     * @param now The current time, in nanoseconds.
     */
    void disconnect(Connection connection, DisconnectReason reason, String text, long now)
    {
        connection.sendDisconnect(buffers, reason, text, now);
    }

    /**
     * Reads a {@code DATA} packet opened in the buffers: token, entries, sequence and acknowledgements; its messages
     * are then delivered by {@link #deliver(Connection, int, long)}.
     *
     * @param connection The connection of its sender.
     * @param now The current time, in nanoseconds.
     * @return {@code null} if valid, otherwise the cause of its drop.
     */
    DropCause readData(Connection connection, long now)
    {
        DropCause cause = connection.checkToken(buffers.getHeader());
        if (cause == null)
        {
            cause = channels.read(buffers.getReader(), connection);
        }
        if (cause == null)
        {
            cause = connection.receive(buffers.getHeader(), now);
        }
        return cause;
    }

    /**
     * Delivers the messages of the {@code DATA} packet read last, then acknowledges at once when many packets came
     * without one sent back; nothing more once the connection ended during the delivery, from a listener.
     *
     * @param connection The connection of its sender.
     * @param senderId The player id of its sender, {@code 0} for the server.
     * @param now The current time, in nanoseconds.
     * @return {@link DisconnectReason#PROTOCOL_ERROR} if the peer broke the protocol, the order of the reliable
     *         fragments or a message, and the session has to end the connection, otherwise {@code null}.
     */
    DisconnectReason deliver(Connection connection, int senderId, long now)
    {
        final boolean delivered = channels.deliver(connection, senderId, buffers.getReader().getBuffer(), now);
        final boolean open = !connection.isEnded();
        DisconnectReason reason = null;
        if (open && (!delivered || connection.isBroken()))
        {
            reason = DisconnectReason.PROTOCOL_ERROR;
        }
        else if (open && connection.isAckRequired())
        {
            connection.acknowledge(buffers, now);
        }
        return reason;
    }

    /**
     * Reads a {@code DISCONNECT} packet opened in the buffers: token, content, sequence.
     *
     * @param connection The connection of its sender.
     * @param now The current time, in nanoseconds.
     * @return {@code null} if valid (its reason and text then read with {@link #getDisconnectReason()} and
     *         {@link #getDisconnectText()}), otherwise the cause of its drop.
     */
    DropCause readDisconnect(Connection connection, long now)
    {
        DropCause cause = connection.checkToken(buffers.getHeader());
        if (cause == null)
        {
            cause = packet.readDisconnect(buffers.getReader());
        }
        if (cause == null)
        {
            cause = connection.receive(buffers.getHeader(), now);
        }
        return cause;
    }

    /**
     * Returns the reason of the last {@code DISCONNECT} read.
     *
     * @return The reason.
     */
    DisconnectReason getDisconnectReason()
    {
        return packet.getDisconnectReason();
    }

    /**
     * Returns the text of the last {@code DISCONNECT} read.
     *
     * @return The text, empty when none.
     */
    String getDisconnectText()
    {
        return packet.getText();
    }

    /**
     * Maintains a connection at an update: measures the silence of its peer, then sends what is due and measures the
     * byte rates, unless it has to end.
     *
     * @param connection The connection.
     * @param now The current time, in nanoseconds.
     * @param timeout The longest silence of the peer, in nanoseconds.
     * @return {@link DisconnectReason#TIMEOUT} if the peer is silent for the timeout,
     *         {@link DisconnectReason#OVERFLOW} if its reliable queue overflowed, and the session has to end the
     *         connection, otherwise {@code null}.
     */
    DisconnectReason maintain(Connection connection, long now, long timeout)
    {
        DisconnectReason reason = null;
        connection.measureSilence(now);
        if (connection.isSilent(now, timeout))
        {
            reason = DisconnectReason.TIMEOUT;
        }
        else if (connection.isOverflowed())
        {
            reason = DisconnectReason.OVERFLOW;
        }
        else
        {
            channels.flush(connection, now);
            connection.getStats().measureRates(now);
        }
        return reason;
    }
}
