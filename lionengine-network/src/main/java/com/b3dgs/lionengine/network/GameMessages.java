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
 * Game messages of a session: the listeners of each registered type, the writing of a message before it is queued for
 * its targets, and the reading of the messages received (REQ-NET-011, ADR-0109).
 *
 * <p>
 * A reliable message starts with the unsigned varint of the rank of its type plus {@value Protocol#SESSION_KINDS},
 * then holds what the codec wrote, at most {@value Protocol#MAX_MESSAGE_SIZE} bytes; an unreliable message is what the
 * codec wrote, on the stream of the rank of its type, at most the largest message a packet of the connection holds
 * whole, or for {@link Delivery#UNRELIABLE_FRAGMENTED} at most {@value Protocol#MAX_FRAGMENTS} fragments and
 * {@value Protocol#MAX_MESSAGE_SIZE} bytes. A message read with a failure, with bytes left, of an unknown type or of a
 * reliable type over the limit breaks the protocol: the caller ends the connection of its sender. A type without
 * listener is not read. The codec reads the message once for each listener, from the same bytes, so that each listener
 * receives the message of its own type without cast.
 * </p>
 */
final class GameMessages
{
    /** No listener. */
    private static final MessageBinding<?>[] NO_LISTENER = new MessageBinding<?>[0];
    /** Stream of a reliable message. */
    private static final int RELIABLE = -1;

    /**
     * Finds a listener.
     *
     * @param bindings The listeners of a type.
     * @param listener The listener.
     * @return Its index, or {@code -1} if absent.
     */
    private static int find(MessageBinding<?>[] bindings, MessageListener<?> listener)
    {
        int found = -1;
        for (int i = 0; found < 0 && i < bindings.length; i++)
        {
            if (bindings[i].holds(listener))
            {
                found = i;
            }
        }
        return found;
    }

    /** Registered types. */
    private final MessageTypes types;
    /** Listeners of each type, by registration index, replaced on each change. */
    private final MessageBinding<?>[][] listeners;
    /** Writer of the message being sent, with its type code. */
    private final NetWriter writer = new NetWriter(Protocol.MAX_RELIABLE_SIZE);
    /** Stream of the message written, {@value #RELIABLE} for a reliable one. */
    private int stream = RELIABLE;
    /** {@code true} if the message written may be cut into fragments. */
    private boolean fragmented;
    /** {@code true} once the session closed. */
    private boolean stopped;

    /**
     * Creates the game messages of a session.
     *
     * @param types The registered types.
     */
    GameMessages(MessageTypes types)
    {
        this.types = types;
        listeners = new MessageBinding<?>[types.size()][];
        Arrays.fill(listeners, NO_LISTENER);
    }

    /**
     * Returns the largest unreliable game message a connection receives.
     *
     * @param connection The connection.
     * @return The bytes a codec may write: what a packet of the connection holds whole.
     */
    static int maxUnreliableSize(Connection connection)
    {
        return Entries.maxWholeUnreliable(connection.getPayload());
    }

    /**
     * Returns the largest message of {@link Delivery#UNRELIABLE_FRAGMENTED} a connection receives in a number of
     * fragments.
     *
     * @param connection The connection.
     * @param fragments The fragments, in {@code [1, }{@value Protocol#MAX_FRAGMENTS}{@code ]}.
     * @return The bytes a codec may write: one datagram for one fragment, otherwise the fragments times the fragment
     *         size of the connection, at most {@value Protocol#MAX_MESSAGE_SIZE}.
     */
    static int maxFragmentedSize(Connection connection, int fragments)
    {
        final int payload = connection.getPayload();
        final long bytes;
        if (fragments == 1)
        {
            bytes = Entries.maxWholeUnreliable(payload);
        }
        else
        {
            bytes = (long) fragments * Entries.unreliableFragmentSize(payload);
        }
        return (int) Math.min(bytes, Protocol.MAX_MESSAGE_SIZE);
    }

    /**
     * Registers a listener of a type, called after those registered before it.
     *
     * @param <T> The message type.
     * @param type The type, registered in the configuration.
     * @param listener The listener, not registered yet for this type.
     * @throws IllegalArgumentException If an argument is {@code null}, the type is not registered, or the listener is
     *             already registered for it.
     */
    <T> void addListener(MessageType<T> type, MessageListener<T> listener)
    {
        final int index = index(type);
        if (listener == null || find(listeners[index], listener) >= 0)
        {
            throw new IllegalArgumentException("Message listener is null or already registered for " + type);
        }
        final MessageBinding<?>[] current = listeners[index];
        final MessageBinding<?>[] grown = Arrays.copyOf(current, current.length + 1);
        grown[current.length] = new MessageBinding<>(type, listener);
        listeners[index] = grown;
    }

    /**
     * Unregisters a listener of a type.
     *
     * @param <T> The message type.
     * @param type The type, registered in the configuration.
     * @param listener A listener registered for this type.
     * @throws IllegalArgumentException If the type is not registered, or the listener is not registered for it.
     */
    <T> void removeListener(MessageType<T> type, MessageListener<T> listener)
    {
        final int index = index(type);
        final MessageBinding<?>[] current = listeners[index];
        final int found = find(current, listener);
        if (found < 0)
        {
            throw new IllegalArgumentException("Message listener not registered for " + type);
        }
        final MessageBinding<?>[] shrunk = Arrays.copyOf(current, current.length - 1);
        System.arraycopy(current, found + 1, shrunk, found, shrunk.length - found);
        listeners[index] = shrunk;
    }

    /**
     * Writes a message to send, then {@link #checkRoom(Connection)} and {@link #send(Connection)} for each target.
     *
     * @param <T> The message type.
     * @param type The type, registered in the configuration.
     * @param message The message (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, the type is not registered, or a reliable
     *             message is over {@value Protocol#MAX_MESSAGE_SIZE} bytes (the codec may throw it too).
     */
    <T> void write(MessageType<T> type, T message)
    {
        if (message == null)
        {
            throw new IllegalArgumentException("Missing message of " + type);
        }
        final int index = index(type);
        writer.clear();
        if (type.delivery() == Delivery.RELIABLE)
        {
            stream = RELIABLE;
            writer.writeVarInt(types.getRank(index) + Protocol.SESSION_KINDS);
        }
        else
        {
            stream = types.getRank(index);
        }
        fragmented = type.delivery() == Delivery.UNRELIABLE_FRAGMENTED;
        final int start = writer.getSize();
        type.codec().write(writer, message);
        if (writer.getSize() - start > Protocol.MAX_MESSAGE_SIZE)
        {
            throw new IllegalArgumentException("Message of " + type + " over " + Protocol.MAX_MESSAGE_SIZE
                                               + " bytes: " + (writer.getSize() - start));
        }
    }

    /**
     * Checks that the message written fits a connection: an unreliable message must fit one of its packets whole, a
     * fragmented one its {@value Protocol#MAX_FRAGMENTS} fragments (at most {@value Protocol#MAX_MESSAGE_SIZE} bytes,
     * checked by {@link #write(MessageType, Object)}).
     *
     * @param connection The connection of a target.
     * @throws IllegalArgumentException If an unreliable message is larger than the connection carries.
     */
    void checkRoom(Connection connection)
    {
        final int room;
        if (fragmented)
        {
            room = maxFragmentedSize(connection, Protocol.MAX_FRAGMENTS);
        }
        else
        {
            room = Entries.maxWholeUnreliable(connection.getPayload());
        }
        if (stream != RELIABLE && writer.getSize() > room)
        {
            throw new IllegalArgumentException("Unreliable message of " + writer.getSize() + " bytes over the " + room
                                               + " bytes player " + connection.getPlayerId() + " receives");
        }
    }

    /**
     * Queues the message written for a connection, checked with {@link #checkRoom(Connection)}.
     *
     * @param connection The connection of a target.
     */
    void send(Connection connection)
    {
        if (stream == RELIABLE)
        {
            connection.sendReliable(writer);
        }
        else
        {
            connection.sendUnreliable(stream, writer);
        }
    }

    /**
     * Stops the delivery: the session closed.
     */
    void stop()
    {
        stopped = true;
    }

    /**
     * Reads a reliable game message and gives it to the listeners of its type.
     *
     * @param senderId The player id of the sender.
     * @param message The reader of the message, from its first byte, a game byte.
     * @param connection The connection of the sender; nothing more is delivered once it ended.
     * @return {@code true} if valid, {@code false} if it breaks the protocol.
     */
    boolean receiveReliable(int senderId, NetReader message, Connection connection)
    {
        final int rank = message.readVarInt() - Protocol.SESSION_KINDS;
        final boolean valid = !message.hasFailed() && rank >= 0 && rank < types.getReliableCount();
        return valid
               && message.getRemaining() <= Protocol.MAX_MESSAGE_SIZE
               && deliver(listeners[types.getReliableIndex(rank)], senderId, message, connection);
    }

    /**
     * Reads an unreliable game message and gives it to the listeners of its type.
     *
     * @param senderId The player id of the sender.
     * @param stream The stream of the message, a game stream.
     * @param message The reader of the message, from its first byte.
     * @param connection The connection of the sender; nothing more is delivered once it ended.
     * @return {@code true} if valid, {@code false} if it breaks the protocol.
     */
    boolean receiveUnreliable(int senderId, int stream, NetReader message, Connection connection)
    {
        return stream < types.getUnreliableCount()
               && deliver(listeners[types.getUnreliableIndex(stream)], senderId, message, connection);
    }

    /**
     * Gives a message to listeners, each reading it with the codec of the type.
     *
     * @param bindings The listeners of its type, at the time of the delivery.
     * @param senderId The player id of the sender.
     * @param message The reader, positioned at the message.
     * @param connection The connection of the sender.
     * @return {@code true} if every reading was valid.
     */
    private boolean deliver(MessageBinding<?>[] bindings, int senderId, NetReader message, Connection connection)
    {
        final int start = message.getPosition();
        boolean valid = true;
        for (int i = 0; valid && isOpen(connection) && i < bindings.length; i++)
        {
            message.rewind(start);
            valid = bindings[i].deliver(senderId, message);
        }
        return valid;
    }

    /**
     * Tells whether messages are still delivered from a connection.
     *
     * @param connection The connection.
     * @return {@code true} unless the session closed or the connection ended or broke.
     */
    private boolean isOpen(Connection connection)
    {
        return !stopped && !connection.isEnded() && !connection.isBroken();
    }

    /**
     * Returns the registration index of a type.
     *
     * @param type The type.
     * @return The index.
     * @throws IllegalArgumentException If {@code null} or not registered.
     */
    private int index(MessageType<?> type)
    {
        final int index = types.indexOf(type);
        if (index < 0)
        {
            throw new IllegalArgumentException("Message type not registered in the configuration: " + type);
        }
        return index;
    }
}
