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

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.Delivery;
import com.b3dgs.lionengine.network.MessageCodec;
import com.b3dgs.lionengine.network.MessageType;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.StreamTransport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * A server listening on UDP and on TCP at once, joined by one client over each, every player greeting the server
 * (REQ-NET-018, ADR-0400).
 *
 * <p>
 * The server takes a {@link UdpTransport} at its creation and a {@link StreamTransport} with
 * {@link NetworkServer#addTransport(com.b3dgs.lionengine.network.Transport)}; the client over TCP runs over a
 * {@link StreamTransport} of its own, the protocol of {@code network} unchanged above it. Both listen on the loopback
 * address {@code 127.0.0.1}, on ports the system chooses; on a device reached through USB, the game listens on TCP
 * there, and {@code adb forward tcp:19890 tcp:19890} lets the computer connect to {@code 127.0.0.1:19890}. The run
 * updates every session each millisecond with the real time, at most five seconds, until each player's greeting has
 * arrived.
 * </p>
 *
 * @since 11.0.0
 */
public final class StreamTransportExample
{
    /** Name of the player over UDP. */
    public static final String UDP_PLAYER = "Over UDP";
    /** Name of the player over TCP. */
    public static final String TCP_PLAYER = "Over TCP";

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
     * @return The greetings the server received, in their order.
     */
    public static List<String> run()
    {
        final NetworkTime time = System::nanoTime;
        final List<String> greetings = new ArrayList<>();
        final UdpTransport udpTransport = UdpTransport.open(NetAddress.parse(LOOPBACK, 0),
                                                            UdpTransport.DEFAULT_MAX_PAYLOAD);
        final NetAddress udp = udpTransport.getLocalAddress();
        try (NetworkServer server = new NetworkServer(JoinConfigs.server().withMessageTypes(GREETING),
                                                      udpTransport,
                                                      time))
        {
            final StreamTransport tcp = StreamTransport.open(NetAddress.parse(LOOPBACK, 0),
                                                             UdpTransport.DEFAULT_MAX_PAYLOAD);
            server.addTransport(tcp);
            server.addMessageListener(GREETING, (sender, text) -> greetings.add(text));
            try (NetworkClient overUdp = new NetworkClient(JoinConfigs.client(udp, UDP_PLAYER)
                                                                      .withMessageTypes(GREETING),
                                                           UdpTransport.open(NetAddress.parse(LOOPBACK, 0),
                                                                             UdpTransport.DEFAULT_MAX_PAYLOAD),
                                                           time);
                 NetworkClient overTcp = new NetworkClient(JoinConfigs.client(tcp.getLocalAddress(), TCP_PLAYER)
                                                                      .withMessageTypes(GREETING),
                                                           StreamTransport.open(NetAddress.parse(LOOPBACK, 0),
                                                                                UdpTransport.DEFAULT_MAX_PAYLOAD),
                                                           time))
            {
                overUdp.connect();
                overTcp.connect();
                exchange(server, overUdp, overTcp, greetings);
            }
        }
        return greetings;
    }

    /**
     * Updates the sessions until both greetings arrived, each sent once its client is connected.
     *
     * @param server The server.
     * @param overUdp The client over UDP.
     * @param overTcp The client over TCP.
     * @param greetings The greetings received.
     */
    private static void exchange(NetworkServer server,
                                 NetworkClient overUdp,
                                 NetworkClient overTcp,
                                 List<String> greetings)
    {
        final boolean[] sent = new boolean[2];
        final NetworkClient[] clients =
        {
            overUdp, overTcp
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
    private StreamTransportExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example and logs the greetings.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        for (final String greeting : run())
        {
            log.log(LogLevel.INFO, greeting);
        }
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
