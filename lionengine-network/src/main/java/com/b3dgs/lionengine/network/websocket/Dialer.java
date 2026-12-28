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
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.StandardSocketOptions;
import java.nio.channels.SocketChannel;
import java.security.NoSuchAlgorithmException;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLParameters;

import com.b3dgs.lionengine.WorkerTask;

/**
 * Reaches the server: on a worker, what blocks (the name of the host, the certificates of the system), then on the
 * runtime thread the TCP connection, to each address of the host in turn until one answers.
 */
final class Dialer implements WorkerTask
{
    /** Rule that checks the name of the server against its certificate. */
    private static final String CHECK_HOST = "HTTPS";

    /**
     * Closes a channel. The socket is released even when the system tells a failure.
     *
     * @param channel The channel.
     * @return The failure, for diagnosis, {@code null} if none.
     */
    static IOException release(SocketChannel channel)
    {
        IOException failure = null;
        try
        {
            channel.close();
        }
        catch (final IOException exception)
        {
            failure = exception;
        }
        return failure;
    }

    /** The configuration. */
    private final WebSocketConfig config;
    /** The certificates trusted, {@code null} for those of the system. */
    private final SSLContext context;
    /** The addresses of the host, written by the worker before {@link #prepared}. */
    private InetAddress[] addresses;
    /** The encryption, written by the worker before {@link #prepared}, {@code null} without one. */
    private SSLEngine engine;
    /** The failure, written by the worker before {@link #prepared}, or the last address that did not answer. */
    private IOException failure;
    /** {@code true} once the worker ended. */
    private volatile boolean prepared;
    /** The channel that is connecting, {@code null} if none. */
    private SocketChannel channel;
    /** The index of the next address. */
    private int next;

    /**
     * Creates a dialer, to submit to a worker.
     *
     * @param config The configuration.
     * @param context The certificates trusted, {@code null} for those of the system.
     */
    Dialer(WebSocketConfig config, SSLContext context)
    {
        this.config = config;
        this.context = context;
    }

    @Override
    public void execute()
    {
        try
        {
            addresses = InetAddress.getAllByName(config.getHost());
            if (config.isSecure())
            {
                engine = createEngine();
            }
        }
        catch (final IOException exception)
        {
            failure = exception;
        }
        catch (final NoSuchAlgorithmException exception)
        {
            failure = new IOException("No encryption on this system", exception);
        }
        prepared = true;
    }

    /**
     * Goes on with the connection.
     *
     * @return The connected channel, given to the caller, {@code null} while none is.
     * @throws IOException If the host is unknown or no address answers.
     */
    SocketChannel dial() throws IOException
    {
        SocketChannel connected = null;
        if (prepared)
        {
            if (addresses == null || engine == null && config.isSecure())
            {
                throw failure;
            }
            while (channel == null)
            {
                start();
            }
            if (isConnected())
            {
                connected = channel;
                channel = null;
            }
        }
        return connected;
    }

    /**
     * Returns the encryption, once connected.
     *
     * @return The engine, {@code null} for a connection that is not encrypted.
     */
    SSLEngine getEngine()
    {
        return engine;
    }

    /**
     * Releases the channel that is connecting.
     */
    void close()
    {
        if (channel != null)
        {
            release(channel);
            channel = null;
        }
    }

    /**
     * Starts the connection to the next address.
     *
     * @throws IOException If no address is left.
     */
    private void start() throws IOException
    {
        if (next == addresses.length)
        {
            throw failure;
        }
        final SocketChannel opened = SocketChannel.open();
        try
        {
            opened.configureBlocking(false);
            opened.setOption(StandardSocketOptions.TCP_NODELAY, Boolean.TRUE);
            opened.connect(new InetSocketAddress(addresses[next], config.getPort()));
            channel = opened;
        }
        catch (final IOException exception)
        {
            failure = exception;
            release(opened);
        }
        next++;
    }

    /**
     * Tells whether the address answered; one that refuses gives its place to the next one.
     *
     * @return {@code true} once connected.
     */
    private boolean isConnected()
    {
        boolean connected = false;
        try
        {
            connected = channel.finishConnect();
        }
        catch (final IOException exception)
        {
            failure = exception;
            close();
        }
        return connected;
    }

    /**
     * Creates the encryption, which checks the name of the server.
     *
     * @return The engine.
     * @throws NoSuchAlgorithmException If the system has none.
     */
    private SSLEngine createEngine() throws NoSuchAlgorithmException
    {
        final SSLContext trusted = context == null ? SSLContext.getDefault() : context;
        final SSLEngine created = trusted.createSSLEngine(config.getHost(), config.getPort());
        created.setUseClientMode(true);
        final SSLParameters parameters = created.getSSLParameters();
        parameters.setEndpointIdentificationAlgorithm(CHECK_HOST);
        created.setSSLParameters(parameters);
        return created;
    }
}
