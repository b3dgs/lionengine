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
 * Session messages: the reliable messages whose first byte is a kind below {@value Protocol#SESSION_KINDS}, sharing the
 * reliable-ordered channel with the game messages, and the round trips on the session stream
 * {@value Protocol#SESSION_STREAM} (REQ-NET-007, REQ-NET-008, REQ-NET-009, ADR-0108).
 *
 * <p>
 * Server to client: {@link #JOINED} (id, name, host flag, round trip in microseconds, properties), {@link #LEFT} (id,
 * reason, text), {@link #RENAMED} (id, name), {@link #PROPERTY_SET} (id, key, value), {@link #PROPERTY_REMOVED} (id,
 * key), {@link #SERVER_RENAMED} (name), {@link #NAME_REFUSED} (name requested, reason) and {@link #PROPERTY_REFUSED}
 * (key, value requested, text). Client to server: {@link #NAME_REQUEST} (name) and {@link #PROPERTY_REQUEST} (key,
 * value). Ids and round trips are varints, strings have the limits of their rules, a missing value is a boolean
 * {@code false}. The kinds are frozen for protocol version {@value PacketCodec#PROTOCOL_VERSION}; the next ones are
 * free for the chat. The round trips are a varint count, then the id and the round trip of each player in id order.
 * </p>
 */
final class SessionMessages
{
    /** A player joined, or is in the list a client receives when it joins. */
    static final int JOINED = 0;
    /** A player left. */
    static final int LEFT = 1;
    /** A player was renamed. */
    static final int RENAMED = 2;
    /** A property was set. */
    static final int PROPERTY_SET = 3;
    /** A property was removed. */
    static final int PROPERTY_REMOVED = 4;
    /** The server was renamed. */
    static final int SERVER_RENAMED = 5;
    /** A name request was refused. */
    static final int NAME_REFUSED = 6;
    /** A property request was refused. */
    static final int PROPERTY_REFUSED = 7;
    /** A player requests a name. */
    static final int NAME_REQUEST = 8;
    /** A player requests a property change. */
    static final int PROPERTY_REQUEST = 9;
    /**
     * Largest session message, in bytes: a joined player with {@value PlayerInfo#MAX_PROPERTIES} properties of the
     * longest keys and values is 6,790 bytes.
     */
    static final int MAX_SIZE = 8192;
    /** Largest round trip message, in bytes: a count and, for each player, an id and a round trip of 5 bytes. */
    static final int MAX_ROUND_TRIPS = 1 + ServerConfig.HIGHEST_MAX_PLAYERS * 2 * 5;
    /** Longest name of a request, in UTF-16 code units. */
    static final int MAX_REQUESTED_NAME = Protocol.MAX_TEXT;

    /**
     * Tells whether a reliable message is a session message.
     *
     * @param message The message, from its first byte.
     * @return {@code true} if its first byte is below {@value Protocol#SESSION_KINDS}; an empty message is a game
     *         message.
     */
    static boolean isSession(NetReader message)
    {
        return message.getSize() > 0 && (message.getBuffer()[0] & NetWriter.BYTE_MASK) < Protocol.SESSION_KINDS;
    }

    /**
     * Writes a joined player.
     *
     * @param writer The writer, cleared first.
     * @param player The player.
     * @return The writer.
     */
    static NetWriter writeJoined(NetWriter writer, PlayerInfo player)
    {
        begin(writer, JOINED);
        writer.writeVarInt(player.getId());
        writer.writeString(player.getName(), ServerConfig.MAX_NAME_LENGTH);
        writer.writeBoolean(player.isHost());
        writer.writeVarInt(Protocol.micros(player.getRoundTrip()));
        final int count = player.getPropertyCount();
        writer.writeVarInt(count);
        for (int i = 0; i < count; i++)
        {
            writer.writeString(player.getPropertyKey(i), PlayerInfo.MAX_KEY_LENGTH);
            writer.writeString(player.getPropertyValue(i), PlayerInfo.MAX_VALUE_LENGTH);
        }
        return writer;
    }

    /**
     * Writes a player who left.
     *
     * @param writer The writer, cleared first.
     * @param playerId The player id.
     * @param reason The reason.
     * @param text The text, empty when none.
     * @return The writer.
     */
    static NetWriter writeLeft(NetWriter writer, int playerId, DisconnectReason reason, String text)
    {
        begin(writer, LEFT);
        writer.writeVarInt(playerId);
        writer.writeByte((byte) reason.getCode());
        writer.writeString(text, Protocol.MAX_TEXT);
        return writer;
    }

    /**
     * Writes a renamed player.
     *
     * @param writer The writer, cleared first.
     * @param player The player, with its new name.
     * @return The writer.
     */
    static NetWriter writeRenamed(NetWriter writer, PlayerInfo player)
    {
        begin(writer, RENAMED);
        writer.writeVarInt(player.getId());
        writer.writeString(player.getName(), ServerConfig.MAX_NAME_LENGTH);
        return writer;
    }

    /**
     * Writes a property set or removed.
     *
     * @param writer The writer, cleared first.
     * @param playerId The player id.
     * @param key The key.
     * @param value The value, or {@code null} if removed.
     * @return The writer.
     */
    static NetWriter writeProperty(NetWriter writer, int playerId, String key, String value)
    {
        if (value == null)
        {
            begin(writer, PROPERTY_REMOVED);
        }
        else
        {
            begin(writer, PROPERTY_SET);
        }
        writer.writeVarInt(playerId);
        writer.writeString(key, PlayerInfo.MAX_KEY_LENGTH);
        if (value != null)
        {
            writer.writeString(value, PlayerInfo.MAX_VALUE_LENGTH);
        }
        return writer;
    }

    /**
     * Writes the new name of the server.
     *
     * @param writer The writer, cleared first.
     * @param name The name.
     * @return The writer.
     */
    static NetWriter writeServerRenamed(NetWriter writer, String name)
    {
        begin(writer, SERVER_RENAMED);
        writer.writeString(name, ServerConfig.MAX_NAME_LENGTH);
        return writer;
    }

    /**
     * Writes the refusal of a name request.
     *
     * @param writer The writer, cleared first.
     * @param name The name requested.
     * @param reason The reason.
     * @return The writer.
     */
    static NetWriter writeNameRefused(NetWriter writer, String name, RejectReason reason)
    {
        begin(writer, NAME_REFUSED);
        writer.writeString(name, MAX_REQUESTED_NAME);
        writer.writeByte((byte) reason.getCode());
        return writer;
    }

    /**
     * Writes the refusal of a property request.
     *
     * @param writer The writer, cleared first.
     * @param key The key.
     * @param value The value requested, or {@code null} for a removal.
     * @param text The text, empty when none.
     * @return The writer.
     */
    static NetWriter writePropertyRefused(NetWriter writer, String key, String value, String text)
    {
        begin(writer, PROPERTY_REFUSED);
        writeKeyValue(writer, key, value);
        writer.writeString(text, Protocol.MAX_TEXT);
        return writer;
    }

    /**
     * Writes a name request.
     *
     * @param writer The writer, cleared first.
     * @param name The name, as given.
     * @return The writer.
     */
    static NetWriter writeNameRequest(NetWriter writer, String name)
    {
        begin(writer, NAME_REQUEST);
        writer.writeString(name, MAX_REQUESTED_NAME);
        return writer;
    }

    /**
     * Writes a property request.
     *
     * @param writer The writer, cleared first.
     * @param key The key.
     * @param value The value, or {@code null} for a removal.
     * @return The writer.
     */
    static NetWriter writePropertyRequest(NetWriter writer, String key, String value)
    {
        begin(writer, PROPERTY_REQUEST);
        writeKeyValue(writer, key, value);
        return writer;
    }

    /**
     * Writes the round trips of the players.
     *
     * @param writer The writer, cleared first.
     * @param players The players.
     * @return The writer.
     */
    static NetWriter writeRoundTrips(NetWriter writer, PlayerList players)
    {
        writer.clear();
        final int count = players.size();
        writer.writeVarInt(count);
        for (int i = 0; i < count; i++)
        {
            final PlayerInfo player = players.get(i);
            writer.writeVarInt(player.getId());
            writer.writeVarInt(Protocol.micros(player.getRoundTrip()));
        }
        return writer;
    }

    /**
     * Writes a key and an optional value.
     *
     * @param writer The writer.
     * @param key The key.
     * @param value The value, or {@code null}.
     */
    private static void writeKeyValue(NetWriter writer, String key, String value)
    {
        writer.writeString(key, PlayerInfo.MAX_KEY_LENGTH);
        writer.writeBoolean(value != null);
        if (value != null)
        {
            writer.writeString(value, PlayerInfo.MAX_VALUE_LENGTH);
        }
    }

    /**
     * Resets a writer and writes a kind.
     *
     * @param writer The writer.
     * @param kind The kind.
     */
    private static void begin(NetWriter writer, int kind)
    {
        writer.clear();
        writer.writeByte((byte) kind);
    }

    /**
     * Private constructor.
     */
    private SessionMessages()
    {
        throw new UnsupportedOperationException();
    }
}
