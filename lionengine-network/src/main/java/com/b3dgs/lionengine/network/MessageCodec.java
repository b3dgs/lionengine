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
 * Writes and reads the messages of a game message type (REQ-NET-011, ADR-0039 sections 8 and 9, ADR-0109).
 *
 * <p>
 * Called on the runtime thread: {@link #write(NetWriter, Object)} once per sending call of a session (the bytes are
 * then copied to each target), {@link #read(NetReader)} once for each {@link MessageListener} of the type during the
 * {@code update()} of the receiving session, from the bytes written. {@code read} must consume exactly what
 * {@code write} wrote: a reader that failed, or bytes left after {@code read}, end the connection of the sender with
 * {@link DisconnectReason#PROTOCOL_ERROR}; {@link NetReader#fail()} lets a codec refuse a value it reads (an index out
 * of range). A codec may return a new message or fill and return the same instance (the listeners then use it during
 * their call only), so that receiving allocates nothing; it holds no other state, being shared by every session that
 * registers its type.
 * </p>
 *
 * @param <T> The message type.
 * @since 11.0.0
 */
public interface MessageCodec<T>
{
    /**
     * Writes a message.
     *
     * @param writer The writer, positioned after the type of the message; its capacity is the limit of the message.
     * @param message The message (never {@code null}).
     * @throws IllegalArgumentException If the message does not fit (thrown by the writer).
     */
    void write(NetWriter writer, T message);

    /**
     * Reads a message.
     *
     * @param reader The reader, positioned at the first byte written by {@link #write(NetWriter, Object)}, ending
     *            after its last byte.
     * @return The message, given to a {@link MessageListener} unless the reader failed or bytes are left.
     */
    T read(NetReader reader);
}
