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
package com.b3dgs.lionengine.examples.network;

import com.b3dgs.lionengine.network.Delivery;
import com.b3dgs.lionengine.network.MessageCodec;
import com.b3dgs.lionengine.network.MessageType;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.PlayerInfo;

/**
 * Game message types of {@link ChatExample}, registered in the same order by the server and the clients, and their
 * relay by the server (REQ-NET-011, ADR-0109).
 *
 * <ul>
 * <li>{@link #EMOTE}: reliable, a player shows an emote; the server stamps the id of the sender and relays it to the
 * others, so that no client can speak for another.</li>
 * <li>{@link #CURSOR}: unreliable, the pointer of a player sent every step, newest wins; read into one reused instance,
 * so that receiving allocates nothing.</li>
 * </ul>
 */
final class ChatTypes
{
    /** Longest emote name. */
    static final int MAX_EMOTE = 16;
    /** Emote of a player, reliable. */
    static final MessageType<Emote> EMOTE = new MessageType<>("example:emote", Delivery.RELIABLE, new EmoteCodec());
    /** Pointer of a player, unreliable. */
    static final MessageType<Cursor> CURSOR = new MessageType<>("example:cursor",
                                                                Delivery.UNRELIABLE,
                                                                new CursorCodec());

    /** The wave emote, as a client sends it. */
    static final Emote WAVE = new Emote(PlayerInfo.SERVER_ID, "wave");

    /**
     * Registers on a server the relay of the emotes and cursors to the other players, each stamped with the id of its
     * sender.
     *
     * @param server The server.
     */
    static void relay(NetworkServer server)
    {
        server.addMessageListener(EMOTE,
                                  (sender, emote) -> server.sendToAllExcept(sender,
                                                                            EMOTE,
                                                                            new Emote(sender, emote.name())));
        server.addMessageListener(CURSOR, (sender, cursor) ->
        {
            cursor.set(sender, cursor.getX(), cursor.getY());
            server.sendToAllExcept(sender, CURSOR, cursor);
        });
    }

    /**
     * Private constructor.
     */
    private ChatTypes()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * An emote of a player.
     *
     * @param playerId The player id, stamped by the server ({@code 0} when a client sends it).
     * @param name The emote name, at most {@value ChatTypes#MAX_EMOTE} characters.
     */
    record Emote(int playerId, String name)
    {
        // Plain value.
    }

    /**
     * The pointer of a player, filled again for each message.
     */
    static final class Cursor
    {
        /** Player id, stamped by the server. */
        private int playerId;
        /** Horizontal position, in pixels. */
        private int x;
        /** Vertical position, in pixels. */
        private int y;

        /**
         * Creates a cursor at the origin.
         */
        Cursor()
        {
            super();
        }

        /**
         * Sets the cursor.
         *
         * @param playerId The player id.
         * @param x The horizontal position, in pixels.
         * @param y The vertical position, in pixels.
         */
        void set(int playerId, int x, int y)
        {
            this.playerId = playerId;
            this.x = x;
            this.y = y;
        }

        /**
         * Returns the player id.
         *
         * @return The player id.
         */
        int getPlayerId()
        {
            return playerId;
        }

        /**
         * Returns the horizontal position.
         *
         * @return The position, in pixels.
         */
        int getX()
        {
            return x;
        }

        /**
         * Returns the vertical position.
         *
         * @return The position, in pixels.
         */
        int getY()
        {
            return y;
        }
    }

    /**
     * Codec of an emote: the player id as a varint, then the name.
     */
    private static final class EmoteCodec implements MessageCodec<Emote>
    {
        /**
         * Creates the codec.
         */
        EmoteCodec()
        {
            super();
        }

        @Override
        public void write(NetWriter writer, Emote message)
        {
            writer.writeVarInt(message.playerId());
            writer.writeString(message.name(), MAX_EMOTE);
        }

        @Override
        public Emote read(NetReader reader)
        {
            return new Emote(reader.readVarInt(), reader.readString(MAX_EMOTE));
        }
    }

    /**
     * Codec of a cursor: the player id and the position as varints, read into one reused instance.
     */
    private static final class CursorCodec implements MessageCodec<Cursor>
    {
        /** Instance read, reused. */
        private final Cursor cursor = new Cursor();

        /**
         * Creates the codec.
         */
        CursorCodec()
        {
            super();
        }

        @Override
        public void write(NetWriter writer, Cursor message)
        {
            writer.writeVarInt(message.getPlayerId());
            writer.writeSignedVarInt(message.getX());
            writer.writeSignedVarInt(message.getY());
        }

        @Override
        public Cursor read(NetReader reader)
        {
            cursor.set(reader.readVarInt(), reader.readSignedVarInt(), reader.readSignedVarInt());
            return cursor;
        }
    }
}
