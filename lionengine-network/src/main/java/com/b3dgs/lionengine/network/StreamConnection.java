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

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.channels.SocketChannel;

/**
 * One TCP connection of a {@link StreamTransport}: its datagrams framed by their length, its opening and its buffers
 * (REQ-NET-018, ADR-0400).
 *
 * <p>
 * The side that opens a connection writes first its opening: the two bytes {@link #MAGIC} and the port its transport
 * listens on (two bytes, big-endian), so that the accepting side names the connection by the host it comes from and
 * that port, as a UDP sender is named. Every datagram is then its length on two bytes (big-endian) and its bytes. A
 * datagram longer than the maximum payload of the receiver is skipped and counted. Nothing blocks: a write that the
 * socket does not take whole stays in the output buffer and is written at the next flush; a datagram that does not fit
 * in the output buffer is refused whole. Runtime thread; not thread-safe.
 * </p>
 */
final class StreamConnection
{
    /** First two bytes of an opening: {@code 'L'} and {@code 'S'}. */
    static final int MAGIC = 0x4C53;
    /** Size of an opening, in bytes: the magic and the port. */
    static final int OPENING = 4;
    /** Size of the length of a datagram, in bytes. */
    static final int HEADER = 2;
    /** Capacity of the output buffer of a connection, in bytes. */
    static final int OUTPUT_SIZE = 65_536;
    /** Mask of a byte. */
    private static final int BYTE = 0xFF;
    /** Bits of a byte. */
    private static final int BITS = 8;

    /**
     * Writes a value on two bytes, big-endian.
     *
     * @param buffer The buffer.
     * @param value The value, in {@code [0, 65535]}.
     */
    private static void putShort(ByteBuffer buffer, int value)
    {
        buffer.put((byte) (value >>> BITS & BYTE));
        buffer.put((byte) (value & BYTE));
    }

    /**
     * Reads a value on two bytes, big-endian.
     *
     * @param buffer The buffer, at least two bytes remaining.
     * @return The value, in {@code [0, 65535]}.
     */
    private static int getShort(ByteBuffer buffer)
    {
        final int high = buffer.get() & BYTE;
        return high << BITS | buffer.get() & BYTE;
    }

    /** Channel, non-blocking, owned by the connection. */
    private final SocketChannel channel;
    /** Maximum payload of the transport, in bytes. */
    private final int maxPayload;
    /** Bytes received and not yet read, in write mode between two reads. */
    private final ByteBuffer input;
    /** {@link #input} seen as a {@link Buffer}, whose methods return {@code Buffer} on Android below API 34. */
    private final Buffer inputView;
    /** Bytes to write, in write mode between two flushes. */
    private final ByteBuffer output = ByteBuffer.allocate(OUTPUT_SIZE);
    /** {@link #output} seen as a {@link Buffer}. */
    private final Buffer outputView = output;
    /** The peer: its host and the port its transport listens on, {@code null} until the opening of an accepted one. */
    private NetAddress peer;
    /** {@code true} while the connection opened by this side is not established. */
    private boolean connecting;
    /** Datagrams queued while the connection is not established: never sent if it fails before it is. */
    private int unsent;
    /** Bytes of an oversized datagram still to skip. */
    private int skip;
    /** Oversized datagrams skipped since the last {@link #takeOversized()}. */
    private int oversized;
    /** {@code true} when the last {@link #read(NetReader)} loaded a datagram. */
    private boolean loaded;
    /** Last failure of the channel, kept for diagnosis, {@code null} if none. */
    private IOException failure;
    /** {@code true} once the peer sent a whole datagram, or for a connection opened by this side. */
    private boolean used;
    /** Closed flag. */
    private boolean closed;

    /**
     * Creates a connection.
     *
     * @param channel The channel, non-blocking, owned by the connection.
     * @param maxPayload The maximum payload of the transport, in bytes.
     * @param peer The peer, for a connection opened by this side; {@code null} for an accepted one.
     * @param connecting {@code true} while the connection opened by this side is not established.
     */
    StreamConnection(SocketChannel channel, int maxPayload, NetAddress peer, boolean connecting)
    {
        this.channel = channel;
        this.maxPayload = maxPayload;
        this.peer = peer;
        this.connecting = connecting;
        used = peer != null;
        input = ByteBuffer.allocate(OPENING + HEADER + maxPayload);
        inputView = input;
    }

    /**
     * Writes the opening of a connection opened by this side.
     *
     * @param port The port the transport listens on.
     */
    void open(int port)
    {
        putShort(output, MAGIC);
        putShort(output, port);
    }

    /**
     * Returns the peer.
     *
     * @return The peer, {@code null} until the opening of an accepted connection was read.
     */
    NetAddress getPeer()
    {
        return peer;
    }

    /**
     * Tells whether the connection carried something: an accepted connection whose peer never sent a whole datagram
     * gives its place to a new one when the transport is full (ADR-0466).
     *
     * @return {@code true} once the peer sent a whole datagram, and always for a connection opened by this side.
     */
    boolean isUsed()
    {
        return used;
    }

    /**
     * Returns the last failure of the channel, for diagnosis.
     *
     * @return The failure, {@code null} if none.
     */
    IOException getFailure()
    {
        return failure;
    }

    /**
     * Tells whether the connection is closed.
     *
     * @return {@code true} once closed, by this side or after a failure or the end of the stream.
     */
    boolean isClosed()
    {
        return closed;
    }

    /**
     * Queues a datagram and writes what the socket takes.
     *
     * @param datagram The datagram, from its first byte to its size.
     * @return {@code false} if it does not fit in the output buffer, which is left unchanged.
     */
    boolean send(NetWriter datagram)
    {
        final int size = datagram.getSize();
        final boolean fits = !closed && output.remaining() >= HEADER + size;
        if (fits)
        {
            putShort(output, size);
            output.put(datagram.getBuffer(), 0, size);
            if (connecting)
            {
                unsent++;
            }
            flush();
        }
        return fits;
    }

    /**
     * Ends a pending connection when established, then writes what the socket takes of the output buffer. A failure
     * closes the connection, its bytes lost.
     */
    void flush()
    {
        try
        {
            if (connecting && channel.finishConnect())
            {
                connecting = false;
                unsent = 0;
            }
            if (!connecting && output.position() > 0)
            {
                outputView.flip();
                channel.write(output);
                output.compact();
            }
        }
        catch (final IOException exception)
        {
            failure = exception;
            close();
        }
    }

    /**
     * Reads what the socket received into the input buffer, without reading a datagram. The end of the stream or a
     * failure closes the connection.
     */
    void receive()
    {
        if (!closed && !connecting && input.hasRemaining())
        {
            try
            {
                if (channel.read(input) < 0)
                {
                    close();
                }
            }
            catch (final IOException exception)
            {
                failure = exception;
                close();
            }
        }
    }

    /**
     * Reads the opening of an accepted connection, once it is received whole. The transport calls it before
     * {@link #read(NetReader)}, so that it knows the announced address before the first datagram of the connection.
     *
     * @return {@code true} if this call read the opening, and so named the peer.
     */
    boolean readOpening()
    {
        final boolean waiting = peer == null;
        if (waiting)
        {
            receive();
            inputView.flip();
            opening();
            input.compact();
        }
        return waiting && peer != null;
    }

    /**
     * Reads the next datagram received, after the opening of an accepted connection, skipping oversized datagrams.
     *
     * @param into The reader receiving the datagram.
     * @return {@code true} if a datagram was loaded into {@code into}, {@code false} if none is complete, or while the
     *         opening of the connection was not read.
     */
    boolean read(NetReader into)
    {
        flush();
        receive();
        inputView.flip();
        loaded = false;
        boolean more = next(into);
        while (more && !loaded)
        {
            more = next(into);
        }
        input.compact();
        return loaded;
    }

    /**
     * Returns the datagrams queued for a connection that failed before it was established, and forgets them: the
     * system refused to reach the peer, when the connection was finished and not when it was opened, so that they
     * were never sent. {@code 0} for a connection that was established, even if it failed later: what it queued then
     * is lost on the way, as any datagram may be.
     *
     * @return The number of datagrams.
     */
    int takeUnsent()
    {
        final int count = unsent;
        unsent = 0;
        return count;
    }

    /**
     * Returns the oversized datagrams skipped since the last call, and starts counting again.
     *
     * @return The number of datagrams.
     */
    int takeOversized()
    {
        final int count = oversized;
        oversized = 0;
        return count;
    }

    /**
     * Reads one item of the input buffer, in read mode.
     *
     * @param into The reader receiving the datagram.
     * @return {@code true} if an item was read, {@code false} if nothing complete waits.
     */
    private boolean next(NetReader into)
    {
        final boolean read;
        if (skip > 0)
        {
            read = skipped();
        }
        else
        {
            read = peer != null && datagram(into);
        }
        return read;
    }

    /**
     * Skips the bytes of an oversized datagram.
     *
     * @return {@code true} once skipped whole.
     */
    private boolean skipped()
    {
        final int count = Math.min(skip, input.remaining());
        inputView.position(input.position() + count);
        skip -= count;
        return skip == 0;
    }

    /**
     * Reads the opening of an accepted connection from the input buffer, in read mode, when it is whole; a wrong magic
     * or a port {@code 0}, which nothing can answer, closes the connection.
     */
    private void opening()
    {
        if (input.remaining() >= OPENING)
        {
            final int magic = getShort(input);
            final int port = getShort(input);
            if (magic == MAGIC && port != UdpTransport.EPHEMERAL_PORT)
            {
                final InetSocketAddress remote = (InetSocketAddress) channel.socket().getRemoteSocketAddress();
                peer = NetAddress.of(new InetSocketAddress(remote.getAddress(), port));
            }
            else
            {
                inputView.position(input.limit());
                close();
            }
        }
    }

    /**
     * Reads one datagram, or starts skipping an oversized one, counted.
     *
     * @param into The reader receiving the datagram.
     * @return {@code true} if a datagram was loaded or an oversized one started.
     */
    private boolean datagram(NetReader into)
    {
        boolean read = false;
        if (input.remaining() >= HEADER)
        {
            inputView.mark();
            final int size = getShort(input);
            if (size > maxPayload)
            {
                skip = size;
                oversized++;
                read = true;
            }
            else if (input.remaining() >= size)
            {
                into.load(input.array(), input.position(), size);
                inputView.position(input.position() + size);
                loaded = true;
                used = true;
                read = true;
            }
            else
            {
                inputView.reset();
            }
        }
        return read;
    }

    /**
     * Closes the channel; idempotent. A failure of the close is ignored, the connection being dropped all the same.
     */
    void close()
    {
        if (!closed)
        {
            closed = true;
            try
            {
                channel.close();
            }
            catch (final IOException exception)
            {
                failure = exception;
            }
        }
    }
}
