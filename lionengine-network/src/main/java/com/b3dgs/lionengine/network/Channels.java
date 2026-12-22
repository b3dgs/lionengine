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
 * The channels of a session: reads the entries of its received {@code DATA} packets and delivers their messages to its
 * {@link ChannelListener}, and sends what is due to each peer with a {@link DataSender} (REQ-NET-004, REQ-NET-016,
 * ADR-0106).
 *
 * <p>
 * A packet is read whole before anything is delivered ({@link DataEntries}); once its sequence number is accepted,
 * its unreliable messages are delivered in packet order when newer than the last of their stream (fragments
 * reassembled first), then its reliable messages are kept and every message in order is delivered. Each message is
 * copied into one reader of the session, which grows to the largest message delivered; delivering unreliable messages
 * allocates nothing once it has grown. Delivering stops when the session closes or leaves its peer, even from a
 * listener. Runtime thread; not thread-safe.
 * </p>
 */
final class Channels
{
    /** Entries of the packet being received. */
    private final DataEntries entries = new DataEntries();
    /** Sender of the packets. */
    private final DataSender sender;
    /** Reader of the delivered messages. */
    private NetReader message = new NetReader(Protocol.MAX_RELIABLE_SIZE);
    /** Listener, {@code null} to drop the messages. */
    private ChannelListener listener;
    /** {@code true} once the session closed. */
    private boolean stopped;
    /** {@code true} once the session left the peer whose packet is delivered. */
    private boolean cancelled;

    /**
     * Creates the channels of a session, without listener.
     *
     * @param buffers The buffers of the session.
     */
    Channels(PacketBuffers buffers)
    {
        sender = new DataSender(buffers);
    }

    /**
     * Sets the listener.
     *
     * @param listener The listener, or {@code null} to drop the messages.
     */
    void setListener(ChannelListener listener)
    {
        this.listener = listener;
    }

    /**
     * Returns the listener, for the tests of the package.
     *
     * @return The listener, or {@code null}.
     */
    ChannelListener getListener()
    {
        return listener;
    }

    /**
     * Stops delivering, when the session closes.
     */
    void stop()
    {
        stopped = true;
    }

    /**
     * Stops delivering the current packet, when the session leaves its peer; the next packet is delivered.
     */
    void cancel()
    {
        cancelled = true;
    }

    /**
     * Tells whether the messages of the current packet are still to be delivered.
     *
     * @return {@code false} once the session closed or left its peer.
     */
    private boolean isDelivering()
    {
        return !stopped && !cancelled;
    }

    /**
     * Reads and checks the entries of a received {@code DATA} packet.
     *
     * @param reader The reader of the packet, after its header.
     * @param connection The connection of its sender.
     * @return {@code null} if well-formed, {@link DropCause#MALFORMED} otherwise.
     */
    DropCause read(NetReader reader, Connection connection)
    {
        DropCause cause = null;
        if (!entries.read(reader, connection.getPayload(), connection.getReliableIn()))
        {
            cause = DropCause.MALFORMED;
        }
        return cause;
    }

    /**
     * Delivers the messages of the packet read, whose sequence number was accepted.
     *
     * @param connection The connection of its sender.
     * @param senderId The player id of the sender, {@code 0} for the server.
     * @param packet The bytes of the packet.
     * @param now The current time, in nanoseconds.
     * @return {@code true} if delivered, {@code false} if the peer broke the order of the reliable fragments.
     */
    boolean deliver(Connection connection, int senderId, byte[] packet, long now)
    {
        cancelled = false;
        final ReliableReceiver reliable = connection.getReliableIn();
        if (entries.hasReliable())
        {
            connection.setAckDue();
        }
        for (int i = 0; isDelivering() && i < entries.size(); i++)
        {
            if (entries.isReliable(i))
            {
                reliable.store(entries.getId(i),
                               entries.getIndex(i),
                               entries.getCount(i),
                               packet,
                               entries.getOffset(i),
                               entries.getLength(i));
            }
            else
            {
                deliverUnreliable(connection, senderId, i, packet, now);
            }
        }
        while (isDelivering() && reliable.poll())
        {
            final NetReader reader = load(reliable.getMessage(), 0, reliable.getLength());
            if (listener != null)
            {
                listener.onReliable(senderId, reader);
            }
        }
        return !reliable.hasFailed();
    }

    /**
     * Sends what is due to the peer of a connection: queued unreliable messages, reliable messages due, and an empty
     * {@code DATA} packet when an acknowledgement or a keepalive is due.
     *
     * @param connection The connection.
     * @param now The current time, in nanoseconds.
     */
    void flush(Connection connection, long now)
    {
        sender.flush(connection, now);
    }

    /**
     * Delivers an unreliable entry newer than the last of its stream; a fragment completes its message first.
     *
     * @param connection The connection of its sender.
     * @param senderId The player id of the sender.
     * @param entry The entry index.
     * @param packet The bytes of the packet.
     * @param now The current time, in nanoseconds.
     */
    private void deliverUnreliable(Connection connection, int senderId, int entry, byte[] packet, long now)
    {
        final UnreliableReceiver unreliable = connection.getUnreliableIn();
        final int stream = entries.getId(entry);
        final int sequence = entries.getSequence(entry);
        if (unreliable.isWanted(stream, sequence))
        {
            if (entries.getCount(entry) == 1)
            {
                unreliable.delivered(stream, sequence);
                emit(senderId, stream, load(packet, entries.getOffset(entry), entries.getLength(entry)));
            }
            else
            {
                deliverFragment(connection, senderId, entry, packet, now);
            }
        }
    }

    /**
     * Puts a fragment in its partial message and delivers the message once complete.
     *
     * @param connection The connection of its sender.
     * @param senderId The player id of the sender.
     * @param entry The entry index.
     * @param packet The bytes of the packet.
     * @param now The current time, in nanoseconds.
     */
    private void deliverFragment(Connection connection, int senderId, int entry, byte[] packet, long now)
    {
        final UnreliableReceiver unreliable = connection.getUnreliableIn();
        final int stream = entries.getId(entry);
        final int sequence = entries.getSequence(entry);
        final int fragmentSize = Entries.unreliableFragmentSize(connection.getPayload());
        final PartialMessage partial = unreliable.find(stream, sequence, entries.getCount(entry), fragmentSize, now);
        if (partial != null)
        {
            partial.put(entries.getIndex(entry), packet, entries.getOffset(entry), entries.getLength(entry));
        }
        if (partial != null && partial.isComplete())
        {
            final NetReader reader = load(partial.getData(), 0, partial.getLength());
            unreliable.delivered(stream, sequence);
            emit(senderId, stream, reader);
        }
    }

    /**
     * Calls the listener with an unreliable message.
     *
     * @param senderId The player id of the sender.
     * @param stream The stream id.
     * @param reader The reader of the message.
     */
    private void emit(int senderId, int stream, NetReader reader)
    {
        if (listener != null)
        {
            listener.onUnreliable(senderId, stream, reader);
        }
    }

    /**
     * Loads a message into the reader, which grows when the message does not fit.
     *
     * @param data The bytes.
     * @param offset The index of the first byte.
     * @param length The length.
     * @return The reader of the message.
     */
    private NetReader load(byte[] data, int offset, int length)
    {
        if (length > message.getCapacity())
        {
            message = new NetReader(Math.max(length, message.getCapacity() * 2));
        }
        message.load(data, offset, length);
        return message;
    }
}
