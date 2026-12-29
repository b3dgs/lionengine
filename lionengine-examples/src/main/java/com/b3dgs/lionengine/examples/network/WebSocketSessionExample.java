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
package com.b3dgs.lionengine.examples.network;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.Delivery;
import com.b3dgs.lionengine.network.MessageCodec;
import com.b3dgs.lionengine.network.MessageType;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.network.websocket.SocketWebSockets;
import com.b3dgs.lionengine.network.websocket.WebSocketConfig;
import com.b3dgs.lionengine.network.websocket.WebSocketServerTransport;
import com.b3dgs.lionengine.network.websocket.WebSocketTransport;

/**
 * A server listening on UDP and on WebSocket at once, joined by one client over each, every player greeting the server
 * (REQ-NET-021, ADR-0580).
 *
 * <p>
 * The server, on a computer or a device, takes a {@link WebSocketServerTransport} with
 * {@link NetworkServer#addTransport(Transport)}. The client over WebSocket runs over a
 * {@link WebSocketTransport} and joins {@link WebSocketTransport#SERVER}, the protocol of {@code network} unchanged
 * above it. In a page, the same client takes {@code BrowserWebSockets} in place of {@link SocketWebSockets}, and a page
 * read over {@code https://} joins a {@code wss://} server: a server opened with
 * {@link WebSocketServerTransport#openSecure}, or a proxy with a certificate in front of this one. The run updates
 * every session each millisecond with the real time, at most five seconds, until each player's greeting has arrived.
 * </p>
 *
 * @since 11.0.0
 */
public final class WebSocketSessionExample
{
    /** Name of the player over UDP. */
    public static final String UDP_PLAYER = "Over UDP";
    /** Name of the player over WebSocket. */
    public static final String WEB_PLAYER = "Over WebSocket";

    /** Loopback address. */
    private static final String LOOPBACK = "127.0.0.1";
    /** Longest run, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(5L);
    /** Pause between two updates, in nanoseconds. */
    private static final long PAUSE = TimeUnit.MILLISECONDS.toNanos(1L);
    /** Longest greeting, in characters. */
    private static final int MAX_TEXT = 64;
    /** Greeting of a player. */
    private static final String HELLO = "Hello from ";
    /** Reliable greeting of a player. */
    private static final MessageType<String> GREETING = new MessageType<>("example:greeting",
                                                                          Delivery.RELIABLE,
                                                                          new TextCodec());

    /**
     * Runs the example.
     *
     * @param workers The workers of the platform, which open the connection.
     * @return The greetings the server received, in their order.
     */
    public static List<String> run(WorkerPool workers)
    {
        final Clock time = System::nanoTime;
        final List<String> greetings = new ArrayList<>();
        final UdpTransport udpTransport = UdpTransport.open(NetAddress.parse(LOOPBACK, 0),
                                                            UdpTransport.DEFAULT_MAX_PAYLOAD);
        final NetAddress udp = udpTransport.getLocalAddress();
        try (NetworkServer server = new NetworkServer(JoinConfigs.server().withMessageTypes(GREETING),
                                                      udpTransport,
                                                      time))
        {
            final WebSocketServerTransport web = WebSocketServerTransport.open(NetAddress.parse(LOOPBACK, 0),
                                                                               UdpTransport.DEFAULT_MAX_PAYLOAD,
                                                                               time);
            server.addTransport(web);
            server.addMessageListener(GREETING, (sender, text) -> greetings.add(text));
            final String url = "ws://" + LOOPBACK + ":" + web.getLocalAddress().getPort();
            try (NetworkClient overUdp = new NetworkClient(JoinConfigs.client(udp, UDP_PLAYER)
                                                                      .withMessageTypes(GREETING),
                                                           UdpTransport.open(NetAddress.parse(LOOPBACK, 0),
                                                                             UdpTransport.DEFAULT_MAX_PAYLOAD),
                                                           time);
                 NetworkClient overWeb = new NetworkClient(JoinConfigs.client(WebSocketTransport.SERVER, WEB_PLAYER)
                                                                      .withMessageTypes(GREETING),
                                                           connect(url, workers, time),
                                                           time))
            {
                overUdp.connect();
                overWeb.connect();
                exchange(server, overUdp, overWeb, greetings);
            }
        }
        return greetings;
    }

    /**
     * Creates the transport of a client over WebSocket.
     *
     * @param url The address of the server.
     * @param workers The workers of the platform.
     * @param time The time.
     * @return The transport, which connects with the client.
     */
    private static Transport connect(String url, WorkerPool workers, Clock time)
    {
        return new WebSocketTransport(new SocketWebSockets(workers),
                                      new WebSocketConfig(url),
                                      UdpTransport.DEFAULT_MAX_PAYLOAD,
                                      time);
    }

    /**
     * Updates the sessions until both greetings arrived, each sent once its client is connected.
     *
     * @param server The server.
     * @param overUdp The client over UDP.
     * @param overWeb The client over WebSocket.
     * @param greetings The greetings received.
     */
    private static void exchange(NetworkServer server,
                                 NetworkClient overUdp,
                                 NetworkClient overWeb,
                                 List<String> greetings)
    {
        final boolean[] sent = new boolean[2];
        final NetworkClient[] clients =
        {
            overUdp, overWeb
        };
        final long start = System.nanoTime();
        while (greetings.size() < clients.length && System.nanoTime() - start < TIMEOUT)
        {
            server.update();
            for (int i = 0; i < clients.length; i++)
            {
                clients[i].update();
                if (!sent[i] && clients[i].getState() == ConnectionState.CONNECTED)
                {
                    clients[i].send(GREETING, HELLO + clients[i].getConfig().getPlayerName());
                    sent[i] = true;
                }
            }
            LockSupport.parkNanos(PAUSE);
        }
    }

    /**
     * Private constructor.
     */
    private WebSocketSessionExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Codec of a greeting.
     */
    private static final class TextCodec implements MessageCodec<String>
    {
        /**
         * Creates the codec.
         */
        TextCodec()
        {
            super();
        }

        @Override
        public void write(NetWriter writer, String message)
        {
            writer.writeString(message, MAX_TEXT);
        }

        @Override
        public String read(NetReader reader)
        {
            return reader.readString(MAX_TEXT);
        }
    }
}
