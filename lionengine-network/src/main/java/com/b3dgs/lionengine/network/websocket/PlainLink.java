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
import java.nio.channels.SocketChannel;

/**
 * Link that is not encrypted.
 */
final class PlainLink implements Link
{
    /** The connected channel, owned. */
    private final SocketChannel channel;

    /**
     * Creates the link.
     *
     * @param channel The connected channel, not blocking, owned.
     */
    PlainLink(SocketChannel channel)
    {
        this.channel = channel;
    }

    @Override
    public boolean open()
    {
        return true;
    }

    @Override
    public int read(ByteBuffer into) throws IOException
    {
        return channel.read(into);
    }

    @Override
    public void write(ByteBuffer from) throws IOException
    {
        channel.write(from);
    }

    @Override
    public void close()
    {
        Dialer.release(channel);
    }
}
