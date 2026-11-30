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
 * A listener of a game message type, with its type, so that the message read by the codec reaches it without cast
 * (ADR-0109).
 *
 * @param <T> The message type.
 */
final class MessageBinding<T>
{
    /** Type. */
    private final MessageType<T> type;
    /** Listener. */
    private final MessageListener<T> listener;

    /**
     * Creates a binding.
     *
     * @param type The type.
     * @param listener The listener.
     */
    MessageBinding(MessageType<T> type, MessageListener<T> listener)
    {
        this.type = type;
        this.listener = listener;
    }

    /**
     * Tells whether this binding holds a listener.
     *
     * @param other The listener.
     * @return {@code true} if it is the listener of this binding.
     */
    boolean holds(MessageListener<?> other)
    {
        return listener == other;
    }

    /**
     * Reads a message with the codec of the type, then gives it to the listener if the reader read it whole.
     *
     * @param senderId The player id of the sender.
     * @param reader The reader, positioned at the message.
     * @return {@code true} if read whole and delivered, {@code false} if the reader failed or bytes are left.
     */
    boolean deliver(int senderId, NetReader reader)
    {
        final T message = type.codec().read(reader);
        final boolean valid = !reader.hasFailed() && reader.getRemaining() == 0;
        if (valid)
        {
            listener.onMessage(senderId, message);
        }
        return valid;
    }
}
