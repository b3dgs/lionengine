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
 * A chat event waiting to reach the chat listeners: a message, or on a client the notice of a message dropped by the
 * rate limit (REQ-NET-010, ADR-0109).
 *
 * @param message The message, or {@code null} for a notice.
 * @param targetId The target of the dropped message (a notice only).
 * @param text The text of the dropped message (a notice only).
 */
record ChatEvent(ChatMessage message, int targetId, String text) implements SessionEvent
{
    /**
     * Creates the event of a message.
     *
     * @param message The message.
     * @return The event.
     */
    static ChatEvent of(ChatMessage message)
    {
        return new ChatEvent(message, ChatMessage.EVERYONE, null);
    }

    /**
     * Creates the event of a message dropped by the rate limit.
     *
     * @param targetId The target of the message.
     * @param text The text of the message.
     * @return The event.
     */
    static ChatEvent limited(int targetId, String text)
    {
        return new ChatEvent(null, targetId, text);
    }

    @Override
    public void deliverTo(ConnectionListener[] connectionListeners,
                          PlayerListener[] playerListeners,
                          ChatListener[] chatListeners)
    {
        for (final ChatListener listener : chatListeners)
        {
            if (message == null)
            {
                listener.onChatLimited(targetId, text);
            }
            else
            {
                listener.onChat(message);
            }
        }
    }
}
