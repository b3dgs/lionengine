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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Clock;

/**
 * Test the liveness of the sessions on a controllable time: keepalives, timeouts on both sides, graceful leaves,
 * the shutdown of the server, the order of the changes reported to listeners, the state checks, and a host's server on
 * UDP and loopback at once (REQ-NET-001, REQ-NET-006, ADR-0039 section 5, ADR-0103).
 */
final class NetworkLivenessTest
{
    /** Steps of one second at 60 Hz. */
    private static final int SECOND = 60;
    /** Keepalive interval, in nanoseconds. */
    private static final long KEEPALIVE = 100_000_000L;
    /** Timeout, in nanoseconds. */
    private static final long TIMEOUT = 10_000_000_000L;
    /** The longest silence of a live peer, in seconds: the keepalive interval and two steps. */
    private static final double ALIVE = 0.14;
    /** Local IPv4 address. */
    private static final String LOCAL_HOST = "127.0.0.1";
    /** Steps before the default timeout: the last one below 10 s. */
    private static final int BEFORE_TIMEOUT = 599;

    /** Rig of the test. */
    private final SessionRig rig = new SessionRig();

    /**
     * Closes the rig.
     */
    @AfterEach
    void cleanUp()
    {
        rig.close();
    }

    /**
     * Connected and silent otherwise, each side sends an empty {@code DATA} packet every 0.1 s.
     */
    @Test
    void testKeepalive()
    {
        final RecordingTransport transport = new RecordingTransport(rig.open(UdpTransport.EPHEMERAL_PORT),
                                                                    rig.getTime());
        final NetworkClient client = rig.client(rig.clientConfig("Ann"), transport);
        client.connect();
        rig.run(SessionRig.JOIN_STEPS);
        assertEquals(ConnectionState.CONNECTED, client.getState());
        transport.clear();

        rig.run(SECOND * 2);

        final List<Long> times = transport.times(PacketType.DATA);
        assertEquals(20, times.size());
        for (int i = 1; i < times.size(); i++)
        {
            final long gap = times.get(i).longValue() - times.get(i - 1).longValue();
            assertTrue(gap >= KEEPALIVE && gap < KEEPALIVE + SessionRig.STEP, () -> "Gap " + gap);
        }
        assertEquals(ConnectionState.CONNECTED, client.getState());
        assertEquals(1, rig.getServer().getConnectionCount());
    }

    /**
     * A client that stops sending is timed out by the server after 10 s, which sends {@code DISCONNECT}
     * {@link DisconnectReason#TIMEOUT} three times.
     */
    @Test
    void testServerTimesOutClient()
    {
        final NetworkClient client = rig.join("Ann", new EventLog());
        rig.run(2);
        final long silentSince = rig.getTime().nanoTime();
        rig.freeze(client);
        rig.run(BEFORE_TIMEOUT);

        assertTrue(rig.getTime().nanoTime() - silentSince < TIMEOUT);
        assertEquals(1, rig.getServer().getConnectionCount());

        rig.step();

        assertEquals(0, rig.getServer().getConnectionCount());
        try (RawPeer probe = new RawPeer(rig.open(UdpTransport.EPHEMERAL_PORT)))
        {
            assertNull(probe.poll());
        }
        client.update();

        assertEquals(ConnectionState.DISCONNECTED, client.getState());
    }

    /**
     * The three {@code DISCONNECT} packets sent at a timeout carry {@link DisconnectReason#TIMEOUT}; the client reports
     * the first one and counts the others as unexpected.
     */
    @Test
    void testTimeoutPackets()
    {
        final RecordingTransport transport = new RecordingTransport(rig.open(UdpTransport.EPHEMERAL_PORT),
                                                                    rig.getTime());
        final EventLog log = new EventLog();
        final NetworkClient client = rig.client(rig.clientConfig("Ann"), transport);
        client.addConnectionListener(log);
        client.connect();
        rig.run(SessionRig.JOIN_STEPS);
        rig.setServerRunning(false);
        rig.run(SECOND * 10);

        assertEquals(List.of("CONNECTING", "CONNECTED", "DISCONNECTED TIMEOUT"), log.getEvents());
        final int code = DisconnectReason.TIMEOUT.getCode();
        assertEquals(List.of(Integer.valueOf(code), Integer.valueOf(code), Integer.valueOf(code)),
                     transport.firstBytes(PacketType.DISCONNECT));

        rig.setServerRunning(true);
        rig.step();

        assertEquals(0, rig.getServer().getConnectionCount());
        assertEquals(2, rig.getServer().getDrops(DropCause.ADDRESS));
    }

    /**
     * A server that stops sending is timed out by the client after 10 s.
     */
    @Test
    void testClientTimesOutServer()
    {
        final EventLog log = new EventLog();
        final NetworkClient client = rig.join("Ann", log);
        rig.step();
        rig.setServerRunning(false);
        rig.run(BEFORE_TIMEOUT);

        assertEquals(ConnectionState.CONNECTED, client.getState());

        rig.step();

        assertEquals("DISCONNECTED TIMEOUT", log.last());
        assertEquals(ConnectionState.DISCONNECTED, client.getState());
    }

    /**
     * The silence of a peer is measured at each update on both sides: near the keepalive interval while it lives, the
     * time since its last packet once it stops, {@code 0} when it is back (ADR-0520).
     */
    @Test
    void testSilence()
    {
        final NetworkClient client = rig.join("Ann", new EventLog());
        rig.run(SECOND);
        final ConnectionStats ofServer = client.getStats();
        final ConnectionStats ofClient = rig.getServer().getStats(client.getPlayerId());
        for (int i = 0; i < SECOND; i++)
        {
            rig.step();
            assertTrue(ofServer.getSilence() < ALIVE, () -> "Server " + ofServer.getSilence());
            assertTrue(ofClient.getSilence() < ALIVE, () -> "Client " + ofClient.getSilence());
        }

        rig.freeze(client);
        rig.run(SECOND * 3);
        assertEquals(3.0, ofClient.getSilence(), ALIVE);

        client.update();
        rig.step();
        assertEquals(0.0, ofClient.getSilence());
        assertEquals(1, rig.getServer().getConnectionCount());
        assertEquals(0.0, ofServer.getSilence());

        rig.setServerRunning(false);
        for (int i = 0; i < SECOND * 2; i++)
        {
            rig.step();
            client.update();
        }
        assertEquals(2.0, ofServer.getSilence(), ALIVE);
    }

    /**
     * The timeout follows the configuration of each side.
     */
    @Test
    void testTimeoutConfigured()
    {
        try (SessionRig quick = new SessionRig(SessionRig.serverConfig().withTimeout(1.0)))
        {
            final NetworkClient client = quick.join("Ann", new EventLog());
            quick.run(2);
            quick.freeze(client);
            quick.run(SECOND - 1);

            assertEquals(1, quick.getServer().getConnectionCount());

            quick.step();

            assertEquals(0, quick.getServer().getConnectionCount());

            final EventLog log = new EventLog();
            final NetworkClient other = quick.client(quick.clientConfig("Bob").withTimeout(2.0));
            other.addConnectionListener(log);
            other.connect();
            quick.run(SessionRig.JOIN_STEPS);
            quick.setServerRunning(false);
            quick.run(SECOND * 2 - 1);

            assertEquals(ConnectionState.CONNECTED, other.getState());

            quick.step();

            assertEquals("DISCONNECTED TIMEOUT", log.last());
        }
    }

    /**
     * A client that leaves sends {@link DisconnectReason#QUIT} three times: the server ends its connection at once and
     * counts the two copies as from an unknown sender.
     */
    @Test
    void testGracefulLeave()
    {
        final EventLog log = new EventLog();
        final NetworkClient client = rig.join("Ann", log);
        rig.run(SECOND);
        rig.close(client);
        rig.close(client);
        rig.step();

        assertEquals(List.of("CONNECTING", "CONNECTED", "DISCONNECTED QUIT"), log.getEvents());
        assertEquals(0, rig.getServer().getConnectionCount());
        assertEquals(2, rig.getServer().getDrops(DropCause.ADDRESS));
        assertThrows(IllegalStateException.class, client::update);
        assertThrows(IllegalStateException.class, client::connect);
    }

    /**
     * A server that stops sends {@link DisconnectReason#SERVER_SHUTDOWN} three times: each client reports it and counts
     * the copies as unexpected.
     */
    @Test
    void testServerShutdown()
    {
        final EventLog ann = new EventLog();
        final EventLog bob = new EventLog();
        final NetworkClient first = rig.join("Ann", ann);
        final NetworkClient second = rig.join("Bob", bob);
        rig.getServer().close();
        rig.getServer().close();
        rig.setServerRunning(false);
        rig.step();

        assertEquals("DISCONNECTED SERVER_SHUTDOWN", ann.last());
        assertEquals("DISCONNECTED SERVER_SHUTDOWN", bob.last());
        assertEquals(2, first.getStats().getDrops(DropCause.UNEXPECTED));
        assertEquals(2, second.getStats().getDrops(DropCause.UNEXPECTED));
        final NetworkServer server = rig.getServer();
        assertThrows(IllegalStateException.class, server::update);
        final Transport transport = rig.open(UdpTransport.EPHEMERAL_PORT);
        assertThrows(IllegalStateException.class, () -> server.addTransport(transport));
        transport.close();
    }

    /**
     * Closing a connecting client reports {@link DisconnectReason#QUIT} without sending anything; closing a
     * disconnected one reports nothing.
     */
    @Test
    void testCloseNotConnected()
    {
        final RecordingTransport transport = new RecordingTransport(rig.open(UdpTransport.EPHEMERAL_PORT),
                                                                    rig.getTime());
        final EventLog log = new EventLog();
        final NetworkClient client = rig.client(rig.clientConfig("Ann"), transport);
        client.addConnectionListener(log);
        client.connect();
        rig.close(client);

        assertEquals(List.of("CONNECTING", "DISCONNECTED QUIT"), log.getEvents());
        assertEquals(1, transport.times(PacketType.CONNECT_REQUEST).size());
        assertEquals(0, transport.times(PacketType.DISCONNECT).size());

        final EventLog idle = new EventLog();
        final NetworkClient other = rig.client(rig.clientConfig("Bob"));
        other.addConnectionListener(idle);
        rig.close(other);

        assertTrue(idle.getEvents().isEmpty());
    }

    /**
     * A change caused by a listener reaches every listener after the current change; a listener added during a
     * delivery receives the next changes only; a removed listener receives nothing more.
     */
    @Test
    void testListenerOrder()
    {
        final List<String> order = new ArrayList<>();
        final EventLog late = new EventLog();
        final NetworkClient client = rig.client(rig.clientConfig("Ann"));
        final ConnectionListener closer = new Named("first", order)
        {
            @Override
            public void onConnected()
            {
                super.onConnected();
                client.addConnectionListener(late);
                client.close();
            }
        };
        final ConnectionListener second = new Named("second", order);
        client.addConnectionListener(closer);
        client.addConnectionListener(second);
        client.connect();
        rig.run(SessionRig.JOIN_STEPS);

        assertEquals(List.of("first CONNECTING",
                             "second CONNECTING",
                             "first CONNECTED",
                             "second CONNECTED",
                             "first DISCONNECTED",
                             "second DISCONNECTED"),
                     order);
        assertEquals(List.of("DISCONNECTED QUIT"), late.getEvents());
    }

    /**
     * A listener may connect again after a refusal; listeners are registered once and removed once.
     */
    @Test
    void testReconnectFromListener()
    {
        rig.getServer().setJoinable(false);
        final EventLog log = new EventLog();
        final NetworkClient client = rig.client(rig.clientConfig("Ann"));
        final ConnectionListener retry = new ConnectionListener()
        {
            @Override
            public void onRejected(RejectReason reason, String text)
            {
                assertEquals(RejectReason.NOT_JOINABLE, reason);
                rig.getServer().setJoinable(true);
                client.connect();
            }
        };
        client.addConnectionListener(log);
        client.addConnectionListener(retry);
        client.connect();
        rig.run(2 * SessionRig.JOIN_STEPS);

        assertEquals(List.of("CONNECTING", "DISCONNECTED NOT_JOINABLE", "CONNECTING", "CONNECTED"), log.getEvents());
        assertEquals(1, client.getPlayerId());
        assertThrows(IllegalStateException.class, client::connect);
        assertThrows(IllegalArgumentException.class, () -> client.addConnectionListener(log));
        assertThrows(IllegalArgumentException.class, () -> client.addConnectionListener(null));

        client.removeConnectionListener(log);
        client.removeConnectionListener(retry);

        assertThrows(IllegalArgumentException.class, () -> client.removeConnectionListener(log));
        rig.close(client);

        assertEquals(4, log.getEvents().size());
    }

    /**
     * A listener that throws stops the delivery: the exception reaches the caller and the next changes are delivered
     * again.
     */
    @Test
    void testListenerThrows()
    {
        final EventLog log = new EventLog();
        final NetworkClient client = rig.client(rig.clientConfig("Ann"));
        final ConnectionListener failing = new ConnectionListener()
        {
            @Override
            public void onConnecting()
            {
                throw new IllegalStateException("Failure");
            }
        };
        client.addConnectionListener(failing);
        client.addConnectionListener(log);

        assertThrows(IllegalStateException.class, client::connect);
        assertTrue(log.getEvents().isEmpty());
        assertEquals(ConnectionState.CONNECTING, client.getState());

        client.removeConnectionListener(failing);
        rig.run(SessionRig.JOIN_STEPS);

        assertEquals(List.of("CONNECTED"), log.getEvents());
    }

    /**
     * A host's server listens on UDP and on a loopback transport at once: each client is answered through its own
     * transport.
     */
    @Test
    void testHostOnUdpAndLoopback()
    {
        final Clock time = System::nanoTime;
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport loopback = network.open(UdpTransport.DEFAULT_PORT);
        final Transport udp = UdpTransport.open(NetAddress.parse(LOCAL_HOST, 0), UdpTransport.DEFAULT_MAX_PAYLOAD);
        try (NetworkServer server = new NetworkServer(SessionRig.serverConfig(), udp, time);
             NetworkClient local = new NetworkClient(new ClientConfig(loopback.getLocalAddress(),
                                                                      "Host",
                                                                      SessionRig.GAME,
                                                                      SessionRig.VERSION),
                                                     network.open(UdpTransport.EPHEMERAL_PORT),
                                                     time))
        {
            server.addTransport(loopback);
            local.connect();
            for (int i = 0; i < SessionRig.JOIN_STEPS; i++)
            {
                server.update();
                local.update();
            }

            assertEquals(ConnectionState.CONNECTED, local.getState());
            assertEquals(1, local.getPlayerId());

            try (NetworkClient remote = new NetworkClient(new ClientConfig(udp.getLocalAddress(),
                                                                           "Guest",
                                                                           SessionRig.GAME,
                                                                           SessionRig.VERSION),
                                                          UdpTransport.open(NetAddress.parse(LOCAL_HOST, 0),
                                                                            UdpTransport.DEFAULT_MAX_PAYLOAD),
                                                          time))
            {
                remote.connect();
                final long deadline = System.nanoTime() + TIMEOUT;
                while (server.getConnectionCount() < 2 && System.nanoTime() < deadline)
                {
                    server.update();
                    remote.update();
                    Thread.onSpinWait();
                }

                assertEquals(ConnectionState.CONNECTED, remote.getState());
                assertEquals(2, remote.getPlayerId());
                assertEquals(2, server.getConnectionCount());
                assertNotNull(server.getStats(2));
            }
        }
    }

    /**
     * The same address on two transports of a server is two peers: two loopback networks give their first clients the
     * same address.
     */
    @Test
    void testSameAddressOnTwoTransports()
    {
        final LoopbackNetwork other = new LoopbackNetwork();
        final Transport added = other.open(UdpTransport.DEFAULT_PORT);
        rig.getServer().addTransport(added);
        final NetworkClient first = rig.join("Ann", new EventLog());
        final NetworkClient second = rig.client(new ClientConfig(added.getLocalAddress(),
                                                                 "Bob",
                                                                 SessionRig.GAME,
                                                                 SessionRig.VERSION),
                                                other.open(UdpTransport.EPHEMERAL_PORT));
        second.connect();
        rig.run(SessionRig.JOIN_STEPS + 1);

        assertEquals(ConnectionState.CONNECTED, second.getState());
        assertEquals(2, second.getPlayerId());
        assertEquals(2, rig.getServer().getConnectionCount());

        rig.close(second);
        rig.step();

        assertEquals(1, rig.getServer().getConnectionCount());
        assertEquals(ConnectionState.CONNECTED, first.getState());
        assertEquals(1, first.getPlayerId());
    }

    /**
     * The constructors refuse missing arguments, and a transport added twice.
     */
    @Test
    void testArguments()
    {
        final Clock time = rig.getTime();
        final ServerConfig config = SessionRig.serverConfig();
        final ClientConfig client = rig.clientConfig("Ann");
        try (Transport transport = rig.open(UdpTransport.EPHEMERAL_PORT))
        {
            assertThrows(IllegalArgumentException.class, () -> new NetworkServer(null, transport, time));
            assertThrows(IllegalArgumentException.class, () -> new NetworkServer(config, null, time));
            assertThrows(IllegalArgumentException.class, () -> new NetworkServer(config, transport, null));
            assertThrows(IllegalArgumentException.class, () -> new NetworkClient(null, transport, time));
            assertThrows(IllegalArgumentException.class, () -> new NetworkClient(client, null, time));
            assertThrows(IllegalArgumentException.class, () -> new NetworkClient(client, transport, null));
            assertThrows(IllegalArgumentException.class, () -> new NetworkClient(client, transport, time, null));

            final NetworkServer server = rig.getServer();
            server.addTransport(transport);

            assertThrows(IllegalArgumentException.class, () -> server.addTransport(transport));
            assertThrows(IllegalArgumentException.class, () -> server.addTransport(null));
            assertThrows(IllegalArgumentException.class, () -> server.getDrops(null));
            assertEquals(config.getServerName(), server.getConfig().getServerName());
        }
        try (NetworkClient created = new NetworkClient(client, rig.open(UdpTransport.EPHEMERAL_PORT), time))
        {
            assertEquals(client, created.getConfig());
            assertEquals(ConnectionState.DISCONNECTED, created.getState());
            assertEquals("", created.getServerName());
            assertEquals(0, created.getStepRate());
            assertEquals(0, created.getSnapshotInterval());
        }
    }

    /**
     * A listener that records its name before each change.
     */
    private static class Named implements ConnectionListener
    {
        /** Name. */
        private final String name;
        /** Changes, shared. */
        private final List<String> order;

        /**
         * Creates a listener.
         *
         * @param name The name.
         * @param order The changes.
         */
        Named(String name, List<String> order)
        {
            this.name = name;
            this.order = order;
        }

        @Override
        public void onConnecting()
        {
            order.add(name + " CONNECTING");
        }

        @Override
        public void onConnected()
        {
            order.add(name + " CONNECTED");
        }

        @Override
        public void onDisconnected(DisconnectReason reason, String text)
        {
            order.add(name + " DISCONNECTED");
        }
    }
}
