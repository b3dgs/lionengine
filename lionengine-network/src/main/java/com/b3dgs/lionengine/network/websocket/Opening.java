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
import java.security.SecureRandom;

import javax.net.ssl.SSLContext;

import com.b3dgs.lionengine.WorkerPool;

/**
 * Opening of a WebSocket: the host, the encryption, the request and its answer.
 */
final class Opening
{
    /** The workers. */
    private final WorkerPool workers;
    /** The connection to the host. */
    private final Dialer dialer;
    /** The request. */
    private final Handshake handshake;
    /** The bytes both ways, {@code null} until the host answered, and once given. */
    private Link link;
    /** {@code true} once the request is written. */
    private boolean requested;
    /** The protocol the server chose. */
    private String protocol = "";

    /**
     * Starts an opening.
     *
     * @param config The configuration.
     * @param workers The workers.
     * @param context The certificates trusted, {@code null} for those of the system.
     * @param random The source of the key.
     */
    Opening(WebSocketConfig config, WorkerPool workers, SSLContext context, SecureRandom random)
    {
        this.workers = workers;
        handshake = new Handshake(config, random);
        dialer = new Dialer(config, context);
        workers.submit(dialer);
    }

    /**
     * Goes on with the opening.
     *
     * @param writer Where the request is written, empty.
     * @param input Where the answer is read, in write mode, with what follows it once open.
     * @return The connection, given to the caller, {@code null} until the server accepted.
     * @throws IOException If refused.
     */
    Link advance(FrameWriter writer, ByteBuffer input) throws IOException
    {
        Link opened = null;
        if (link == null)
        {
            dial();
        }
        if (link != null && link.open())
        {
            if (!requested)
            {
                requested = true;
                writer.writeRaw(handshake.getRequest());
            }
            writer.flush(link);
            final boolean ended = link.read(input) < 0;
            if (readAnswer(input))
            {
                protocol = handshake.check();
                opened = link;
                link = null;
            }
            else if (ended)
            {
                throw new IOException("Closed by the server before its answer");
            }
        }
        return opened;
    }

    /**
     * Returns the protocol the server chose.
     *
     * @return The name, empty if none or not open yet.
     */
    String getProtocol()
    {
        return protocol;
    }

    /**
     * Releases what is not given.
     */
    void close()
    {
        dialer.close();
        if (link != null)
        {
            link.close();
            link = null;
        }
    }

    /**
     * Goes on with the connection to the host.
     *
     * @throws IOException If it cannot be reached.
     */
    private void dial() throws IOException
    {
        final SocketChannel channel = dialer.dial();
        if (channel != null)
        {
            link = dialer.getEngine() == null ? new PlainLink(channel)
                                              : new TlsLink(channel, dialer.getEngine(), workers);
        }
    }

    /**
     * Reads the answer in the bytes received.
     *
     * @param input The bytes received, in write mode.
     * @return {@code true} once whole.
     * @throws WebSocketFault If too long.
     */
    private boolean readAnswer(ByteBuffer input) throws WebSocketFault
    {
        Buffers.flip(input);
        try
        {
            return handshake.read(input);
        }
        finally
        {
            input.compact();
        }
    }
}
