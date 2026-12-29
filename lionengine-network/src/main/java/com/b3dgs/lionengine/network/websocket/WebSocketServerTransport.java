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
import java.net.UnknownHostException;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.util.ArrayList;
import java.util.List;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.NetworkException;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Transport of a server whose clients come over WebSocket, from a web page or not: each datagram is one binary message
 * (REQ-NET-021, ADR-0580).
 *
 * <p>
 * It listens on a TCP port, plain ({@code ws://}) or encrypted ({@code wss://}) with the certificate of the server. A
 * {@link com.b3dgs.lionengine.network.NetworkServer} takes it beside its {@link UdpTransport} with {@code
 * addTransport}, so that a player in a page and one on a computer share a session. A client is named by the address and
 * the port its connection comes from: those of the proxy, when one is in front. A page read over {@code https://} opens
 * {@code wss://} only, but for a server on its own computer.
 * </p>
 *
 * <p>
 * It answers only: a datagram to an address that has no connection is lost. At most {@value #MAX_CONNECTIONS}
 * connections are open; beyond, a new one takes the place of the oldest whose client never sent a datagram, or is
 * closed. A connection is closed when its request takes more than 10 s, when its client is silent for 60 s or breaks
 * the protocol. A datagram is not sent, and counted, when 64 KiB wait for this client: what is late on a slow link
 * would be too old. Another request than that of a WebSocket gets the status {@code 426}.
 * </p>
 *
 * <p>
 * New connections are looked for every 50 ms. Nothing blocks and no thread is started; the long computations of the
 * encryption take a worker. Runtime thread; not thread-safe. Not for a page, which cannot listen.
 * </p>
 *
 * @since 11.0.0
 */
public final class WebSocketServerTransport implements Transport
{
    /** Connections open at once at most. */
    public static final int MAX_CONNECTIONS = 64;

    /** Time between two looks for new connections, in nanoseconds: the system allocates at each. */
    static final long ACCEPT_PERIOD = 50_000_000L;

    /** Text before a port. */
    private static final String PORT = "port ";

    /**
     * Opens a transport on a port of every local interface, without encryption: for a local network, or behind a proxy
     * that has the certificate.
     *
     * @param port The port, {@link UdpTransport#EPHEMERAL_PORT} for one of the system, or in {@code [1024, 65535]}.
     * @param maxPayload The maximum payload, in bytes, in {@code [512, 1472]}.
     * @param clock The time (never {@code null}).
     * @return The transport, open.
     * @throws IllegalArgumentException If an argument is invalid.
     * @throws NetworkException If the socket cannot be opened or bound (port in use).
     */
    public static WebSocketServerTransport open(int port, int maxPayload, Clock clock)
    {
        TransportArguments.checkPort(port);
        return bind(new InetSocketAddress(port), PORT + port, maxPayload, clock, PlainLink::new);
    }

    /**
     * Opens a transport on one local address, without encryption, such as {@code 127.0.0.1} behind a proxy of the same
     * computer.
     *
     * @param local The local address (never {@code null}), its port as for {@link #open(int, int, Clock)}.
     * @param maxPayload The maximum payload, in bytes, in {@code [512, 1472]}.
     * @param clock The time (never {@code null}).
     * @return The transport, open.
     * @throws IllegalArgumentException If an argument is invalid.
     * @throws NetworkException If the socket cannot be opened or bound (port in use, address not local).
     */
    public static WebSocketServerTransport open(NetAddress local, int maxPayload, Clock clock)
    {
        return bind(resolve(local), local.toString(), maxPayload, clock, PlainLink::new);
    }

    /**
     * Opens an encrypted transport on one local address.
     *
     * @param local The local address (never {@code null}), its port as for {@link #open(int, int, Clock)};
     *            {@code 0.0.0.0} for every local interface.
     * @param maxPayload The maximum payload, in bytes, in {@code [512, 1472]}.
     * @param clock The time (never {@code null}).
     * @param context The certificate of the server (never {@code null}), initialized.
     * @param workers The workers of the platform (never {@code null}), for the encryption.
     * @return The transport, open.
     * @throws IllegalArgumentException If an argument is invalid.
     * @throws NetworkException If the socket cannot be opened or bound (port in use, address not local).
     */
    public static WebSocketServerTransport openSecure(NetAddress local,
                                                      int maxPayload,
                                                      Clock clock,
                                                      SSLContext context,
                                                      WorkerPool workers)
    {
        Checks.notNull(context, "Context");
        Checks.notNull(workers, "Workers");
        return bind(resolve(local), local.toString(), maxPayload, clock, channel -> encrypt(channel, context, workers));
    }

    /**
     * Encrypts a connection.
     *
     * @param channel The channel.
     * @param context The certificate.
     * @param workers The workers.
     * @return The link.
     */
    private static Link encrypt(SocketChannel channel, SSLContext context, WorkerPool workers)
    {
        final SSLEngine engine = context.createSSLEngine();
        engine.setUseClientMode(false);
        return new TlsLink(channel, engine, workers);
    }

    /**
     * Gives an address to the system.
     *
     * @param local The address.
     * @return The address, resolved: a literal is never looked up.
     */
    private static InetSocketAddress resolve(NetAddress local)
    {
        Checks.notNull(local, "Local address");
        TransportArguments.checkPort(local.getPort());
        try
        {
            return new InetSocketAddress(InetAddress.getByName(local.getHost()), local.getPort());
        }
        catch (final UnknownHostException exception)
        {
            throw new IllegalArgumentException("Invalid address: " + local, exception);
        }
    }

    /**
     * Opens a listening channel.
     *
     * @param local The local address.
     * @param description The local address, for the error message.
     * @param maxPayload The maximum payload, in bytes.
     * @param clock The time.
     * @param linker Makes the links.
     * @return The transport.
     */
    private static WebSocketServerTransport bind(InetSocketAddress local,
                                                 String description,
                                                 int maxPayload,
                                                 Clock clock,
                                                 Linker linker)
    {
        TransportArguments.checkMaxPayload(maxPayload);
        Checks.notNull(clock, "Clock");
        ServerSocketChannel channel = null;
        try
        {
            channel = ServerSocketChannel.open();
            channel.socket().bind(local);
            channel.configureBlocking(false);
            final NetAddress bound = describe((InetSocketAddress) channel.socket().getLocalSocketAddress());
            return new WebSocketServerTransport(channel, bound, maxPayload, clock, linker);
        }
        catch (final IOException exception)
        {
            throw release(channel, new NetworkException("Cannot listen on " + description, exception));
        }
    }

    /**
     * Closes a channel that cannot listen.
     *
     * @param channel The channel, {@code null} if it was not opened.
     * @param failure The failure.
     * @return The failure.
     */
    private static NetworkException release(ServerSocketChannel channel, NetworkException failure)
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
        return failure;
    }

    /**
     * Returns the address of a socket.
     *
     * @param socket The address of the system.
     * @return The address, without the zone of an IPv6 one.
     */
    private static NetAddress describe(InetSocketAddress socket)
    {
        final String host = socket.getAddress().getHostAddress();
        final int zone = host.indexOf('%');
        return NetAddress.parse(zone < 0 ? host : host.substring(0, zone), socket.getPort());
    }

    /** The open connections, in their order. */
    private final List<WebSocketPeer> peers = new ArrayList<>();
    /** The listening channel, not blocking, owned. */
    private final ServerSocketChannel server;
    /** The local address. */
    private final NetAddress local;
    /** The maximum payload, in bytes. */
    private final int maxPayload;
    /** The time. */
    private final Clock clock;
    /** Makes the links. */
    private final Linker linker;
    /** The datagram that is sent. */
    private final byte[] outgoing;
    /** The connection the next poll reads first, so that each is read in turn. */
    private int next;
    /** The time of the last look for new connections. */
    private long accepted;
    /** The datagrams dropped for their size by the connections removed. */
    private int oversizedDrops;
    /** The datagrams not sent. */
    private int sendFailures;
    /** Last failure of a connection, kept for diagnosis, {@code null} if none. */
    private IOException failure;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates a transport.
     *
     * @param server The listening channel, owned.
     * @param local The local address.
     * @param maxPayload The maximum payload, in bytes.
     * @param clock The time.
     * @param linker Makes the links.
     */
    private WebSocketServerTransport(ServerSocketChannel server,
                                     NetAddress local,
                                     int maxPayload,
                                     Clock clock,
                                     Linker linker)
    {
        this.server = server;
        this.local = local;
        this.maxPayload = maxPayload;
        this.clock = clock;
        this.linker = linker;
        outgoing = new byte[maxPayload];
        accepted = clock.nanoTime() - ACCEPT_PERIOD;
    }

    /**
     * Returns the number of open connections.
     *
     * @return The number.
     */
    int getConnectionCount()
    {
        return peers.size();
    }

    /**
     * Returns the last failure of a connection.
     *
     * @return The failure, {@code null} if none.
     */
    IOException getFailure()
    {
        return failure;
    }

    @Override
    public void send(NetWriter datagram, NetAddress target)
    {
        TransportArguments.checkSend(datagram, target, maxPayload, closed);
        for (int i = 0; i < peers.size(); i++)
        {
            final WebSocketPeer peer = peers.get(i);
            if (!peer.isClosed() && target.equals(peer.getAddress()))
            {
                datagram.copyTo(outgoing, 0);
                if (!peer.send(outgoing, datagram.getSize()))
                {
                    sendFailures++;
                }
            }
        }
    }

    @Override
    public NetAddress poll(NetReader into)
    {
        TransportArguments.checkPoll(into, maxPayload, closed);
        final long now = clock.nanoTime();
        if (now - accepted >= ACCEPT_PERIOD)
        {
            accepted = now;
            accept();
        }
        NetAddress sender = null;
        final int count = peers.size();
        for (int i = 0; i < count && sender == null; i++)
        {
            final int index = (next + i) % count;
            final WebSocketPeer peer = peers.get(index);
            if (peer.poll(into, now))
            {
                sender = peer.getAddress();
                next = index + 1;
            }
        }
        for (int i = peers.size() - 1; i >= 0; i--)
        {
            if (peers.get(i).isClosed())
            {
                remove(i);
            }
        }
        if (next >= peers.size())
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
        for (int i = 0; i < peers.size(); i++)
        {
            drops += peers.get(i).getOversized();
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
            for (int i = 0; i < peers.size(); i++)
            {
                peers.get(i).close();
            }
            peers.clear();
            try
            {
                server.close();
            }
            catch (final IOException exception)
            {
                throw new NetworkException("Cannot close the socket of " + local, exception);
            }
        }
    }

    /**
     * Accepts the connections that wait, {@link #MAX_CONNECTIONS} at most.
     */
    private void accept()
    {
        boolean more = true;
        for (int i = 0; more && i < MAX_CONNECTIONS; i++)
        {
            final SocketChannel channel;
            try
            {
                channel = server.accept();
            }
            catch (final IOException exception)
            {
                throw new NetworkException("Cannot accept a connection on " + local, exception);
            }
            more = channel != null;
            if (more)
            {
                add(channel);
            }
        }
    }

    /**
     * Adds a connection, or closes it when there is no room or it is already lost.
     *
     * @param channel The channel.
     */
    private void add(SocketChannel channel)
    {
        boolean added = false;
        try
        {
            if (makeRoom())
            {
                channel.configureBlocking(false);
                channel.setOption(StandardSocketOptions.TCP_NODELAY, Boolean.TRUE);
                final InetSocketAddress remote = (InetSocketAddress) channel.socket().getRemoteSocketAddress();
                if (remote != null)
                {
                    final long now = clock.nanoTime();
                    peers.add(new WebSocketPeer(linker.link(channel), describe(remote), maxPayload, now));
                    added = true;
                }
            }
        }
        catch (final IOException exception)
        {
            failure = exception;
        }
        if (!added)
        {
            Dialer.release(channel);
        }
    }

    /**
     * Makes room for a connection: when none is left, the oldest whose client never sent a datagram is closed.
     *
     * @return {@code true} if there is room.
     */
    private boolean makeRoom()
    {
        for (int i = 0; peers.size() >= MAX_CONNECTIONS && i < peers.size(); i++)
        {
            if (!peers.get(i).isUsed())
            {
                peers.get(i).close();
                remove(i);
            }
        }
        return peers.size() < MAX_CONNECTIONS;
    }

    /**
     * Removes a closed connection.
     *
     * @param index Its index.
     */
    private void remove(int index)
    {
        final WebSocketPeer peer = peers.remove(index);
        oversizedDrops += peer.getOversized();
        if (peer.getFailure() != null)
        {
            failure = peer.getFailure();
        }
        if (next > index)
        {
            next--;
        }
    }

    /**
     * Makes the link of a connection accepted.
     */
    @FunctionalInterface
    private interface Linker
    {
        /**
         * Makes the link.
         *
         * @param channel The channel, not blocking.
         * @return The link, which owns the channel.
         */
        Link link(SocketChannel channel);
    }
}
