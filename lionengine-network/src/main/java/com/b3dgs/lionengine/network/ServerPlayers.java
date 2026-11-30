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
 * The players of a server: its player list, the session messages that keep the lists of its clients identical to it,
 * the requests of its clients, the round trips broadcast once per second and its player events (REQ-NET-007,
 * REQ-NET-008, REQ-NET-009, ADR-0039 section 6, ADR-0108).
 *
 * <p>
 * Every change of the list is sent to every connection in the order the server makes it, then reported to the
 * {@link PlayerListener}s of the server; a joining client first receives the players already there, then its own
 * joined message with every other client. Routes the messages of the channels: a reliable message whose first byte
 * is a session kind is read here (a malformed one breaks its connection) and its event delivered before the next
 * message is applied; the messages of the session stream are dropped (a client sends none); the others reach the game
 * listener. The round trips allocate nothing. Runtime thread; not thread-safe.
 * </p>
 */
final class ServerPlayers implements ChannelListener
{
    /** No text. */
    private static final String NO_TEXT = "";
    /** Interval between two broadcasts of the round trips, in nanoseconds. */
    private static final long ROUND_TRIP_INTERVAL = Protocol.nanos(Protocol.ROUND_TRIP_INTERVAL);

    /**
     * Tells whether a session message was read whole and well.
     *
     * @param message The message.
     * @return {@code true} if not failed and fully read.
     */
    private static boolean isRead(NetReader message)
    {
        return !message.hasFailed() && message.getRemaining() == 0;
    }

    /**
     * Tells whether two optional values are the same.
     *
     * @param current The current value, or {@code null}.
     * @param value The new value, or {@code null}.
     * @return {@code true} if both are {@code null} or equal.
     */
    private static boolean isSame(String current, String value)
    {
        final boolean same;
        if (current == null)
        {
            same = value == null;
        }
        else
        {
            same = current.equals(value);
        }
        return same;
    }

    /**
     * Checks a property key.
     *
     * @param key The key.
     * @throws IllegalArgumentException If it does not match {@code [a-z][a-z0-9_-]*} with at most
     *             {@value PlayerInfo#MAX_KEY_LENGTH} characters.
     */
    private static void checkKey(String key)
    {
        if (!Names.isPropertyKey(key))
        {
            throw new IllegalArgumentException("Invalid property key: " + key);
        }
    }

    /** Player list. */
    private final PlayerList list = new PlayerList();
    /** Player listeners and events. */
    private final SessionListeners listeners = new SessionListeners();
    /** Writer of the session messages. */
    private final NetWriter writer = new NetWriter(SessionMessages.MAX_SIZE);
    /** Writer of the round trips. */
    private final NetWriter roundTrips = new NetWriter(SessionMessages.MAX_ROUND_TRIPS);
    /** Connections of the server. */
    private final Connections connections;
    /** Name of the server. */
    private String serverName;
    /** Property validator, {@code null} to accept every valid request. */
    private PropertyValidator validator;
    /** Listener of the game messages, {@code null} to drop them. */
    private ChannelListener game;
    /** Time of the last broadcast of the round trips, in nanoseconds. */
    private long lastRoundTrips;
    /** {@code true} once the time of the broadcasts started. */
    private boolean timing;

    /**
     * Creates the players of a server, without player.
     *
     * @param connections The connections of the server.
     * @param serverName The name of the server, valid and trimmed.
     */
    ServerPlayers(Connections connections, String serverName)
    {
        this.connections = connections;
        this.serverName = serverName;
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
     * Returns the player listeners.
     *
     * @return The listeners.
     */
    SessionListeners getListeners()
    {
        return listeners;
    }

    /**
     * Returns the name of the server.
     *
     * @return The name.
     */
    String getServerName()
    {
        return serverName;
    }

    /**
     * Sets the listener of the game messages.
     *
     * @param listener The listener, or {@code null} to drop them.
     */
    void setGameListener(ChannelListener listener)
    {
        game = listener;
    }

    /**
     * Sets the property validator.
     *
     * @param value The validator, or {@code null} to accept every valid request.
     */
    void setValidator(PropertyValidator value)
    {
        validator = value;
    }

    /**
     * Adds the player of a connection just accepted: sends it the players already there, then its joined message to
     * every connection, and queues its event.
     *
     * @param connection The connection, already added to the connections of the server.
     * @param name The name, trimmed, valid and free.
     * @param host {@code true} if it joined through a host transport.
     */
    void join(Connection connection, String name, boolean host)
    {
        connection.setName(name);
        final PlayerInfo player = new PlayerInfo(connection.getPlayerId(), connection.getName(), host);
        connection.setPlayer(player);
        for (int i = 0; i < list.size(); i++)
        {
            connection.sendReliable(SessionMessages.writeJoined(writer, list.get(i)));
        }
        list.add(player);
        broadcast(SessionMessages.writeJoined(writer, player));
        listeners.post(PlayerEvent.joined(player));
    }

    /**
     * Removes the player of a connection that ended: sends its left message to the other connections and queues its
     * event.
     *
     * @param connection The connection, already removed from the connections of the server.
     * @param reason The reason.
     * @param text The text, empty when none.
     */
    void leave(Connection connection, DisconnectReason reason, String text)
    {
        final PlayerInfo player = list.remove(connection.getPlayerId());
        if (player != null)
        {
            broadcast(SessionMessages.writeLeft(writer, player.getId(), reason, text));
            listeners.post(PlayerEvent.left(player, reason, text));
        }
    }

    /**
     * Removes every player when the server stops, queuing their events with {@link DisconnectReason#SERVER_SHUTDOWN}.
     */
    void shutdown()
    {
        for (int i = 0; i < list.size(); i++)
        {
            listeners.post(PlayerEvent.left(list.get(i), DisconnectReason.SERVER_SHUTDOWN, NO_TEXT));
        }
        list.clear();
    }

    /**
     * Sets a property of the player of a connection, for the server.
     *
     * @param connection The connection.
     * @param key The key.
     * @param value The value.
     * @throws IllegalArgumentException If the key or the value is invalid, or the key is new and the player already
     *             has {@value PlayerInfo#MAX_PROPERTIES} properties.
     */
    void setProperty(Connection connection, String key, String value)
    {
        checkKey(key);
        if (!Names.isPropertyValue(value))
        {
            throw new IllegalArgumentException("Property value missing, over 128 characters or with an unpaired "
                                               + "surrogate");
        }
        final PlayerInfo player = connection.getPlayer();
        if (!player.canPut(key))
        {
            throw new IllegalArgumentException("No property left for the key " + key);
        }
        setProperty(player, key, value);
    }

    /**
     * Removes a property of the player of a connection, for the server.
     *
     * @param connection The connection.
     * @param key The key.
     * @throws IllegalArgumentException If the key is invalid.
     */
    void removeProperty(Connection connection, String key)
    {
        checkKey(key);
        setProperty(connection.getPlayer(), key, null);
    }

    /**
     * Sets or removes a property, sends the change to every connection and queues its event; nothing if it changes
     * nothing.
     *
     * @param player The player, which can take the property ({@link PlayerInfo#canPut(String)}).
     * @param key The valid key.
     * @param value The valid value, or {@code null} to remove the property.
     */
    void setProperty(PlayerInfo player, String key, String value)
    {
        final String current = player.getProperty(key);
        if (!isSame(current, value))
        {
            if (value == null)
            {
                player.removeProperty(key);
            }
            else
            {
                player.putProperty(key, value);
            }
            broadcast(SessionMessages.writeProperty(writer, player.getId(), key, value));
            listeners.post(PlayerEvent.property(player, key, current));
        }
    }

    /**
     * Sets the name of the server and sends it to every connection; nothing if it is the same.
     *
     * @param name The name, trimmed if valid.
     * @throws IllegalArgumentException If the name is invalid.
     */
    void setServerName(String name)
    {
        final String valid = Names.validName(name);
        if (valid == null)
        {
            throw new IllegalArgumentException("Invalid server name: " + name);
        }
        if (!valid.equals(serverName))
        {
            serverName = valid;
            broadcast(SessionMessages.writeServerRenamed(writer, valid));
        }
    }

    /**
     * Updates and sends the round trips of the players once per second, the first time one second after the first
     * call. Allocates nothing.
     *
     * @param now The current time, in nanoseconds.
     */
    void broadcastRoundTrips(long now)
    {
        if (!timing)
        {
            timing = true;
            lastRoundTrips = now;
        }
        else if (Protocol.elapsed(now, lastRoundTrips, ROUND_TRIP_INTERVAL))
        {
            lastRoundTrips = now;
            for (int i = 0; i < connections.size(); i++)
            {
                final Connection connection = connections.get(i);
                final int micros = Protocol.micros(connection.getStats().getRoundTrip());
                connection.getPlayer().setRoundTrip(Protocol.fromMicros(micros));
            }
            if (connections.size() > 0)
            {
                SessionMessages.writeRoundTrips(roundTrips, list);
            }
            for (int i = 0; i < connections.size(); i++)
            {
                connections.get(i).sendRoundTrips(roundTrips);
            }
        }
    }

    /**
     * Delivers the player events waiting, unless a delivery is running.
     */
    void flush()
    {
        listeners.flush();
    }

    @Override
    public void onReliable(int senderId, NetReader message)
    {
        final Connection connection = find(senderId);
        if (connection != null && !connection.isBroken())
        {
            route(connection, message);
        }
    }

    @Override
    public void onUnreliable(int senderId, int stream, NetReader message)
    {
        if (stream != Protocol.SESSION_STREAM && game != null && find(senderId) != null)
        {
            game.onUnreliable(senderId, stream, message);
        }
    }

    /**
     * Routes a reliable message of a client: a session message read here, a game message to the game listener.
     *
     * @param connection The connection of the client, not broken.
     * @param message The message, from its first byte.
     */
    private void route(Connection connection, NetReader message)
    {
        if (SessionMessages.isSession(message))
        {
            if (!receive(connection, message))
            {
                connection.setBroken();
            }
            listeners.flush();
        }
        else if (game != null)
        {
            game.onReliable(connection.getPlayerId(), message);
        }
    }

    /**
     * Reads a session message of a client.
     *
     * @param connection The connection of the client.
     * @param message The message, from its kind.
     * @return {@code true} if valid, {@code false} if it breaks the protocol.
     */
    private boolean receive(Connection connection, NetReader message)
    {
        final boolean valid;
        switch (message.readByte() & NetWriter.BYTE_MASK)
        {
            case SessionMessages.NAME_REQUEST -> valid = receiveName(connection, message);
            case SessionMessages.PROPERTY_REQUEST -> valid = receiveProperty(connection, message);
            default -> valid = false;
        }
        return valid;
    }

    /**
     * Reads a name request and answers it: renamed, refused, or nothing for the current name.
     *
     * @param connection The connection of the client.
     * @param message The message, after its kind.
     * @return {@code true} if valid.
     */
    private boolean receiveName(Connection connection, NetReader message)
    {
        final String name = message.readString(SessionMessages.MAX_REQUESTED_NAME);
        final boolean valid = isRead(message);
        if (valid)
        {
            final String trimmed = Names.validName(name);
            if (trimmed == null)
            {
                connection.sendReliable(SessionMessages.writeNameRefused(writer, name, RejectReason.NAME_INVALID));
            }
            else if (isTaken(Names.key(trimmed), connection))
            {
                connection.sendReliable(SessionMessages.writeNameRefused(writer, name, RejectReason.NAME_TAKEN));
            }
            else if (!trimmed.equals(connection.getName()))
            {
                rename(connection, trimmed);
            }
        }
        return valid;
    }

    /**
     * Reads a property request and answers it: applied, refused, or nothing when it changes nothing.
     *
     * @param connection The connection of the client.
     * @param message The message, after its kind.
     * @return {@code true} if valid.
     */
    private boolean receiveProperty(Connection connection, NetReader message)
    {
        final String key = message.readString(PlayerInfo.MAX_KEY_LENGTH);
        String value = null;
        if (message.readBoolean())
        {
            value = message.readString(PlayerInfo.MAX_VALUE_LENGTH);
        }
        final boolean valid = isRead(message) && Names.isPropertyKey(key);
        final PlayerInfo player = connection.getPlayer();
        if (valid && !isSame(player.getProperty(key), value))
        {
            if (player.canPut(key))
            {
                validate(connection, key, value);
            }
            else
            {
                connection.sendReliable(SessionMessages.writePropertyRefused(writer, key, value, NO_TEXT));
            }
        }
        return valid;
    }

    /**
     * Asks the validator about a property change, then applies or refuses it.
     *
     * @param connection The connection of the client.
     * @param key The valid key.
     * @param value The valid value, or {@code null} for a removal.
     * @throws IllegalStateException If the validator returns a text longer than {@value Protocol#MAX_TEXT} characters.
     */
    private void validate(Connection connection, String key, String value)
    {
        final PlayerInfo player = connection.getPlayer();
        String text = null;
        if (validator != null)
        {
            text = validator.validate(player, key, value);
        }
        if (text == null)
        {
            setProperty(player, key, value);
        }
        else
        {
            if (text.length() > Protocol.MAX_TEXT)
            {
                throw new IllegalStateException("Refusal text over 128 characters: " + text.length());
            }
            connection.sendReliable(SessionMessages.writePropertyRefused(writer, key, value, text));
        }
    }

    /**
     * Renames the player of a connection, sends the change to every connection and queues its event.
     *
     * @param connection The connection.
     * @param name The valid name, trimmed, free.
     */
    private void rename(Connection connection, String name)
    {
        final PlayerInfo player = connection.getPlayer();
        final String previous = player.getName();
        connection.setName(name);
        player.setName(name);
        broadcast(SessionMessages.writeRenamed(writer, player));
        listeners.post(PlayerEvent.renamed(player, previous));
    }

    /**
     * Checks whether another player has a name.
     *
     * @param key The name compared for uniqueness.
     * @param connection The connection whose player is not compared.
     * @return {@code true} if another player has it.
     */
    private boolean isTaken(String key, Connection connection)
    {
        boolean taken = false;
        for (int i = 0; !taken && i < connections.size(); i++)
        {
            final Connection other = connections.get(i);
            taken = other != connection && key.equals(other.getKey());
        }
        return taken;
    }

    /**
     * Sends a session message to every connection.
     *
     * @param message The message.
     */
    private void broadcast(NetWriter message)
    {
        for (int i = 0; i < connections.size(); i++)
        {
            connections.get(i).sendReliable(message);
        }
    }

    /**
     * Finds the connection of a player.
     *
     * @param playerId The player id.
     * @return The connection, or {@code null} if no connected player has this id.
     */
    private Connection find(int playerId)
    {
        Connection found = null;
        for (int i = 0; found == null && i < connections.size(); i++)
        {
            final Connection connection = connections.get(i);
            if (connection.getPlayerId() == playerId)
            {
                found = connection;
            }
        }
        return found;
    }
}
