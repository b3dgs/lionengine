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
 * Chat of a server: the rate limit and the filter of the messages of the players, their relay to their targets, and
 * the messages of the server (REQ-NET-010, ADR-0039 section 7, ADR-0109).
 *
 * <p>
 * A message of a player is checked in this order: the token bucket of the player (a burst of
 * {@value Protocol#CHAT_BURST}, refilled at one per {@value Protocol#CHAT_INTERVAL} s; an excess message is answered
 * to its sender alone by {@link SessionMessages#CHAT_LIMITED}), the target (everyone or a connected player, otherwise
 * dropped), then the {@link ChatFilter}. A relayed message reaches every client when it is for everyone, otherwise its
 * target and its sender, then the {@link ChatListener}s of the server.
 * </p>
 */
final class ServerChat
{
    /** Connections of the server. */
    private final Connections connections;
    /** Listeners of the server. */
    private final SessionListeners listeners;
    /** Writer of the session messages, shared with the players. */
    private final NetWriter writer;
    /** Filter, or {@code null}. */
    private ChatFilter filter;
    /** Current server tick. */
    private int tick;

    /**
     * Creates the chat of a server.
     *
     * @param connections The connections of the server.
     * @param listeners The listeners of the server.
     * @param writer The writer of the session messages.
     */
    ServerChat(Connections connections, SessionListeners listeners, NetWriter writer)
    {
        this.connections = connections;
        this.listeners = listeners;
        this.writer = writer;
    }

    /**
     * Sets the filter.
     *
     * @param value The filter, or {@code null} to relay the messages unchanged.
     */
    void setFilter(ChatFilter value)
    {
        filter = value;
    }

    /**
     * Sets the current server tick, carried by the messages relayed from now on.
     *
     * @param value The tick.
     */
    void setTick(int value)
    {
        tick = value;
    }

    /**
     * Sends a message of the server, not filtered nor limited; the event is queued for the listeners.
     *
     * @param serverName The current server name.
     * @param targetId The target, {@link ChatMessage#EVERYONE} or a connected player.
     * @param text The text.
     * @throws IllegalArgumentException If the text is invalid or the target is not everyone nor a connected player.
     */
    void send(String serverName, int targetId, String text)
    {
        if (!ChatMessage.isValid(text))
        {
            throw new IllegalArgumentException("Chat text missing, empty, over 256 characters, or with a control "
                                               + "character or an unpaired surrogate");
        }
        if (targetId != ChatMessage.EVERYONE && find(targetId) == null)
        {
            throw new IllegalArgumentException("No connected player with id " + targetId);
        }
        relay(new ChatMessage(PlayerInfo.SERVER_ID, serverName, targetId, text, tick));
    }

    /**
     * Receives the chat request of a player.
     *
     * @param connection The connection of the player.
     * @param message The reader, after the kind.
     * @return {@code true} if valid, {@code false} if it breaks the protocol.
     * @throws IllegalStateException If the filter returns an invalid text.
     */
    boolean receive(Connection connection, NetReader message)
    {
        final int targetId = message.readVarInt();
        final String text = message.readString(ChatMessage.MAX_LENGTH);
        final boolean valid = SessionMessages.isRead(message) && targetId >= 0 && ChatMessage.isValid(text);
        if (valid)
        {
            if (!connection.takeChat())
            {
                connection.sendReliable(SessionMessages.writeChatLimited(writer, targetId, text));
            }
            else if (targetId == ChatMessage.EVERYONE || find(targetId) != null)
            {
                filter(new ChatMessage(connection.getPlayerId(), connection.getName(), targetId, text, tick));
            }
        }
        return valid;
    }

    /**
     * Passes a message of a player to the filter, then relays what it returns.
     *
     * @param message The message.
     * @throws IllegalStateException If the filter returns an invalid text.
     */
    private void filter(ChatMessage message)
    {
        String text = message.getText();
        if (filter != null)
        {
            text = filter.filter(message);
        }
        if (text != null && !ChatMessage.isValid(text))
        {
            throw new IllegalStateException("Chat filter text empty, over 256 characters, or with a control character "
                                            + "or an unpaired surrogate");
        }
        if (text != null && text.equals(message.getText()))
        {
            relay(message);
        }
        else if (text != null)
        {
            relay(new ChatMessage(message.getSenderId(),
                                  message.getSenderName(),
                                  message.getTargetId(),
                                  text,
                                  message.getTick()));
        }
    }

    /**
     * Sends a message to its targets and queues its event.
     *
     * @param message The message.
     */
    private void relay(ChatMessage message)
    {
        SessionMessages.writeChat(writer, message);
        final int targetId = message.getTargetId();
        final int senderId = message.getSenderId();
        for (int i = 0; i < connections.size(); i++)
        {
            final Connection connection = connections.get(i);
            final int playerId = connection.getPlayerId();
            if (targetId == ChatMessage.EVERYONE || playerId == targetId || playerId == senderId)
            {
                connection.sendReliable(writer);
            }
        }
        listeners.post(ChatEvent.of(message));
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
