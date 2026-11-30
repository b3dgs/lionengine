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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Channel listener of the tests: records every message received, with its sender and stream, and builds the messages
 * the tests send, whose bytes depend on a seed so that a received message tells which one it is.
 */
final class MessageLog implements ChannelListener
{
    /** Stream of a reliable message. */
    static final int RELIABLE = -1;
    /** Bit set in the first byte of a test message, so that it is a game message (ADR-0108). */
    private static final int GAME_KIND = 0x80;
    /** Multiplier of the seed in a message byte. */
    private static final int SEED_FACTOR = 31;
    /** Multiplier of the position in a message byte. */
    private static final int POSITION_FACTOR = 7;

    /**
     * Returns the bytes of a test message.
     *
     * @param seed The seed.
     * @param length The length.
     * @return The bytes.
     */
    static byte[] bytes(int seed, int length)
    {
        final byte[] bytes = new byte[length];
        for (int i = 0; i < length; i++)
        {
            bytes[i] = (byte) (seed * SEED_FACTOR + i * POSITION_FACTOR);
        }
        if (length > 0)
        {
            bytes[0] = (byte) (GAME_KIND | bytes[0]);
        }
        return bytes;
    }

    /**
     * Writes a test message.
     *
     * @param seed The seed.
     * @param length The length.
     * @return The writer of the message.
     */
    static NetWriter message(int seed, int length)
    {
        final NetWriter writer = new NetWriter(Math.max(1, length));
        writer.writeBytes(bytes(seed, length), 0, length);
        return writer;
    }

    /** Messages received, in order. */
    private final List<Received> received = new ArrayList<>();

    /**
     * Creates an empty log.
     */
    MessageLog()
    {
        super();
    }

    @Override
    public void onReliable(int senderId, NetReader message)
    {
        received.add(new Received(senderId, RELIABLE, copy(message)));
    }

    @Override
    public void onUnreliable(int senderId, int stream, NetReader message)
    {
        received.add(new Received(senderId, stream, copy(message)));
    }

    /**
     * Returns the messages of a stream.
     *
     * @param stream The stream, {@link #RELIABLE} for the reliable messages.
     * @return The messages received on it, in order.
     */
    List<byte[]> of(int stream)
    {
        final List<byte[]> messages = new ArrayList<>();
        for (final Received message : received)
        {
            if (message.stream() == stream)
            {
                messages.add(message.data());
            }
        }
        return messages;
    }

    /**
     * Returns the messages of a sender on a stream.
     *
     * @param sender The sender id.
     * @param stream The stream, {@link #RELIABLE} for the reliable messages.
     * @return The messages received, in order.
     */
    List<byte[]> of(int sender, int stream)
    {
        final List<byte[]> messages = new ArrayList<>();
        for (final Received message : received)
        {
            if (message.sender() == sender && message.stream() == stream)
            {
                messages.add(message.data());
            }
        }
        return messages;
    }

    /**
     * Returns the senders of every message.
     *
     * @return The sender ids, in order.
     */
    List<Integer> senders()
    {
        final List<Integer> senders = new ArrayList<>();
        for (final Received message : received)
        {
            senders.add(Integer.valueOf(message.sender()));
        }
        return senders;
    }

    /**
     * Returns the number of messages received.
     *
     * @return The count.
     */
    int size()
    {
        return received.size();
    }

    /**
     * Forgets the messages.
     */
    void clear()
    {
        received.clear();
    }

    /**
     * Copies the content of a reader, read from its first byte.
     *
     * @param message The reader.
     * @return The bytes.
     */
    private static byte[] copy(NetReader message)
    {
        return Arrays.copyOf(message.getBuffer(), message.getSize());
    }

    /**
     * A received message.
     */
    private static final class Received
    {
        /** Sender id. */
        private final int sender;
        /** Stream, {@link #RELIABLE} for a reliable message. */
        private final int stream;
        /** Bytes. */
        private final byte[] data;

        /**
         * Creates a received message.
         *
         * @param sender The sender id.
         * @param stream The stream, {@link #RELIABLE} for a reliable message.
         * @param data The bytes, kept.
         */
        Received(int sender, int stream, byte[] data)
        {
            this.sender = sender;
            this.stream = stream;
            this.data = data;
        }

        /**
         * Returns the sender id.
         *
         * @return The sender id.
         */
        int sender()
        {
            return sender;
        }

        /**
         * Returns the stream.
         *
         * @return The stream.
         */
        int stream()
        {
            return stream;
        }

        /**
         * Returns the bytes.
         *
         * @return The bytes.
         */
        byte[] data()
        {
            return data;
        }
    }
}
