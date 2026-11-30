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
 * The players seen by a client: its player list kept identical to the server's by the session messages, the name of
 * the server, its requests, its player events, its chat and its game messages (REQ-NET-007, REQ-NET-008, REQ-NET-009,
 * REQ-NET-010, REQ-NET-011, ADR-0039 sections 6 to 8, ADR-0108, ADR-0109).
 *
 * <p>
 * Routes the messages of the channels: a reliable message whose first byte is a session kind is read here (a malformed
 * one, or one that does not match the list, breaks the connection) and its event is delivered before the next message
 * is applied, so that a listener reads the list as that change left it; the round trips of the session stream update
 * the players in place without allocation; the other messages are game messages, read by {@link GameMessages} (an
 * invalid one breaks the connection), or given whole to the channel listener of the tests of the package when one is
 * set. Runtime thread; not thread-safe.
 * </p>
 */
final class ClientPlayers implements ChannelListener
{
    /** No text. */
    private static final String NO_TEXT = "";

    /**
     * Tells whether a name read is valid as it is.
     *
     * @param name The name read.
     * @return {@code true} if valid and trimmed.
     */
    private static boolean isValidName(String name)
    {
        return name.equals(Names.validName(name));
    }

    /** Player list. */
    private final PlayerList list = new PlayerList();
    /** Writer of the requests. */
    private final NetWriter writer = new NetWriter(SessionMessages.MAX_SIZE);
    /** Listeners and events of the client. */
    private final SessionListeners listeners = new SessionListeners();
    /** Connection to the server. */
    private final Connection connection;
    /** Game messages. */
    private final GameMessages messages;
    /** Chat. */
    private final ClientChat chat;
    /** Name of the server. */
    private String serverName = NO_TEXT;
    /** Listener of the game messages as bytes, for the tests of the package, {@code null} to read them as types. */
    private ChannelListener game;

    /**
     * Creates the players of a client.
     *
     * @param connection The connection of the client.
     * @param types The registered game message types.
     */
    ClientPlayers(Connection connection, MessageTypes types)
    {
        this.connection = connection;
        messages = new GameMessages(types);
        chat = new ClientChat(list, listeners, connection, writer);
    }

    /**
     * Returns the listeners of the client and its queue of events: connection changes, player events and chat.
     *
     * @return The listeners.
     */
    SessionListeners getListeners()
    {
        return listeners;
    }

    /**
     * Returns the game messages.
     *
     * @return The game messages.
     */
    GameMessages getMessages()
    {
        return messages;
    }

    /**
     * Sends a game message to the server.
     *
     * @param <T> The message type.
     * @param type The type, registered in the configuration.
     * @param message The message (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, the type is not registered, or the message is
     *             too large.
     */
    <T> void send(MessageType<T> type, T message)
    {
        messages.write(type, message);
        messages.checkRoom(connection);
        messages.send(connection);
    }

    /**
     * Returns the chat.
     *
     * @return The chat.
     */
    ClientChat getChat()
    {
        return chat;
    }

    /**
     * Returns the player list.
     *
     * @return The list.
     */
    PlayerList getList()
    {
        return list;
    }

    /**
     * Returns the name of the server.
     *
     * @return The name, empty before the acceptance.
     */
    String getServerName()
    {
        return serverName;
    }

    /**
     * Sets the name of the server, at the acceptance or when a join starts.
     *
     * @param name The name, empty when a join starts.
     */
    void setServerName(String name)
    {
        serverName = name;
    }

    /**
     * Sets the listener of the game messages as bytes, for the tests of the package.
     *
     * @param listener The listener, or {@code null} to read the game messages as types.
     */
    void setGameListener(ChannelListener listener)
    {
        game = listener;
    }

    /**
     * Sends a name request.
     *
     * @param name The name, as given.
     */
    void requestName(String name)
    {
        connection.sendReliable(SessionMessages.writeNameRequest(writer, name));
    }

    /**
     * Sends a property request.
     *
     * @param key The key.
     * @param value The value, or {@code null} for a removal.
     * @throws IllegalArgumentException If the key or the value is invalid.
     */
    void requestProperty(String key, String value)
    {
        if (!Names.isPropertyKey(key) || value != null && !Names.isPropertyValue(value))
        {
            throw new IllegalArgumentException("Invalid property key or value: " + key);
        }
        connection.sendReliable(SessionMessages.writePropertyRequest(writer, key, value));
    }

    /**
     * Empties the list when the connection ends, queuing a left event for each player in id order.
     *
     * @param reason The reason of the end.
     * @param text The text of the end, empty when none.
     */
    void end(DisconnectReason reason, String text)
    {
        for (int i = 0; i < list.size(); i++)
        {
            listeners.post(PlayerEvent.left(list.get(i), reason, text));
        }
        list.clear();
    }

    @Override
    public void onReliable(int senderId, NetReader message)
    {
        if (!connection.isBroken())
        {
            if (SessionMessages.isSession(message))
            {
                receive(message);
                listeners.flush();
            }
            else if (game != null)
            {
                game.onReliable(senderId, message);
            }
            else if (!messages.receiveReliable(senderId, message, connection))
            {
                connection.setBroken();
            }
        }
    }

    @Override
    public void onUnreliable(int senderId, int stream, NetReader message)
    {
        if (stream == Protocol.SESSION_STREAM)
        {
            receiveRoundTrips(message);
        }
        else if (game != null)
        {
            game.onUnreliable(senderId, stream, message);
        }
        else if (!connection.isBroken() && !messages.receiveUnreliable(senderId, stream, message, connection))
        {
            connection.setBroken();
        }
    }

    /**
     * Reads a session message of the server; breaks the connection if it is malformed or does not match the list.
     *
     * @param message The message, from its kind.
     */
    private void receive(NetReader message)
    {
        final int kind = message.readByte() & NetWriter.BYTE_MASK;
        final boolean valid;
        if (kind >= SessionMessages.CHAT_REQUEST)
        {
            valid = chat.receive(kind, message);
        }
        else
        {
            valid = receivePlayers(kind, message);
        }
        if (!valid)
        {
            connection.setBroken();
        }
    }

    /**
     * Reads a session message of the players.
     *
     * @param kind The kind, below {@link SessionMessages#CHAT_REQUEST}.
     * @param message The message, after its kind.
     * @return {@code true} if valid, {@code false} for a kind a client does not take or an invalid message.
     */
    private boolean receivePlayers(int kind, NetReader message)
    {
        final boolean valid;
        switch (kind)
        {
            case SessionMessages.JOINED -> valid = receiveJoined(message);
            case SessionMessages.LEFT -> valid = receiveLeft(message);
            case SessionMessages.RENAMED -> valid = receiveRenamed(message);
            case SessionMessages.PROPERTY_SET -> valid = receivePropertySet(message);
            case SessionMessages.PROPERTY_REMOVED -> valid = receivePropertyRemoved(message);
            case SessionMessages.SERVER_RENAMED -> valid = receiveServerName(message);
            case SessionMessages.NAME_REFUSED -> valid = receiveNameRefused(message);
            case SessionMessages.PROPERTY_REFUSED -> valid = receivePropertyRefused(message);
            default -> valid = false;
        }
        return valid;
    }

    /**
     * Reads a joined player and adds it.
     *
     * @param message The message, after its kind.
     * @return {@code true} if valid.
     */
    private boolean receiveJoined(NetReader message)
    {
        final int id = message.readVarInt();
        final String name = message.readString(ServerConfig.MAX_NAME_LENGTH);
        final boolean host = message.readBoolean();
        final int micros = message.readVarInt();
        final int count = message.readVarInt();
        boolean valid = isNewPlayer(id, name) && micros >= 0 && count >= 0 && count <= PlayerInfo.MAX_PROPERTIES;
        final PlayerInfo player = new PlayerInfo(id, name, host);
        for (int i = 0; valid && i < count; i++)
        {
            final String key = message.readString(PlayerInfo.MAX_KEY_LENGTH);
            final String value = message.readString(PlayerInfo.MAX_VALUE_LENGTH);
            valid = Names.isPropertyKey(key) && !player.hasProperty(key);
            if (valid)
            {
                player.putProperty(key, value);
            }
        }
        valid = valid && SessionMessages.isRead(message);
        if (valid)
        {
            player.setRoundTrip(Protocol.fromMicros(micros));
            list.add(player);
            listeners.post(PlayerEvent.joined(player));
        }
        return valid;
    }

    /**
     * Checks the id and the name of a joined player.
     *
     * @param id The id read.
     * @param name The name read.
     * @return {@code true} if the id is positive and not in the list, the list not full, and the name valid.
     */
    private boolean isNewPlayer(int id, String name)
    {
        return id > 0 && !list.has(id) && !list.isFull() && isValidName(name);
    }

    /**
     * Reads a player who left and removes it.
     *
     * @param message The message, after its kind.
     * @return {@code true} if valid.
     */
    private boolean receiveLeft(NetReader message)
    {
        final PlayerInfo player = list.find(message.readVarInt());
        final DisconnectReason reason = DisconnectReason.fromCode(message.readByte() & NetWriter.BYTE_MASK);
        final String text = message.readString(Protocol.MAX_TEXT);
        final boolean valid = SessionMessages.isRead(message) && player != null && reason != null;
        if (valid)
        {
            list.remove(player.getId());
            listeners.post(PlayerEvent.left(player, reason, text));
        }
        return valid;
    }

    /**
     * Reads a renamed player and renames it.
     *
     * @param message The message, after its kind.
     * @return {@code true} if valid.
     */
    private boolean receiveRenamed(NetReader message)
    {
        final PlayerInfo player = list.find(message.readVarInt());
        final String name = message.readString(ServerConfig.MAX_NAME_LENGTH);
        final boolean valid = SessionMessages.isRead(message) && player != null && isValidName(name);
        if (valid)
        {
            final String previous = player.getName();
            player.setName(name);
            listeners.post(PlayerEvent.renamed(player, previous));
        }
        return valid;
    }

    /**
     * Reads a property set and sets it.
     *
     * @param message The message, after its kind.
     * @return {@code true} if valid.
     */
    private boolean receivePropertySet(NetReader message)
    {
        final PlayerInfo player = list.find(message.readVarInt());
        final String key = message.readString(PlayerInfo.MAX_KEY_LENGTH);
        final String value = message.readString(PlayerInfo.MAX_VALUE_LENGTH);
        final boolean valid = SessionMessages.isRead(message)
                              && player != null
                              && Names.isPropertyKey(key)
                              && player.canPut(key);
        if (valid)
        {
            final String previous = player.putProperty(key, value);
            listeners.post(PlayerEvent.property(player, key, previous));
        }
        return valid;
    }

    /**
     * Reads a property removed and removes it.
     *
     * @param message The message, after its kind.
     * @return {@code true} if valid.
     */
    private boolean receivePropertyRemoved(NetReader message)
    {
        final PlayerInfo player = list.find(message.readVarInt());
        final String key = message.readString(PlayerInfo.MAX_KEY_LENGTH);
        final boolean valid = SessionMessages.isRead(message) && player != null && player.hasProperty(key);
        if (valid)
        {
            final String previous = player.removeProperty(key);
            listeners.post(PlayerEvent.property(player, key, previous));
        }
        return valid;
    }

    /**
     * Reads the new name of the server.
     *
     * @param message The message, after its kind.
     * @return {@code true} if valid.
     */
    private boolean receiveServerName(NetReader message)
    {
        final String name = message.readString(ServerConfig.MAX_NAME_LENGTH);
        final boolean valid = SessionMessages.isRead(message) && isValidName(name);
        if (valid)
        {
            serverName = name;
        }
        return valid;
    }

    /**
     * Reads the refusal of a name request.
     *
     * @param message The message, after its kind.
     * @return {@code true} if valid.
     */
    private boolean receiveNameRefused(NetReader message)
    {
        final String name = message.readString(SessionMessages.MAX_REQUESTED_NAME);
        final RejectReason reason = RejectReason.fromCode(message.readByte() & NetWriter.BYTE_MASK);
        final boolean refused = reason == RejectReason.NAME_INVALID || reason == RejectReason.NAME_TAKEN;
        final boolean valid = SessionMessages.isRead(message) && refused;
        if (valid)
        {
            listeners.post(PlayerEvent.nameRefused(name, reason));
        }
        return valid;
    }

    /**
     * Reads the refusal of a property request.
     *
     * @param message The message, after its kind.
     * @return {@code true} if valid.
     */
    private boolean receivePropertyRefused(NetReader message)
    {
        final String key = message.readString(PlayerInfo.MAX_KEY_LENGTH);
        String value = null;
        if (message.readBoolean())
        {
            value = message.readString(PlayerInfo.MAX_VALUE_LENGTH);
        }
        final String text = message.readString(Protocol.MAX_TEXT);
        final boolean valid = SessionMessages.isRead(message) && Names.isPropertyKey(key);
        if (valid)
        {
            listeners.post(PlayerEvent.propertyRefused(key, value, text));
        }
        return valid;
    }

    /**
     * Reads the round trips of the players and updates those in the list; allocates nothing. A malformed message is
     * applied up to its first failure.
     *
     * @param message The message, from its first byte.
     */
    private void receiveRoundTrips(NetReader message)
    {
        final int count = message.readVarInt();
        for (int i = 0; i < count && !message.hasFailed(); i++)
        {
            final PlayerInfo player = list.find(message.readVarInt());
            final int micros = message.readVarInt();
            if (player != null && micros >= 0 && !message.hasFailed())
            {
                player.setRoundTrip(Protocol.fromMicros(micros));
            }
        }
    }
}
