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

import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetReader;

/**
 * Connection of a client to a {@link WebSocketServerTransport}: its request, then its datagrams, one per binary
 * message. It never fails: a connection lost, silent or that breaks the protocol is closed.
 */
final class WebSocketPeer
{
    /** Longest time to send the request, in nanoseconds. */
    static final long OPENING = 10_000_000_000L;
    /** Longest silence of a client, in nanoseconds: a session ends long before. */
    static final long SILENCE = 60_000_000_000L;
    /** Most bytes that wait for the client: a datagram beyond is lost, as on a network that is full. */
    static final int OUTPUT_SIZE = 65_536;
    /** Code that refuses a text. */
    private static final int UNSUPPORTED = 1003;
    /** Size of the input buffer, in bytes. */
    private static final int INPUT_SIZE = 8192;
    /** Largest message read, in bytes: a client that sends more is left. */
    private static final int MAX_MESSAGE = 65_536;

    /** The bytes both ways, owned. */
    private final Link link;
    /** The address of the client. */
    private final NetAddress address;
    /** The largest datagram, in bytes. */
    private final int maxPayload;
    /** The request. */
    private final Acceptance acceptance = new Acceptance();
    /** The messages received. */
    private final FrameReader reader = new FrameReader(MAX_MESSAGE, true);
    /** The bytes to send. */
    private final FrameWriter writer = new FrameWriter(null);
    /** The bytes received, in write mode. */
    private final ByteBuffer input = ByteBuffer.allocate(INPUT_SIZE);
    /** The start of the connection, then the last sign of the client. */
    private long since;
    /** {@code true} once the request is accepted. */
    private boolean open;
    /** {@code true} once a datagram was received. */
    private boolean used;
    /** {@code true} once closed. */
    private boolean closed;
    /** Datagrams dropped for their size. */
    private int oversized;
    /** Last failure, kept for diagnosis, {@code null} if none. */
    private IOException failure;

    /**
     * Creates a connection.
     *
     * @param link The bytes both ways, owned.
     * @param address The address of the client.
     * @param maxPayload The largest datagram, in bytes.
     * @param now The time, in nanoseconds.
     */
    WebSocketPeer(Link link, NetAddress address, int maxPayload, long now)
    {
        this.link = link;
        this.address = address;
        this.maxPayload = maxPayload;
        since = now;
    }

    /**
     * Goes on with the opening, writes what waits and reads one datagram.
     *
     * @param into The reader that takes the datagram.
     * @param now The time, in nanoseconds.
     * @return {@code true} if a datagram is loaded.
     */
    boolean poll(NetReader into, long now)
    {
        boolean loaded = false;
        try
        {
            if (!open)
            {
                accept(now);
            }
            loaded = open && read(into, now);
            if (!loaded && now - since > (open ? SILENCE : OPENING))
            {
                close();
            }
        }
        catch (final WebSocketFault fault)
        {
            leave(fault);
        }
        catch (final IOException exception)
        {
            fail(exception);
        }
        return loaded;
    }

    /**
     * Sends a datagram, at once as far as the socket takes it.
     *
     * @param data The array that holds it from its first element.
     * @param size Its size, in bytes.
     * @return {@code false} if too many bytes wait already, or if the client did not open the connection yet.
     */
    boolean send(byte[] data, int size)
    {
        final boolean sent = open && !closed && writer.getSize() + size <= OUTPUT_SIZE;
        if (sent)
        {
            writer.write(Opcode.BINARY, data, 0, size);
            try
            {
                writer.flush(link);
            }
            catch (final IOException exception)
            {
                fail(exception);
            }
        }
        return sent;
    }

    /**
     * Returns the address of the client.
     *
     * @return The address, the same instance.
     */
    NetAddress getAddress()
    {
        return address;
    }

    /**
     * Tells whether the client sent a datagram.
     *
     * @return {@code true} once one is received.
     */
    boolean isUsed()
    {
        return used;
    }

    /**
     * Tells whether the connection ended.
     *
     * @return {@code true} once closed.
     */
    boolean isClosed()
    {
        return closed;
    }

    /**
     * Returns the datagrams dropped for their size.
     *
     * @return The number since the creation.
     */
    int getOversized()
    {
        return oversized;
    }

    /**
     * Returns the last failure.
     *
     * @return The failure, {@code null} if none.
     */
    IOException getFailure()
    {
        return failure;
    }

    /**
     * Ends the connection at once.
     */
    void close()
    {
        if (!closed)
        {
            closed = true;
            link.close();
        }
    }

    /**
     * Goes on with the opening: the encryption, the request, the answer.
     *
     * @param now The time, in nanoseconds.
     * @throws IOException If the connection is lost or the request invalid.
     */
    private void accept(long now) throws IOException
    {
        if (link.open())
        {
            boolean ended = link.read(input) < 0;
            if (readRequest())
            {
                writer.writeRaw(acceptance.getAnswer());
                writer.flush(link);
                open = acceptance.isAccepted();
                since = now;
                ended = ended || !open;
            }
            if (ended)
            {
                close();
            }
        }
    }

    /**
     * Reads the request in the bytes received.
     *
     * @return {@code true} once whole.
     * @throws WebSocketFault If invalid.
     */
    private boolean readRequest() throws WebSocketFault
    {
        Buffers.flip(input);
        try
        {
            return acceptance.read(input);
        }
        finally
        {
            input.compact();
        }
    }

    /**
     * Writes what waits, then reads a datagram: in the bytes already received, else in the socket.
     *
     * @param into The reader that takes the datagram.
     * @param now The time, in nanoseconds.
     * @return {@code true} if one is loaded.
     * @throws IOException If the client breaks the protocol or is lost.
     */
    private boolean read(NetReader into, long now) throws IOException
    {
        writer.flush(link);
        return next(into) || !closed && receive(now) && next(into);
    }

    /**
     * Reads the socket.
     *
     * @param now The time, in nanoseconds.
     * @return {@code true} if bytes arrived.
     * @throws IOException If the connection is lost.
     */
    private boolean receive(long now) throws IOException
    {
        final int read = link.read(input);
        if (read > 0)
        {
            since = now;
        }
        else if (read < 0)
        {
            close();
        }
        return read > 0;
    }

    /**
     * Reads the bytes received until a datagram is whole.
     *
     * @param into The reader that takes the datagram.
     * @return {@code true} if one is loaded.
     * @throws IOException If the client breaks the protocol or is lost.
     */
    private boolean next(NetReader into) throws IOException
    {
        boolean loaded = false;
        Buffers.flip(input);
        try
        {
            while (!loaded && !closed && reader.next(input))
            {
                loaded = handle(into);
            }
        }
        finally
        {
            input.compact();
        }
        return loaded;
    }

    /**
     * Handles what was received.
     *
     * @param into The reader that takes a datagram.
     * @return {@code true} if one is loaded.
     * @throws IOException If invalid.
     */
    private boolean handle(NetReader into) throws IOException
    {
        boolean loaded = false;
        final int size = reader.getContentSize();
        switch (reader.getKind())
        {
            case Opcode.BINARY -> loaded = load(into, size);
            case Opcode.PING -> answer(Opcode.PONG, size);
            case Opcode.CLOSE ->
            {
                answer(Opcode.CLOSE, Math.min(Goodbye.CODE, size));
                close();
            }
            case Opcode.TEXT -> throw new WebSocketFault(UNSUPPORTED, "Text received");
            default ->
            {
                // An answer: its arrival is what matters.
            }
        }
        return loaded;
    }

    /**
     * Loads the datagram received, unless it is too large.
     *
     * @param into The reader that takes it.
     * @param size Its size, in bytes.
     * @return {@code true} if loaded.
     */
    private boolean load(NetReader into, int size)
    {
        final boolean fits = size <= maxPayload;
        if (fits)
        {
            into.load(reader.getContentArray(), 0, size);
            used = true;
        }
        else
        {
            oversized++;
        }
        return fits;
    }

    /**
     * Sends the content received back, unless too many bytes wait.
     *
     * @param opcode The kind.
     * @param size The number of bytes sent back.
     * @throws IOException If the connection is lost.
     */
    private void answer(int opcode, int size) throws IOException
    {
        if (writer.getSize() + size <= OUTPUT_SIZE)
        {
            writer.write(opcode, reader.getContentArray(), 0, size);
            writer.flush(link);
        }
    }

    /**
     * Leaves a client that breaks the protocol, told so once the connection is open.
     *
     * @param fault The fault.
     */
    private void leave(WebSocketFault fault)
    {
        if (open)
        {
            final byte[] goodbye = Goodbye.encode(fault.getCode());
            writer.write(Opcode.CLOSE, goodbye, 0, goodbye.length);
            try
            {
                writer.flush(link);
            }
            catch (final IOException exception)
            {
                fault.addSuppressed(exception);
            }
        }
        fail(fault);
    }

    /**
     * Ends a connection that is lost.
     *
     * @param exception What failed.
     */
    private void fail(IOException exception)
    {
        failure = exception;
        close();
    }
}
