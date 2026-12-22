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
import java.net.SocketException;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.channels.DatagramChannel;
import java.nio.channels.UnsupportedAddressTypeException;
import java.util.HashMap;
import java.util.Map;

/**
 * Transport over one non-blocking UDP socket (REQ-NET-002, REQ-NET-013, REQ-NET-016, ADR-0039 sections 1 and 11,
 * ADR-0101, ADR-0110).
 *
 * <p>
 * A {@code java.nio.channels.DatagramChannel} opened with calls of Android API 1 only: {@code open()},
 * {@code socket().bind(...)}, {@code configureBlocking(false)}, {@code receive} and {@code send}
 * ({@code DatagramChannel.bind} and {@code open(ProtocolFamily)}, API 24, are not needed). The socket is bound at
 * creation, to the wildcard address ({@link #open(int, int)}: every local interface, IPv4 and IPv6 where the system
 * has a dual-stack socket) or to one local address ({@link #open(NetAddress, int)}). A server binds the game port
 * ({@link #DEFAULT_PORT} by default), a client an ephemeral port ({@link #EPHEMERAL_PORT}). Nothing blocks, no thread
 * is started; {@link #poll(NetReader)} reads one datagram per call.
 * </p>
 *
 * <p>
 * A received datagram larger than the maximum payload is detected with a receive buffer one byte larger, then dropped
 * and counted. A datagram the system refuses to send (an unreachable network, an address family the socket cannot
 * reach, a full send buffer) is counted ({@link #getSendFailures()}). A datagram from source port {@code 0}, which UDP
 * allows and nobody can answer, is dropped. One poll drops {@value #MAX_DROPS} datagrams at most (too large or from
 * port {@code 0}), then returns {@code null} although others may wait, so that a flood of them never keeps the game in
 * a poll (ADR-0466). Port forwarding for internet play is the host's business; host names are not resolved (IP literals
 * only, {@link NetAddress}).
 * </p>
 *
 * <p>
 * Broadcast: only a transport opened with {@link #openBroadcast()}, the one of a {@link Discovery}, may send to a
 * broadcast address ({@code SO_BROADCAST}, {@code socket().setBroadcast(true)}, API 1); the others have the option
 * off. Where the system enforces it (Linux, macOS, Android), a datagram they send to a broadcast address is refused
 * and counted in {@link #getSendFailures()}, so that a server does not answer a spoofed broadcast source; Windows did
 * not refuse it from a dual-stack socket, where the padding of the requests and the rate limit of the server still
 * bound what such an answer sends (ADR-0110).
 * </p>
 *
 * <p>
 * Allocation: sending and polling allocate nothing on the engine side; the sender of a received datagram is looked up
 * in a cache of the last {@value #SENDER_CACHE} senders, cleared when full, so that a known sender gives the same
 * {@link NetAddress} instance. What the JDK allocates for a received sender address is measured in the batch that
 * introduced this class (ADR-0101): nothing for a sender that is the same as the previous one on the desktop JDK,
 * whose channel keeps its last sender address. Runtime thread; not thread-safe. Network calls must not run on the
 * Android main thread, and the game declares {@code android.permission.INTERNET}.
 * </p>
 *
 * @since 11.0.0
 */
public final class UdpTransport implements Transport
{
    /** Default game port of a server (ADR-0039). */
    public static final int DEFAULT_PORT = 19_880;
    /** Port asking the system for an ephemeral port when binding, as a client does. */
    public static final int EPHEMERAL_PORT = 0;
    /** Lowest port that can be bound explicitly. */
    public static final int LOWEST_PORT = 1024;
    /** Highest port. */
    public static final int HIGHEST_PORT = 65_535;
    /** Default maximum payload of a datagram, in bytes, below common path MTUs (ADR-0039). */
    public static final int DEFAULT_MAX_PAYLOAD = 1200;
    /** Lowest maximum payload of a datagram, in bytes. */
    public static final int LOWEST_MAX_PAYLOAD = 512;
    /** Highest maximum payload of a datagram, in bytes: an Ethernet MTU of 1,500 minus the IPv4 and UDP headers. */
    public static final int HIGHEST_MAX_PAYLOAD = 1472;

    /** Senders kept by the cache of a transport before it is cleared (ADR-0101). */
    static final int SENDER_CACHE = 256;
    /** Datagrams one poll drops at most before it returns (ADR-0466). */
    static final int MAX_DROPS = 100;

    /** Error message of a missing local address. */
    private static final String ERROR_LOCAL = "Missing local address";
    /** Error message of a socket that cannot be opened. */
    private static final String ERROR_OPEN = "Cannot open a UDP socket";
    /** Error message of a socket that cannot be bound. */
    private static final String ERROR_BIND = "Cannot bind a UDP socket to ";
    /** Error message of a socket failing while receiving. */
    private static final String ERROR_RECEIVE = "UDP socket failed while receiving on ";
    /** Error message of a socket option that cannot be read. */
    private static final String ERROR_OPTION = "Cannot read the broadcast option of the UDP socket of ";
    /** Error message of a socket that cannot be closed. */
    private static final String ERROR_CLOSE = "Cannot close the UDP socket of ";
    /** Description of the wildcard address. */
    private static final String WILDCARD = "the wildcard address, port ";

    /**
     * Opens a transport bound to a port of every local interface, with the default maximum payload
     * ({@link #DEFAULT_MAX_PAYLOAD}).
     *
     * @param port The port, {@link #EPHEMERAL_PORT} for an ephemeral port, or in {@code [1024, 65535]}.
     * @return The transport, open.
     * @throws IllegalArgumentException If the port is out of range.
     * @throws NetworkException If the socket cannot be opened or bound (port in use).
     */
    public static UdpTransport open(int port)
    {
        return open(port, DEFAULT_MAX_PAYLOAD);
    }

    /**
     * Opens a transport bound to a port of every local interface.
     *
     * @param port The port, {@link #EPHEMERAL_PORT} for an ephemeral port, or in {@code [1024, 65535]}.
     * @param maxPayload The maximum payload, in bytes, in {@code [512, 1472]}.
     * @return The transport, open.
     * @throws IllegalArgumentException If the port or the maximum payload is out of range.
     * @throws NetworkException If the socket cannot be opened or bound (port in use).
     */
    public static UdpTransport open(int port, int maxPayload)
    {
        TransportChecks.checkPort(port);
        TransportChecks.checkMaxPayload(maxPayload);
        return bind(new InetSocketAddress(port), WILDCARD + port, maxPayload, false);
    }

    /**
     * Opens a transport allowed to send to broadcast addresses, such as {@code 255.255.255.255}, for a
     * {@link Discovery}: bound to an ephemeral port of every local interface, as {@link #open(int)} (the local address
     * is the IPv4 wildcard {@code 0.0.0.0}, or {@code ::} on a system with a dual-stack socket, which sends to IPv4
     * broadcast addresses too), with the default maximum payload ({@link #DEFAULT_MAX_PAYLOAD}). Sending to a
     * broadcast address needs no permission beyond {@code android.permission.INTERNET} on Android; receiving
     * broadcasts is the business of the server's device (the Wi-Fi multicast lock).
     *
     * @return The transport, open.
     * @throws NetworkException If the socket cannot be opened, bound or allowed to broadcast.
     */
    public static UdpTransport openBroadcast()
    {
        return bind(new InetSocketAddress(EPHEMERAL_PORT), WILDCARD + EPHEMERAL_PORT, DEFAULT_MAX_PAYLOAD, true);
    }

    /**
     * Opens a transport bound to one local address, such as the loopback address {@code 127.0.0.1} or {@code ::1}.
     *
     * @param local The local address (never {@code null}); its port {@link #EPHEMERAL_PORT} for an ephemeral port, or
     *            in {@code [1024, 65535]}.
     * @param maxPayload The maximum payload, in bytes, in {@code [512, 1472]}.
     * @return The transport, open.
     * @throws IllegalArgumentException If {@code local} is {@code null}, or the port or the maximum payload is out of
     *             range.
     * @throws NetworkException If the socket cannot be opened or bound (port in use, address not local, address family
     *             not available).
     */
    public static UdpTransport open(NetAddress local, int maxPayload)
    {
        if (local == null)
        {
            throw new IllegalArgumentException(ERROR_LOCAL);
        }
        TransportChecks.checkPort(local.getPort());
        TransportChecks.checkMaxPayload(maxPayload);
        return bind(local.getSocketAddress(), local.toString(), maxPayload, false);
    }

    /**
     * Opens a non-blocking channel and binds its socket.
     *
     * @param local The local socket address.
     * @param description The local address, for the error message.
     * @param maxPayload The maximum payload, in bytes.
     * @param broadcast {@code true} to allow sending to broadcast addresses.
     * @return The transport.
     * @throws NetworkException If the socket cannot be opened, bound or allowed to broadcast.
     */
    private static UdpTransport bind(InetSocketAddress local, String description, int maxPayload, boolean broadcast)
    {
        final DatagramChannel channel;
        try
        {
            channel = DatagramChannel.open();
        }
        catch (final IOException exception)
        {
            throw new NetworkException(ERROR_OPEN, exception);
        }
        final SocketAddress bound;
        try
        {
            channel.socket().bind(local);
            channel.socket().setBroadcast(broadcast);
            channel.configureBlocking(false);
            bound = channel.socket().getLocalSocketAddress();
        }
        catch (final IOException | UnsupportedAddressTypeException exception)
        {
            throw closing(channel, new NetworkException(ERROR_BIND + description, exception));
        }
        return new UdpTransport(channel, NetAddress.of((InetSocketAddress) bound), maxPayload);
    }

    /**
     * Closes a channel after a failure, keeping the failure of the close as suppressed.
     *
     * @param channel The channel.
     * @param failure The failure.
     * @return The failure, to throw.
     */
    private static NetworkException closing(DatagramChannel channel, NetworkException failure)
    {
        try
        {
            channel.close();
        }
        catch (final IOException exception)
        {
            failure.addSuppressed(exception);
        }
        return failure;
    }

    /**
     * Senders already seen, by the socket address the JDK reported; its table grows with the first senders and is
     * kept when cleared.
     */
    private final Map<SocketAddress, NetAddress> senders = new HashMap<>();
    /** Channel, non-blocking. */
    private final DatagramChannel channel;
    /** Local address. */
    private final NetAddress local;
    /** Maximum payload, in bytes. */
    private final int maxPayload;
    /** Bytes of the datagram sent. */
    private final byte[] sent;
    /** Buffer over {@link #sent}. */
    private final ByteBuffer sendBuffer;
    /**
     * {@link #sendBuffer} seen as a {@link Buffer}: its {@code clear} and {@code limit} return {@code Buffer} on
     * Android below API 34, where {@code ByteBuffer} does not override them.
     */
    private final Buffer sendView;
    /** Bytes of the datagram received: one more than the maximum payload, to detect a larger datagram. */
    private final byte[] received;
    /** Buffer over {@link #received}. */
    private final ByteBuffer receiveBuffer;
    /** {@link #receiveBuffer} seen as a {@link Buffer}, as {@link #sendView}. */
    private final Buffer receiveView;
    /** Received datagrams dropped for their size. */
    private int oversizedDrops;
    /** Datagrams the system refused to send. */
    private int sendFailures;
    /** Last failure to send, kept for diagnosis, {@code null} if none. */
    private Exception sendFailure;
    /** Closed flag. */
    private boolean closed;

    /**
     * Creates a transport over a bound channel.
     *
     * @param channel The channel, bound and non-blocking, owned by the transport.
     * @param local The local address.
     * @param maxPayload The maximum payload, in bytes.
     */
    private UdpTransport(DatagramChannel channel, NetAddress local, int maxPayload)
    {
        this.channel = channel;
        this.local = local;
        this.maxPayload = maxPayload;
        sent = new byte[maxPayload];
        sendBuffer = ByteBuffer.wrap(sent);
        sendView = sendBuffer;
        received = new byte[maxPayload + 1];
        receiveBuffer = ByteBuffer.wrap(received);
        receiveView = receiveBuffer;
    }

    /**
     * Returns the last failure to send, for diagnosis.
     *
     * @return The failure, {@code null} if none or if the send buffer was full.
     */
    Exception getSendFailure()
    {
        return sendFailure;
    }

    /**
     * Tells whether the socket may send to broadcast addresses, for the tests of the package.
     *
     * @return {@code true} if {@code SO_BROADCAST} is on.
     * @throws NetworkException If the socket fails.
     */
    boolean isBroadcast()
    {
        try
        {
            return channel.socket().getBroadcast();
        }
        catch (final SocketException exception)
        {
            throw new NetworkException(ERROR_OPTION + local, exception);
        }
    }

    /**
     * Loads the datagram of the receive buffer into a reader, unless it is dropped.
     *
     * @param socket The socket address of its sender, reported by the JDK.
     * @param into The reader, unchanged when the datagram is dropped.
     * @return The sender, or {@code null} if dropped: too large, counted, or from port {@code 0}.
     */
    private NetAddress load(SocketAddress socket, NetReader into)
    {
        NetAddress sender = null;
        if (receiveView.position() > maxPayload)
        {
            oversizedDrops++;
        }
        else
        {
            sender = sender(socket);
        }
        if (sender != null)
        {
            into.load(received, 0, receiveView.position());
        }
        return sender;
    }

    /**
     * Returns the address of a sender, from the cache when already seen.
     *
     * @param socket The socket address reported by the JDK.
     * @return The address, or {@code null} if its port is {@code 0}: no answer reaches it.
     */
    NetAddress sender(SocketAddress socket)
    {
        NetAddress sender = senders.get(socket);
        if (sender == null && ((InetSocketAddress) socket).getPort() != EPHEMERAL_PORT)
        {
            if (senders.size() == SENDER_CACHE)
            {
                senders.clear();
            }
            sender = NetAddress.of((InetSocketAddress) socket);
            senders.put(socket, sender);
        }
        return sender;
    }

    @Override
    public void send(NetWriter datagram, NetAddress target)
    {
        TransportChecks.checkSend(datagram, target, maxPayload, closed);
        final int size = datagram.getSize();
        System.arraycopy(datagram.getBuffer(), 0, sent, 0, size);
        sendView.clear();
        sendView.limit(size);
        try
        {
            if (channel.send(sendBuffer, target.getSocketAddress()) < size)
            {
                sendFailures++;
            }
        }
        catch (final IOException | UnsupportedAddressTypeException exception)
        {
            sendFailure = exception;
            sendFailures++;
        }
    }

    @Override
    public NetAddress poll(NetReader into)
    {
        TransportChecks.checkPoll(into, maxPayload, closed);
        NetAddress sender = null;
        SocketAddress socket = receive();
        int polled = 0;
        while (socket != null && sender == null)
        {
            sender = load(socket, into);
            polled++;
            socket = null;
            if (sender == null && polled < MAX_DROPS)
            {
                socket = receive();
            }
        }
        return sender;
    }

    /**
     * Receives the next datagram into the receive buffer, cleared first.
     *
     * @return The address of its sender, or {@code null} if none waits.
     * @throws NetworkException If the socket fails.
     */
    private SocketAddress receive()
    {
        receiveView.clear();
        try
        {
            return channel.receive(receiveBuffer);
        }
        catch (final IOException exception)
        {
            throw new NetworkException(ERROR_RECEIVE + local, exception);
        }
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
        return oversizedDrops;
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
            senders.clear();
            try
            {
                channel.close();
            }
            catch (final IOException exception)
            {
                throw new NetworkException(ERROR_CLOSE + local, exception);
            }
        }
    }
}
