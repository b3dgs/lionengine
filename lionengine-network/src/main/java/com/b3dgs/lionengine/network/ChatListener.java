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
 * Receives the chat of a session (REQ-NET-010, ADR-0039 section 7, ADR-0109).
 *
 * <p>
 * Registered with {@link NetworkServer#addChatListener(ChatListener)} or
 * {@link NetworkClient#addChatListener(ChatListener)}; called on the runtime thread, during the {@code update()} of the
 * session, or during {@link NetworkServer#sendChat(int, String)} for a message of the server, in one order with the
 * {@link PlayerListener} events (a message arrives after the joined event of its sender). A client receives the
 * messages to everyone, those to itself and those it sent to one player, its own messages coming back as the server
 * relayed them, so that every peer shows the same lines in the same order; a server receives every message it relays.
 * Chat events and their strings may allocate.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface ChatListener
{
    /**
     * Receives a chat message relayed by the server.
     *
     * @param message The message.
     */
    void onChat(ChatMessage message);

    /**
     * A message of this client was dropped by the rate limit of the server (a burst of 5 messages, then 1 per second);
     * called on a client only, so that the game tells its player in its own words and may send the text again later.
     * Does nothing by default.
     *
     * @param targetId The target of the message, {@link ChatMessage#EVERYONE} or a player id.
     * @param text The text of the message.
     */
    default void onChatLimited(int targetId, String text)
    {
        // Nothing by default
    }
}
