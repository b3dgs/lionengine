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
package com.b3dgs.lionengine.classlib.web.java.nio.channels;

import java.io.IOException;
import java.nio.ByteBuffer;

import com.b3dgs.lionengine.classlib.web.java.net.TDatagramSocket;
import com.b3dgs.lionengine.classlib.web.java.net.TSocketAddress;
import com.b3dgs.lionengine.classlib.web.java.net.TSocketException;

/**
 * {@code java.nio.channels.DatagramChannel} in the browser: it never opens, and a game goes on without a network.
 *
 * @since 11.0.0
 */
public abstract class TDatagramChannel extends TSelectableChannel
{
    /**
     * Opens a channel.
     *
     * @return Never.
     * @throws IOException Always.
     */
    public static TDatagramChannel open() throws IOException
    {
        throw new TSocketException("A page has no datagram");
    }

    /**
     * Private constructor: there is none.
     */
    private TDatagramChannel()
    {
        super();
    }

    /**
     * Returns the socket of the channel.
     *
     * @return The socket.
     */
    public abstract TDatagramSocket socket();

    /**
     * Sends a datagram.
     *
     * @param data The data.
     * @param target The target.
     * @return The number of bytes sent.
     * @throws IOException If it fails.
     */
    public abstract int send(ByteBuffer data, TSocketAddress target) throws IOException;

    /**
     * Receives a datagram.
     *
     * @param data The buffer.
     * @return The sender, {@code null} without datagram.
     * @throws IOException If it fails.
     */
    public abstract TSocketAddress receive(ByteBuffer data) throws IOException;
}
