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
 * Chat of a client: its chat requests, and the messages and notices the server sends it (REQ-NET-010, ADR-0039 section
 * 7, ADR-0109).
 *
 * <p>
 * A relayed message is valid when its sender is the server or a listed player with a valid name, it is for everyone,
 * for this client or sent by it, and its text is valid; a notice when its target and its text are valid. Anything else
 * breaks the protocol.
 * </p>
 */
final class ClientChat
{
    /** Player list of the client. */
    private final PlayerList list;
    /** Listeners of the client. */
    private final SessionListeners listeners;
    /** Connection of the client. */
    private final Connection connection;
    /** Writer of the requests, shared with the players. */
    private final NetWriter writer;

    /**
     * Creates the chat of a client.
     *
     * @param list The player list of the client.
     * @param listeners The listeners of the client.
     * @param connection The connection of the client.
     * @param writer The writer of the requests.
     */
    ClientChat(PlayerList list, SessionListeners listeners, Connection connection, NetWriter writer)
    {
        this.list = list;
        this.listeners = listeners;
        this.connection = connection;
        this.writer = writer;
    }

    /**
     * Sends a chat message to the server.
     *
     * @param targetId The target, {@link ChatMessage#EVERYONE} or a player id.
     * @param text The text.
     * @throws IllegalArgumentException If the target is negative or the text is invalid.
     */
    void send(int targetId, String text)
    {
        if (targetId < 0 || !ChatMessage.isValid(text))
        {
            throw new IllegalArgumentException("Negative chat target, or text missing, empty, over 256 characters, or "
                                               + "with a control character or an unpaired surrogate");
        }
        connection.sendReliable(SessionMessages.writeChatRequest(writer, targetId, text));
    }

    /**
     * Receives a chat message of the server.
     *
     * @param kind The kind of the session message, {@link SessionMessages#CHAT} or above.
     * @param message The reader, after the kind.
     * @return {@code true} if valid, {@code false} if it breaks the protocol.
     */
    boolean receive(int kind, NetReader message)
    {
        final boolean valid;
        switch (kind)
        {
            case SessionMessages.CHAT -> valid = receiveChat(message);
            case SessionMessages.CHAT_LIMITED -> valid = receiveLimited(message);
            default -> valid = false;
        }
        return valid;
    }

    /**
     * Receives a relayed message.
     *
     * @param message The reader, after the kind.
     * @return {@code true} if valid.
     */
    private boolean receiveChat(NetReader message)
    {
        final int senderId = message.readVarInt();
        final String name = message.readString(ServerConfig.MAX_NAME_LENGTH);
        final int targetId = message.readVarInt();
        final String text = message.readString(ChatMessage.MAX_LENGTH);
        final int tick = message.readSignedVarInt();
        final boolean valid = SessionMessages.isRead(message)
                              && isSender(senderId, name)
                              && isFor(senderId, targetId)
                              && ChatMessage.isValid(text);
        if (valid)
        {
            listeners.post(ChatEvent.of(new ChatMessage(senderId, name, targetId, text, tick)));
        }
        return valid;
    }

    /**
     * Receives the notice of a message dropped by the rate limit.
     *
     * @param message The reader, after the kind.
     * @return {@code true} if valid.
     */
    private boolean receiveLimited(NetReader message)
    {
        final int targetId = message.readVarInt();
        final String text = message.readString(ChatMessage.MAX_LENGTH);
        final boolean valid = SessionMessages.isRead(message) && targetId >= 0 && ChatMessage.isValid(text);
        if (valid)
        {
            listeners.post(ChatEvent.limited(targetId, text));
        }
        return valid;
    }

    /**
     * Checks the sender of a relayed message.
     *
     * @param senderId The sender id.
     * @param name The sender name.
     * @return {@code true} if the server or a listed player, with a valid name.
     */
    private boolean isSender(int senderId, String name)
    {
        return (senderId == PlayerInfo.SERVER_ID || list.has(senderId)) && name.equals(Names.validName(name));
    }

    /**
     * Checks that a relayed message is for this client.
     *
     * @param senderId The sender id.
     * @param targetId The target.
     * @return {@code true} if for everyone, for this client, or sent by it.
     */
    private boolean isFor(int senderId, int targetId)
    {
        final int own = connection.getPlayerId();
        return targetId >= 0 && (targetId == ChatMessage.EVERYONE || targetId == own || senderId == own);
    }
}
