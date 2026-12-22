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
 * Receives the messages of a game message type (REQ-NET-011, ADR-0039 section 8, ADR-0109).
 *
 * <p>
 * Registered with {@link NetworkServer#addMessageListener(MessageType, MessageListener)} or
 * {@link NetworkClient#addMessageListener(MessageType, MessageListener)}; called on the runtime thread during the
 * {@code update()} of the session, once per message received, with the message read for it by the codec of the type.
 * A server receives the messages of its clients, a client those of the server; the reliable messages arrive in the
 * order the peer sent them, among the player events of the session.
 * </p>
 *
 * <p>
 * A client sends as many messages as it wants: a server that relays them, or answers each one with a reliable message
 * to every player, bounds their rate itself, as the session does for its chat and its requests, so that one player
 * cannot fill the queues of the others and disconnect them with {@link DisconnectReason#OVERFLOW} (ADR-0466).
 * </p>
 *
 * @param <T> The message type.
 * @since 11.0.0
 */
@FunctionalInterface
public interface MessageListener<T>
{
    /**
     * Receives a message.
     *
     * @param senderId The player id of the sender, {@value PlayerInfo#SERVER_ID} for the server.
     * @param message The message read by the codec, valid during the call when the codec reuses its instance.
     */
    void onMessage(int senderId, T message);
}
