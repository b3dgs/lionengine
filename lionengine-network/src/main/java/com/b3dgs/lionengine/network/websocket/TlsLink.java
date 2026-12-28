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
import java.util.concurrent.atomic.AtomicInteger;

import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLEngineResult;
import javax.net.ssl.SSLEngineResult.HandshakeStatus;
import javax.net.ssl.SSLEngineResult.Status;

import com.b3dgs.lionengine.WorkerPool;

/**
 * Link encrypted by an engine of the platform. The long computations of the opening run on a worker.
 */
final class TlsLink implements Link
{
    /** Nothing to encrypt: a step of the opening. */
    private static final ByteBuffer EMPTY = ByteBuffer.allocate(0);

    /** The connected channel, owned. */
    private final SocketChannel channel;
    /** The encryption. */
    private final SSLEngine engine;
    /** The workers. */
    private final WorkerPool workers;
    /** The computations not ended. */
    private final AtomicInteger tasks = new AtomicInteger();
    /** Encrypted bytes received, in write mode. */
    private final ByteBuffer received;
    /** Bytes decrypted and not read, in write mode. */
    private final ByteBuffer clear;
    /** Encrypted bytes to send, in write mode. */
    private final ByteBuffer encrypted;
    /** Last failure of the end, kept for diagnosis, {@code null} if none. */
    private IOException failure;
    /** {@code true} once the server ended the stream. */
    private boolean ended;

    /**
     * Creates the link.
     *
     * @param channel The connected channel, not blocking, owned.
     * @param engine The engine, not started.
     * @param workers The workers.
     */
    TlsLink(SocketChannel channel, SSLEngine engine, WorkerPool workers)
    {
        this.channel = channel;
        this.engine = engine;
        this.workers = workers;
        final int packet = engine.getSession().getPacketBufferSize();
        received = ByteBuffer.allocate(packet * 2);
        encrypted = ByteBuffer.allocate(packet);
        clear = ByteBuffer.allocate(engine.getSession().getApplicationBufferSize() * 2);
    }

    @Override
    public boolean open() throws IOException
    {
        if (engine.getHandshakeStatus() == HandshakeStatus.NOT_HANDSHAKING && !engine.getSession().isValid())
        {
            engine.beginHandshake();
        }
        boolean progress = true;
        while (progress && !isOpen())
        {
            progress = advance();
        }
        if (ended && !isOpen())
        {
            throw new IOException("Encryption refused by the server");
        }
        return isOpen();
    }

    @Override
    public int read(ByteBuffer into) throws IOException
    {
        final int start = into.position();
        boolean more = open();
        while (more)
        {
            drain(into);
            more = into.hasRemaining() && unwrap();
        }
        drain(into);
        final int count = into.position() - start;
        return count == 0 && ended ? -1 : count;
    }

    @Override
    public void write(ByteBuffer from) throws IOException
    {
        boolean more = open() && flush();
        while (more && from.hasRemaining())
        {
            check(engine.wrap(from, encrypted));
            more = flush();
        }
    }

    @Override
    public void close()
    {
        try
        {
            engine.closeOutbound();
            if (flush())
            {
                engine.wrap(EMPTY, encrypted);
                flush();
            }
        }
        catch (final IOException exception)
        {
            // The connection is lost: the goodbye is not needed.
            failure = exception;
        }
        finally
        {
            Dialer.release(channel);
        }
    }

    /**
     * Returns the failure of the end.
     *
     * @return The failure, {@code null} if none.
     */
    IOException getFailure()
    {
        return failure;
    }

    /**
     * Tells whether the opening ended.
     *
     * @return {@code true} if bytes go both ways.
     */
    private boolean isOpen()
    {
        return engine.getHandshakeStatus() == HandshakeStatus.NOT_HANDSHAKING && engine.getSession().isValid();
    }

    /**
     * Does one step of the opening.
     *
     * @return {@code false} if it waits for the server, the socket or a worker.
     * @throws IOException If refused.
     */
    private boolean advance() throws IOException
    {
        final boolean progress;
        if (tasks.get() > 0)
        {
            progress = false;
        }
        else
        {
            progress = switch (engine.getHandshakeStatus())
            {
                case NEED_TASK -> compute();
                case NEED_WRAP -> wrapStep();
                default -> receive();
            };
        }
        return progress;
    }

    /**
     * Sends what waits, then reads what arrived.
     *
     * @return {@code true} if something was sent or read.
     * @throws IOException If the connection is lost.
     */
    private boolean receive() throws IOException
    {
        final boolean sent = flush();
        final boolean read = unwrap();
        return sent && read;
    }

    /**
     * Gives the computations of the engine to the workers.
     *
     * @return {@code true} if they ended at once.
     */
    private boolean compute()
    {
        Runnable task = engine.getDelegatedTask();
        while (task != null)
        {
            final Runnable current = task;
            tasks.incrementAndGet();
            workers.submit(() -> run(current));
            task = engine.getDelegatedTask();
        }
        return tasks.get() == 0;
    }

    /**
     * Runs a computation on a worker. Its failure is thrown by the next call of the engine.
     *
     * @param task The computation.
     */
    private void run(Runnable task)
    {
        try
        {
            task.run();
        }
        finally
        {
            tasks.decrementAndGet();
        }
    }

    /**
     * Sends a step of the opening.
     *
     * @return {@code false} if the socket does not take it.
     * @throws IOException If refused.
     */
    private boolean wrapStep() throws IOException
    {
        boolean progress = flush();
        if (progress)
        {
            check(engine.wrap(EMPTY, encrypted));
            progress = flush();
        }
        return progress;
    }

    /**
     * Decrypts one packet received.
     *
     * @return {@code false} if none is whole, or no room is left for its content.
     * @throws IOException If it is not from the server, or the connection is lost.
     */
    private boolean unwrap() throws IOException
    {
        if (!ended && received.hasRemaining() && channel.read(received) < 0)
        {
            ended = true;
        }
        Buffers.flip(received);
        final SSLEngineResult result;
        try
        {
            result = engine.unwrap(received, clear);
        }
        finally
        {
            received.compact();
        }
        ended |= result.getStatus() == Status.CLOSED;
        return result.getStatus() == Status.OK && result.bytesConsumed() + result.bytesProduced() > 0;
    }

    /**
     * Writes the encrypted bytes the socket takes.
     *
     * @return {@code true} if none is left.
     * @throws IOException If the connection is lost.
     */
    private boolean flush() throws IOException
    {
        if (encrypted.position() > 0)
        {
            Buffers.flip(encrypted);
            channel.write(encrypted);
            encrypted.compact();
        }
        return encrypted.position() == 0;
    }

    /**
     * Gives the decrypted bytes.
     *
     * @param into The destination.
     */
    private void drain(ByteBuffer into)
    {
        if (clear.position() > 0)
        {
            Buffers.flip(clear);
            final int end = clear.limit();
            Buffers.limit(clear, Math.min(end, clear.position() + into.remaining()));
            into.put(clear);
            Buffers.limit(clear, end);
            clear.compact();
        }
    }

    /**
     * Checks an encryption.
     *
     * @param result The result.
     * @throws IOException If the engine is closed.
     */
    private static void check(SSLEngineResult result) throws IOException
    {
        if (result.getStatus() == Status.CLOSED)
        {
            throw new IOException("Encryption ended by the server");
        }
    }
}
