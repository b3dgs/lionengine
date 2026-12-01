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
import java.util.List;

/**
 * Game message types of the tests, their codecs and a listener that records what it receives (REQ-NET-011, ADR-0109).
 *
 * <ul>
 * <li>{@link #TEXT}: reliable text of at most 256 characters.</li>
 * <li>{@link #POSITION}: unreliable position read into one reused instance, so that receiving allocates nothing.</li>
 * <li>{@link #BLOB}: reliable bytes written one by one, for the size limits.</li>
 * <li>{@link #PING}: unreliable bytes written one by one, for the size limits.</li>
 * <li>{@link #BURST}: unreliable bytes cut into fragments, registered by the tests that use it.</li>
 * <li>{@link #COUNT}: reliable counter whose codec refuses a negative value with {@link NetReader#fail()}.</li>
 * </ul>
 */
final class TestMessages
{
    /** Longest text. */
    static final int MAX_TEXT = 256;
    /** Reliable text. */
    static final MessageType<String> TEXT = new MessageType<>("test:text", Delivery.RELIABLE, new TextCodec());
    /** Unreliable position. */
    static final MessageType<Position> POSITION = new MessageType<>("test:position",
                                                                    Delivery.UNRELIABLE,
                                                                    new PositionCodec());
    /** Reliable bytes. */
    static final MessageType<byte[]> BLOB = new MessageType<>("test:blob", Delivery.RELIABLE, new BytesCodec());
    /** Unreliable bytes. */
    static final MessageType<byte[]> PING = new MessageType<>("test:ping", Delivery.UNRELIABLE, new BytesCodec());
    /** Unreliable bytes cut into fragments, not in {@link #all()}. */
    static final MessageType<byte[]> BURST = new MessageType<>("test:burst",
                                                               Delivery.UNRELIABLE_FRAGMENTED,
                                                               new BytesCodec());
    /** Reliable counter, negative refused. */
    static final MessageType<Integer> COUNT = new MessageType<>("test:count", Delivery.RELIABLE, new CountCodec());

    /**
     * Returns the types of the tests, in registration order: reliable ranks {@code 0} text, {@code 1} blob, {@code 2}
     * count; unreliable streams {@code 0} position, {@code 1} ping.
     *
     * @return The types.
     */
    static MessageType<?>[] all()
    {
        return new MessageType<?>[]
        {
            TEXT, POSITION, BLOB, PING, COUNT
        };
    }

    /**
     * Creates bytes of a length.
     *
     * @param length The length.
     * @return The bytes, each its index.
     */
    static byte[] bytes(int length)
    {
        final byte[] bytes = new byte[length];
        for (int i = 0; i < length; i++)
        {
            bytes[i] = (byte) i;
        }
        return bytes;
    }

    /** Messages received, as text. */
    private final List<String> received = new ArrayList<>();

    /**
     * Creates an empty record.
     */
    TestMessages()
    {
        super();
    }

    /**
     * Registers listeners of every type on a server, recording what they receive.
     *
     * @param server The server.
     * @return This record.
     */
    TestMessages listen(NetworkServer server)
    {
        server.addMessageListener(TEXT, this::onText);
        server.addMessageListener(POSITION, this::onPosition);
        server.addMessageListener(BLOB, this::onBytes);
        server.addMessageListener(PING, this::onBytes);
        server.addMessageListener(COUNT, this::onCount);
        return this;
    }

    /**
     * Registers listeners of every type on a client, recording what they receive.
     *
     * @param client The client.
     * @return This record.
     */
    TestMessages listen(NetworkClient client)
    {
        client.addMessageListener(TEXT, this::onText);
        client.addMessageListener(POSITION, this::onPosition);
        client.addMessageListener(BLOB, this::onBytes);
        client.addMessageListener(PING, this::onBytes);
        client.addMessageListener(COUNT, this::onCount);
        return this;
    }

    /**
     * Records a text.
     *
     * @param senderId The sender.
     * @param text The text.
     */
    void onText(int senderId, String text)
    {
        received.add(senderId + " text " + text);
    }

    /**
     * Records a position.
     *
     * @param senderId The sender.
     * @param position The position.
     */
    void onPosition(int senderId, Position position)
    {
        received.add(senderId + " position " + position.getX() + "," + position.getY());
    }

    /**
     * Records bytes by their length.
     *
     * @param senderId The sender.
     * @param bytes The bytes.
     */
    void onBytes(int senderId, byte[] bytes)
    {
        received.add(senderId + " bytes " + bytes.length);
    }

    /**
     * Records a counter.
     *
     * @param senderId The sender.
     * @param count The counter.
     */
    void onCount(int senderId, Integer count)
    {
        received.add(senderId + " count " + count);
    }

    /**
     * Returns what was received, in order.
     *
     * @return The messages, as text.
     */
    List<String> getReceived()
    {
        return received;
    }

    /**
     * Forgets what was received.
     */
    void clear()
    {
        received.clear();
    }

    /**
     * A mutable position, reused by its codec.
     */
    static final class Position
    {
        /** Horizontal value. */
        private int x;
        /** Vertical value. */
        private int y;

        /**
         * Creates a position.
         *
         * @param x The horizontal value.
         * @param y The vertical value.
         */
        Position(int x, int y)
        {
            this.x = x;
            this.y = y;
        }

        /**
         * Sets the position.
         *
         * @param x The horizontal value.
         * @param y The vertical value.
         */
        void set(int x, int y)
        {
            this.x = x;
            this.y = y;
        }

        /**
         * Returns the horizontal value.
         *
         * @return The value.
         */
        int getX()
        {
            return x;
        }

        /**
         * Returns the vertical value.
         *
         * @return The value.
         */
        int getY()
        {
            return y;
        }
    }

    /**
     * Codec of a text.
     */
    private static final class TextCodec implements MessageCodec<String>
    {
        /**
         * Creates the codec.
         */
        TextCodec()
        {
            super();
        }

        @Override
        public void write(NetWriter writer, String message)
        {
            writer.writeString(message, MAX_TEXT);
        }

        @Override
        public String read(NetReader reader)
        {
            return reader.readString(MAX_TEXT);
        }
    }

    /**
     * Codec of a position, reading into one reused instance.
     */
    private static final class PositionCodec implements MessageCodec<Position>
    {
        /** Instance read. */
        private final Position position = new Position(0, 0);

        /**
         * Creates the codec.
         */
        PositionCodec()
        {
            super();
        }

        @Override
        public void write(NetWriter writer, Position message)
        {
            writer.writeSignedVarInt(message.getX());
            writer.writeSignedVarInt(message.getY());
        }

        @Override
        public Position read(NetReader reader)
        {
            position.set(reader.readSignedVarInt(), reader.readSignedVarInt());
            return position;
        }
    }

    /**
     * Codec of bytes, written one by one without length.
     */
    private static final class BytesCodec implements MessageCodec<byte[]>
    {
        /**
         * Creates the codec.
         */
        BytesCodec()
        {
            super();
        }

        @Override
        public void write(NetWriter writer, byte[] message)
        {
            for (final byte value : message)
            {
                writer.writeByte(value);
            }
        }

        @Override
        public byte[] read(NetReader reader)
        {
            final byte[] bytes = new byte[reader.getRemaining()];
            for (int i = 0; i < bytes.length; i++)
            {
                bytes[i] = reader.readByte();
            }
            return bytes;
        }
    }

    /**
     * Codec of a counter, refusing a negative value.
     */
    private static final class CountCodec implements MessageCodec<Integer>
    {
        /**
         * Creates the codec.
         */
        CountCodec()
        {
            super();
        }

        @Override
        public void write(NetWriter writer, Integer message)
        {
            writer.writeSignedVarInt(message.intValue());
        }

        @Override
        public Integer read(NetReader reader)
        {
            final int value = reader.readSignedVarInt();
            if (value < 0)
            {
                reader.fail();
            }
            return Integer.valueOf(value);
        }
    }
}
