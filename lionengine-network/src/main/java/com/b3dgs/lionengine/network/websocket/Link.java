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

import java.io.IOException;
import java.nio.ByteBuffer;

/**
 * The bytes of a connection to a server, plain or encrypted. Nothing blocks. Runtime thread.
 */
interface Link
{
    /**
     * Goes on with the opening.
     *
     * @return {@code true} once bytes go both ways.
     * @throws IOException If refused.
     */
    boolean open() throws IOException;

    /**
     * Reads what arrived.
     *
     * @param into The destination, in write mode.
     * @return The number of bytes read, {@code 0} if none waits, {@code -1} at the end of the stream.
     * @throws IOException If the connection is lost.
     */
    int read(ByteBuffer into) throws IOException;

    /**
     * Writes what the socket takes.
     *
     * @param from The source, in read mode, its position after the bytes taken.
     * @throws IOException If the connection is lost.
     */
    void write(ByteBuffer from) throws IOException;

    /**
     * Says goodbye if the encryption has one, and releases the socket. Never fails.
     */
    void close();
}
