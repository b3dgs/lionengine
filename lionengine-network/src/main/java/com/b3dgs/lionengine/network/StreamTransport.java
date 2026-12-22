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
import java.net.SocketAddress;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.channels.UnsupportedAddressTypeException;
import java.util.ArrayList;
import java.util.List;

/**
 * Transport whose datagrams travel over TCP connections, for the links that carry TCP only, such as a device reached
 * through {@code adb forward} (REQ-NET-018, ADR-0400).
 *
 * <p>
 * A transport listens on a port, as a {@link UdpTransport} is bound to one: every local interface
 * ({@link #open(int, int)}) or one local address ({@link #open(NetAddress, int)}). Sending to an address with no
 * connection opens one to it; its first bytes name the port this transport listens on, so that the other side names
 * the connection by the host it comes from and that port, as a UDP sender is named, and answers through it. A
 * connection accepted from a peer is used for the datagrams sent to that peer: an answer to a device reached through
 * {@code adb forward} goes back through the forwarded connection. Each datagram travels as its length on two bytes
 * (big-endian) and its bytes, at most {@link #getMaxPayload()} bytes as over UDP ({@code [512, 1472]}), so that
 * {@link NetworkServer} and {@link NetworkClient} run over it unchanged: their packets, acknowledgements and resends
 * stay as they are, a resend being a duplicate that the receiver drops.
 * </p>
 *
 * <p>
 * An address has one connection: a second one that announces the address of a live connection is closed, and the
 * datagrams it carried are lost, so that no peer takes the datagrams meant for another peer of the same host
 * (ADR-0474). A peer whose connection ended announces its address again without being refused, as soon as the system
 * tells this side of that end: a link cut without a word holds the address until a datagram sent through it fails. Two
 * transports that open a connection to each other at the same instant may both lose their first datagrams, which a
 * session sends again, and a transport receives nothing it sends to its own address.
 * </p>
 *
 * <p>
 * At most {@link #MAX_CONNECTIONS} connections are open at once; beyond, a new connection takes the place of the oldest
 * accepted one whose peer never sent a whole datagram, which is closed (ADR-0466); when every connection was used, a
 * connection accepted is closed at once, and a datagram to a new peer is counted in {@link #getSendFailures()}, as one
 * to a peer the system refuses to reach. A datagram that does not fit in the output buffer of its connection
 * ({@value StreamConnection#OUTPUT_SIZE} bytes, written as the socket takes them) is not sent and counted too. A
 * connection refused, closed or failed drops what it held, as a lost datagram: nothing is thrown into game code, and
 * the session above times out. A received datagram larger than the maximum payload is skipped and counted
 * ({@link #getOversizedDrops()}).
 * </p>
 *
 * <p>
 * Calls of Android API 1 only: {@code ServerSocketChannel.open()}, {@code socket().bind(...)},
 * {@code configureBlocking(false)}, {@code accept()}, {@code SocketChannel.open()}, {@code connect},
 * {@code finishConnect}, {@code read} and {@code write}. Nothing blocks, no thread is started; {@link #poll(NetReader)}
 * accepts the waiting connections, writes what is pending and reads one datagram per call. Runtime thread; not
 * thread-safe. Network calls must not run on the Android main thread, and the game declares
 * {@code android.permission.INTERNET}.
 * </p>
 *
 * @since 11.0.0
 */
public final class StreamTransport implements Transport
{
    /** Connections open at once at most, accepted and opened. */
    public static final int MAX_CONNECTIONS = 64;

    /** Error message of a missing local address. */
    private static final String ERROR_LOCAL = "Missing local address";
    /** Error message of a socket that cannot be opened. */
    private static final String ERROR_OPEN = "Cannot open a TCP socket";
    /** Error message of a socket that cannot be bound. */
    private static final String ERROR_BIND = "Cannot bind a TCP socket to ";
    /** Error message of a socket failing while accepting. */
    private static final String ERROR_ACCEPT = "TCP socket failed while accepting on ";
    /** Error message of a socket that cannot be closed. */
    private static final String ERROR_CLOSE = "Cannot close the TCP socket of ";
    /** Description of the wildcard address. */
    private static final String WILDCARD = "the wildcard address, port ";

    /**
     * Opens a transport listening on a port of every local interface.
     *
     * @param port The port, {@link UdpTransport#EPHEMERAL_PORT} for an ephemeral port, or in {@code [1024, 65535]}.
     * @param maxPayload The maximum payload, in bytes, in {@code [512, 1472]}.
     * @return The transport, open.
     * @throws IllegalArgumentException If the port or the maximum payload is out of range.
     * @throws NetworkException If the socket cannot be opened or bound (port in use).
     */
    public static StreamTransport open(int port, int maxPayload)
    {
        TransportChecks.checkPort(port);
        TransportChecks.checkMaxPayload(maxPayload);
        return bind(new InetSocketAddress(port), WILDCARD + port, maxPayload);
    }

    /**
     * Opens a transport listening on one local address, such as the loopback address {@code 127.0.0.1}, the end of
     * {@code adb forward} on a device.
     *
     * @param local The local address (never {@code null}); its port {@link UdpTransport#EPHEMERAL_PORT} for an
     *            ephemeral port, or in {@code [1024, 65535]}.
     * @param maxPayload The maximum payload, in bytes, in {@code [512, 1472]}.
     * @return The transport, open.
     * @throws IllegalArgumentException If {@code local} is {@code null}, or the port or the maximum payload is out of
     *             range.
     * @throws NetworkException If the socket cannot be opened or bound (port in use, address not local).
     */
    public static StreamTransport open(NetAddress local, int maxPayload)
    {
        if (local == null)
        {
            throw new IllegalArgumentException(ERROR_LOCAL);
        }
        TransportChecks.checkPort(local.getPort());
        TransportChecks.checkMaxPayload(maxPayload);
        return bind(local.getSocketAddress(), local.toString(), maxPayload);
    }

    /**
     * Opens a non-blocking listening channel and binds its socket.
     *
     * @param local The local socket address.
     * @param description The local address, for the error message.
     * @param maxPayload The maximum payload, in bytes.
     * @return The transport.
     * @throws NetworkException If the socket cannot be opened or bound.
     */
    private static StreamTransport bind(InetSocketAddress local, String description, int maxPayload)
    {
        final ServerSocketChannel channel;
        try
        {
            channel = ServerSocketChannel.open();
        }
        catch (final IOException exception)
        {
            throw new NetworkException(ERROR_OPEN, exception);
        }
        final SocketAddress bound;
        try
        {
            channel.socket().bind(local);
            channel.configureBlocking(false);
            bound = channel.socket().getLocalSocketAddress();
        }
        catch (final IOException | UnsupportedAddressTypeException exception)
        {
            final NetworkException failure = new NetworkException(ERROR_BIND + description, exception);
            try
            {
                channel.close();
            }
            catch (final IOException closing)
            {
                failure.addSuppressed(closing);
            }
            throw failure;
        }
        return new StreamTransport(channel, NetAddress.of((InetSocketAddress) bound), maxPayload);
    }

    /**
     * Closes a channel that failed while opening; the failure of the close is kept as suppressed by the first failure.
     *
     * @param channel The channel, {@code null} if it was not opened.
     * @param failure The failure.
     */
    private static void closeQuietly(SocketChannel channel, Exception failure)
    {
        if (channel != null)
        {
            try
            {
                channel.close();
            }
            catch (final IOException exception)
            {
                failure.addSuppressed(exception);
            }
        }
    }

    /** Open connections, accepted and opened, in their order. */
    private final List<StreamConnection> connections = new ArrayList<>();
    /** Listening channel, non-blocking. */
    private final ServerSocketChannel server;
    /** Local address. */
    private final NetAddress local;
    /** Maximum payload, in bytes. */
    private final int maxPayload;
    /** Index of the connection the next poll reads first, so that every connection is read in turn. */
    private int next;
    /** Received datagrams dropped for their size, of the connections already closed. */
    private int oversizedDrops;
    /** Datagrams not sent. */
    private int sendFailures;
    /** Connections closed for announcing the address of another one. */
    private int refusedConnections;
    /** Last failure of a connection accepted, kept for diagnosis, {@code null} if none. */
    private IOException acceptFailure;
    /** Closed flag. */
    private boolean closed;

    /**
     * Creates a transport over a bound listening channel.
     *
     * @param server The channel, bound and non-blocking, owned by the transport.
     * @param local The local address.
     * @param maxPayload The maximum payload, in bytes.
     */
    private StreamTransport(ServerSocketChannel server, NetAddress local, int maxPayload)
    {
        this.server = server;
        this.local = local;
        this.maxPayload = maxPayload;
    }

    /**
     * Ends the pending connections and writes what their output buffers hold, without reading, as a send or a poll
     * does; for the tests of the package, whose receiving side waits while the sending side neither sends nor polls
     * (on macOS a connection to the loopback address ends after {@code connect} returns).
     */
    void flush()
    {
        for (int i = 0; i < connections.size(); i++)
        {
            connections.get(i).flush();
        }
    }

    /**
     * Returns the number of open connections, for the tests of the package.
     *
     * @return The number of connections.
     */
    int getConnectionCount()
    {
        return connections.size();
    }

    /**
     * Returns the number of connections refused because they announced the address of a live one, for the tests of the
     * package.
     *
     * @return The number of connections.
     */
    int getRefusedConnections()
    {
        return refusedConnections;
    }

    /**
     * Tells whether the address an accepted connection announced is the one of another live connection, whichever side
     * opened it. The other one is flushed and read first, so that the end of a peer that comes back is seen.
     *
     * @param announced The connection whose opening was just read.
     * @return {@code true} if another live connection has this address.
     */
    private boolean isHeld(StreamConnection announced)
    {
        boolean held = false;
        for (int i = 0; i < connections.size() && !held; i++)
        {
            final StreamConnection other = connections.get(i);
            if (other != announced && announced.getPeer().equals(other.getPeer()))
            {
                other.flush();
                other.receive();
                held = !other.isClosed();
            }
        }
        return held;
    }

    /**
     * Returns the open connection to a peer, after ending its connection, writing what it holds and reading what it
     * received, so that a connection refused, reset or closed by the peer is seen (on macOS a connection to the
     * loopback address ends after {@code connect} returns).
     *
     * @param target The peer.
     * @return The connection, {@code null} if none is open.
     */
    private StreamConnection find(NetAddress target)
    {
        StreamConnection found = null;
        for (int i = 0; i < connections.size() && found == null; i++)
        {
            final StreamConnection connection = connections.get(i);
            connection.flush();
            connection.receive();
            if (!connection.isClosed() && target.equals(connection.getPeer()))
            {
                found = connection;
            }
        }
        return found;
    }

    /**
     * Opens a connection to a peer, which writes its opening first.
     *
     * @param target The peer.
     * @return The connection, {@code null} if it cannot be opened (refused at once, or too many connections), counted
     *         as a send failure. A connection refused later, when it is finished, is counted when it is removed.
     */
    private StreamConnection connect(NetAddress target)
    {
        StreamConnection connection = null;
        if (makeRoom())
        {
            SocketChannel channel = null;
            try
            {
                channel = SocketChannel.open();
                channel.configureBlocking(false);
                channel.socket().setTcpNoDelay(true);
                final boolean connected = channel.connect(target.getSocketAddress());
                connection = new StreamConnection(channel, maxPayload, target, !connected);
                connection.open(local.getPort());
                connections.add(connection);
            }
            catch (final IOException | UnsupportedAddressTypeException exception)
            {
                closeQuietly(channel, exception);
            }
        }
        if (connection == null)
        {
            sendFailures++;
        }
        return connection;
    }

    /**
     * Makes room for a new connection: when the transport is full, closes the oldest accepted connection whose peer
     * never sent a whole datagram.
     *
     * @return {@code true} if a connection can be added.
     */
    private boolean makeRoom()
    {
        for (int i = 0; connections.size() >= MAX_CONNECTIONS && i < connections.size(); i++)
        {
            final StreamConnection connection = connections.get(i);
            if (!connection.isUsed())
            {
                connection.close();
                remove(i);
            }
        }
        return connections.size() < MAX_CONNECTIONS;
    }

    /**
     * Accepts the waiting connections, {@link #MAX_CONNECTIONS} at most, the others waiting for the next poll; one
     * without room is closed at once.
     *
     * @throws NetworkException If the listening socket fails.
     */
    private void accept()
    {
        SocketChannel channel = acceptNext();
        for (int i = 1; channel != null; i++)
        {
            add(channel);
            channel = null;
            if (i < MAX_CONNECTIONS)
            {
                channel = acceptNext();
            }
        }
    }

    /**
     * Accepts the next waiting connection.
     *
     * @return Its channel, or {@code null} if none waits.
     * @throws NetworkException If the listening socket fails.
     */
    private SocketChannel acceptNext()
    {
        try
        {
            return server.accept();
        }
        catch (final IOException exception)
        {
            throw new NetworkException(ERROR_ACCEPT + local, exception);
        }
    }

    /**
     * Adds an accepted connection, or closes it when there is no room or its socket already failed (reset by the
     * peer), which concerns that peer alone.
     *
     * @param channel The channel of the connection.
     */
    private void add(SocketChannel channel)
    {
        try
        {
            if (makeRoom())
            {
                channel.configureBlocking(false);
                channel.socket().setTcpNoDelay(true);
                connections.add(new StreamConnection(channel, maxPayload, null, false));
            }
            else
            {
                channel.close();
            }
        }
        catch (final IOException exception)
        {
            acceptFailure = exception;
            closeQuietly(channel, exception);
        }
    }

    /**
     * Returns the last failure of a connection accepted, for diagnosis.
     *
     * @return The failure, {@code null} if none.
     */
    IOException getAcceptFailure()
    {
        return acceptFailure;
    }

    /**
     * Removes a closed connection, keeping its count of oversized datagrams and counting as send failures the
     * datagrams it queued if it failed before it was established: a system that refuses a peer when the connection is
     * finished (Windows) counts as one that refuses it at once (Linux).
     *
     * @param index The index of the connection.
     */
    private void remove(int index)
    {
        final StreamConnection connection = connections.remove(index);
        oversizedDrops += connection.takeOversized();
        sendFailures += connection.takeUnsent();
        if (next > index)
        {
            next--;
        }
    }

    @Override
    public void send(NetWriter datagram, NetAddress target)
    {
        TransportChecks.checkSend(datagram, target, maxPayload, closed);
        StreamConnection connection = find(target);
        if (connection == null)
        {
            connection = connect(target);
        }
        if (connection != null && !connection.send(datagram))
        {
            sendFailures++;
        }
    }

    @Override
    public NetAddress poll(NetReader into)
    {
        TransportChecks.checkPoll(into, maxPayload, closed);
        accept();
        NetAddress sender = null;
        int count = connections.size();
        for (int i = 0; i < count && sender == null; i++)
        {
            final int index = (next + i) % count;
            final StreamConnection connection = connections.get(index);
            if (connection.readOpening() && isHeld(connection))
            {
                connection.close();
                refusedConnections++;
            }
            else if (connection.read(into))
            {
                sender = connection.getPeer();
                next = index + 1;
            }
        }
        for (int i = connections.size() - 1; i >= 0; i--)
        {
            if (connections.get(i).isClosed())
            {
                remove(i);
            }
        }
        count = connections.size();
        if (next >= count)
        {
            next = 0;
        }
        return sender;
    }

    @Override
    public NetAddress getLocalAddress()
    {
        return local;
    }

    @Override
    public int getMaxPayload()
    {
        return maxPayload;
    }

    @Override
    public int getOversizedDrops()
    {
        int drops = oversizedDrops;
        for (int i = 0; i < connections.size(); i++)
        {
            final StreamConnection connection = connections.get(i);
            final int taken = connection.takeOversized();
            oversizedDrops += taken;
            drops += taken;
        }
        return drops;
    }

    @Override
    public int getSendFailures()
    {
        return sendFailures;
    }

    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            for (int i = 0; i < connections.size(); i++)
            {
                connections.get(i).close();
            }
            connections.clear();
            try
            {
                server.close();
            }
            catch (final IOException exception)
            {
                throw new NetworkException(ERROR_CLOSE + local, exception);
            }
        }
    }
}
