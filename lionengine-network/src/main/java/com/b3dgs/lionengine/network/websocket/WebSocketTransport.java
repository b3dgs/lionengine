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

import java.util.ArrayDeque;
import java.util.Queue;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.Transport;

/**
 * Transport of a client that joins a server over WebSocket: the one of a page, where no datagram exists, and an
 * encrypted one everywhere with {@code wss://} (REQ-NET-021, ADR-0580). Each datagram is one binary message.
 *
 * <p>
 * It reaches one server, a {@link WebSocketServerTransport}, whose URL it is given. A name of host and an encryption
 * have no {@link NetAddress}: the client joins {@link #SERVER}, which names the other end of this transport: {@code new
 * ClientConfig(WebSocketTransport.SERVER, ...)}.
 * </p>
 *
 * <p>
 * The first datagram opens the connection; those sent meanwhile wait for it, {@value #MAX_WAITING} at most. A
 * connection lost is opened again by a later datagram, 1 s after its end: the session itself ends by its timeout, and
 * the client may then connect again. A datagram is not sent, and counted, when 64 KiB wait already. WebSocket delivers
 * in order: a packet lost on the way delays those behind it, which UDP does not.
 * </p>
 *
 * <p>
 * Nothing blocks. A datagram received allocates its array, which the browser and {@link WebSocketListener} give.
 * Runtime thread; not thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class WebSocketTransport implements Transport
{
    /** The name of the server at the other end, an address reserved for documentation (RFC 5737) that no host has. */
    public static final NetAddress SERVER = NetAddress.parse("192.0.2.1", 1);
    /** Most datagrams that wait for the opening. */
    public static final int MAX_WAITING = 32;

    /** The name of this end. */
    private static final NetAddress LOCAL = NetAddress.parse("192.0.2.2", 1);
    /** Most bytes that wait for the network. */
    private static final int MAX_BUFFERED = 65_536;
    /** Time between the end of a connection and the next one, in nanoseconds. */
    private static final long RETRY = 1_000_000_000L;

    /** Opens the connections. */
    private final WebSockets sockets;
    /** The server. */
    private final WebSocketConfig config;
    /** The maximum payload, in bytes. */
    private final int maxPayload;
    /** The time. */
    private final Clock clock;
    /** The datagrams that wait for the opening. */
    private final Queue<byte[]> waiting = new ArrayDeque<>();
    /** The datagrams received and not polled. */
    private final Queue<byte[]> received = new ArrayDeque<>();
    /** The datagram that is sent. */
    private final byte[] outgoing;
    /** Hears the connection. */
    private final WebSocketListener listener = new Listener();
    /** The connection, {@code null} if none. */
    private WebSocket socket;
    /** {@code true} once a connection ended. */
    private boolean lost;
    /** The time of the last end. */
    private long lostTime;
    /** The datagrams dropped for their size. */
    private int oversizedDrops;
    /** The datagrams not sent. */
    private int sendFailures;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates a transport, which opens nothing yet.
     *
     * @param sockets The connections of the platform (never {@code null}): {@link SocketWebSockets}, or
     *            {@code BrowserWebSockets} in a page.
     * @param config The server and the timeout of the opening (never {@code null}), without protocols: the server
     *             chooses none.
     * @param maxPayload The maximum payload, in bytes, in {@code [512, 1472]}.
     * @param clock The time (never {@code null}).
     * @throws IllegalArgumentException If an argument is invalid.
     */
    public WebSocketTransport(WebSockets sockets, WebSocketConfig config, int maxPayload, Clock clock)
    {
        this.sockets = Checks.notNull(sockets, "Connections");
        this.config = Checks.notNull(config, "Configuration");
        this.clock = Checks.notNull(clock, "Clock");
        TransportArguments.checkMaxPayload(maxPayload);
        if (!config.getProtocols().isEmpty())
        {
            throw new IllegalArgumentException("Protocols the server does not choose from: " + config.getProtocols());
        }
        this.maxPayload = maxPayload;
        outgoing = new byte[maxPayload];
    }

    @Override
    public void send(NetWriter datagram, NetAddress target)
    {
        TransportArguments.checkSend(datagram, target, maxPayload, closed);
        if (SERVER.equals(target))
        {
            if (socket == null && (!lost || clock.nanoTime() - lostTime >= RETRY))
            {
                socket = sockets.open(config, listener);
            }
            if (socket != null)
            {
                write(datagram);
            }
        }
    }

    @Override
    public NetAddress poll(NetReader into)
    {
        TransportArguments.checkPoll(into, maxPayload, closed);
        if (received.isEmpty() && socket != null)
        {
            socket.update();
        }
        final byte[] datagram = received.poll();
        if (datagram != null)
        {
            into.load(datagram, 0, datagram.length);
        }
        return datagram == null ? null : SERVER;
    }

    /**
     * Returns the name of this end, which has no address of its own.
     */
    @Override
    public NetAddress getLocalAddress()
    {
        return LOCAL;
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
            waiting.clear();
            received.clear();
            if (socket != null)
            {
                // What was sent last, such as the end of the session, leaves with this update.
                socket.update();
            }
            if (socket != null)
            {
                socket.close();
                socket = null;
            }
        }
    }

    /**
     * Returns the connection.
     *
     * @return The connection, {@code null} if none.
     */
    WebSocket getSocket()
    {
        return socket;
    }

    /**
     * Sends a datagram, or keeps it until the opening.
     *
     * @param datagram The datagram.
     */
    private void write(NetWriter datagram)
    {
        final int size = datagram.getSize();
        final boolean sent;
        if (socket.getState() == WebSocketState.CONNECTING)
        {
            sent = waiting.size() < MAX_WAITING;
            if (sent)
            {
                final byte[] copy = new byte[size];
                datagram.copyTo(copy, 0);
                waiting.add(copy);
            }
        }
        else
        {
            sent = socket.getBuffered() + size <= MAX_BUFFERED;
            if (sent)
            {
                datagram.copyTo(outgoing, 0);
                socket.send(outgoing, 0, size);
                // It leaves now instead of at the next poll.
                socket.update();
            }
        }
        if (!sent)
        {
            sendFailures++;
        }
    }

    /**
     * Keeps what the connection gives.
     */
    private final class Listener implements WebSocketListener
    {
        /**
         * Creates the listener.
         */
        Listener()
        {
            super();
        }

        @Override
        public void onOpen()
        {
            waiting.forEach(datagram -> socket.send(datagram, 0, datagram.length));
            waiting.clear();
        }

        @Override
        public void onText(String text)
        {
            // Not a datagram.
        }

        @Override
        public void onBinary(byte[] data)
        {
            if (data.length > maxPayload)
            {
                oversizedDrops++;
            }
            else
            {
                received.add(data);
            }
        }

        @Override
        public void onClosed(int code, String reason)
        {
            socket = null;
            waiting.clear();
            lost = true;
            lostTime = clock.nanoTime();
        }
    }
}
