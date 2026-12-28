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
package com.b3dgs.lionengine.network.websocket;

import java.nio.Buffer;

/**
 * Calls of {@link java.nio.ByteBuffer} through {@link Buffer}, whose methods return {@code Buffer} on Android below
 * API 34.
 */
final class Buffers
{
    /**
     * Private constructor.
     */
    private Buffers()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Goes from writing to reading.
     *
     * @param buffer The buffer.
     */
    static void flip(Buffer buffer)
    {
        buffer.flip();
    }

    /**
     * Sets the end of what is read.
     *
     * @param buffer The buffer.
     * @param limit The end.
     */
    static void limit(Buffer buffer, int limit)
    {
        buffer.limit(limit);
    }

    /**
     * Starts to write again from the beginning.
     *
     * @param buffer The buffer.
     */
    static void clear(Buffer buffer)
    {
        buffer.clear();
    }
}
