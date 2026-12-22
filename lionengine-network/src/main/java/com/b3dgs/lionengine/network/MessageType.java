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

import com.b3dgs.lionengine.RegistryIds;

/**
 * Game message type: a registry id, a delivery and a codec (REQ-NET-011, ADR-0039 section 8, ADR-0109).
 *
 * <p>
 * A game declares its types once, usually as constants, and registers them in the same order on the server and on the
 * clients with {@link ServerConfig#withMessageTypes(MessageType...)} and
 * {@link ClientConfig#withMessageTypes(MessageType...)}; the ids, deliveries and order are part of the content hash
 * checked at join, so that a client with other types is refused with {@link RejectReason#CONTENT_MISMATCH}. Then it
 * sends messages with {@link NetworkServer#send(int, MessageType, Object)},
 * {@link NetworkServer#sendToAll(MessageType, Object)},
 * {@link NetworkServer#sendToAllExcept(int, MessageType, Object)} and
 * {@link NetworkClient#send(MessageType, Object)}, and receives them with a {@link MessageListener}. Immutable; a
 * session finds a registered type by equality (the same id, delivery and codec).
 * </p>
 *
 * @param <T> The message type.
 * @param id The registry id {@code namespace:name}, each part matching {@code [a-z][a-z0-9_-]*}, unique among the types
 *            of a session.
 * @param delivery The delivery (never {@code null}).
 * @param codec The codec (never {@code null}).
 * @since 11.0.0
 */
public record MessageType<T>(String id, Delivery delivery, MessageCodec<T> codec)
{
    /**
     * Checks the values.
     *
     * @throws IllegalArgumentException If a value is invalid ({@code null} included).
     */
    public MessageType
    {
        if (!RegistryIds.isValid(id))
        {
            throw new IllegalArgumentException("Message type id not a registry id namespace:name: " + id);
        }
        if (delivery == null || codec == null)
        {
            throw new IllegalArgumentException("Missing delivery or codec");
        }
    }

    @Override
    public String toString()
    {
        return id + " (" + delivery + ")";
    }
}
