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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Clock;

/**
 * Test {@link Discovery} over UDP: servers queried on the local address {@code 127.0.0.1}, the transport allowed to
 * broadcast and the option off for the others, and, as a platform test (it needs a network interface whose system loops
 * back the broadcasts it sends), a real broadcast to {@code 255.255.255.255} (REQ-NET-013, ADR-0110).
 */
final class DiscoveryUdpTest
{
    /** Longest wait for the answers, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(5L);
    /** Pause between two updates, in nanoseconds. */
    private static final long PAUSE = TimeUnit.MILLISECONDS.toNanos(1L);
    /** Local IPv4 loopback address. */
    private static final String LOOPBACK = "127.0.0.1";

    /** Time source. */
    private final Clock time = System::nanoTime;
    /** Servers. */
    private final List<NetworkServer> servers = new ArrayList<>();

    /**
     * Closes the servers.
     */
    @AfterEach
    void after()
    {
        for (final NetworkServer server : servers)
        {
            server.close();
        }
    }

    /**
     * Creates a server.
     *
     * @param name The server name.
     * @param transport The transport.
     * @return The server.
     */
    private NetworkServer server(String name, Transport transport)
    {
        final NetworkServer server = new NetworkServer(new ServerConfig(name, SessionRig.GAME, 1), transport, time);
        servers.add(server);
        return server;
    }

    /**
     * Updates the servers and the discovery until it found a number of servers or the timeout elapsed.
     *
     * @param discovery The discovery, searching.
     * @param count The number of servers.
     */
    private void search(Discovery discovery, int count)
    {
        final long start = System.nanoTime();
        while (discovery.getServers().size() < count && System.nanoTime() - start < TIMEOUT)
        {
            for (final NetworkServer server : servers)
            {
                server.update();
            }
            discovery.update();
            LockSupport.parkNanos(PAUSE);
        }
    }

    /**
     * Two servers on {@code 127.0.0.1} are found by their addresses in one search, with a round trip.
     */
    @Test
    void testQueries()
    {
        final Transport first = UdpTransport.open(NetAddress.parse(LOOPBACK, 0), UdpTransport.DEFAULT_MAX_PAYLOAD);
        final Transport second = UdpTransport.open(NetAddress.parse(LOOPBACK, 0), UdpTransport.DEFAULT_MAX_PAYLOAD);
        server("First", first);
        server("Second", second);
        try (Discovery discovery = new Discovery(UdpTransport.open(NetAddress.parse(LOOPBACK, 0),
                                                                   UdpTransport.DEFAULT_MAX_PAYLOAD),
                                                 time))
        {
            discovery.start(Discovery.HIGHEST_DURATION);
            discovery.query(first.getLocalAddress());
            discovery.query(second.getLocalAddress());
            search(discovery, 2);

            assertEquals(2, discovery.getServers().size());
            for (final ServerInfo info : discovery.getServers())
            {
                assertTrue(info.getAddress().equals(first.getLocalAddress())
                           || info.getAddress().equals(second.getLocalAddress()),
                           info::toString);
                assertTrue(info.getRoundTrip() >= 0.0, info::toString);
            }
        }
    }

    /**
     * The broadcast transport is bound to an ephemeral port of the wildcard address ({@code 0.0.0.0}, or {@code ::} with
     * a dual-stack socket) with {@code SO_BROADCAST} on; a transport opened otherwise has it off (whether the system
     * then refuses a broadcast depends on the system: Linux and macOS do, Windows did not from a dual-stack socket).
     */
    @Test
    void testBroadcastTransport()
    {
        try (UdpTransport broadcast = UdpTransport.openBroadcast();
             UdpTransport plain = UdpTransport.open(UdpTransport.EPHEMERAL_PORT))
        {
            assertTrue(broadcast.getLocalAddress().getSocketAddress().getAddress().isAnyLocalAddress(),
                       broadcast.getLocalAddress()::toString);
            assertNotEquals(0, broadcast.getLocalAddress().getPort());
            assertEquals(UdpTransport.DEFAULT_MAX_PAYLOAD, broadcast.getMaxPayload());
            assertTrue(broadcast.isBroadcast());
            assertFalse(plain.isBroadcast());
        }
    }

    /**
     * A broadcast to {@code 255.255.255.255} finds a server bound to the wildcard address of this machine, which
     * receives the copy of the broadcast that the system delivers locally.
     */
    @Test
    @Tag("platform")
    void testBroadcast()
    {
        final Transport transport = UdpTransport.open(UdpTransport.EPHEMERAL_PORT);
        server("Local", transport);
        final UdpTransport broadcast = UdpTransport.openBroadcast();
        try (Discovery discovery = new Discovery(broadcast, time))
        {
            discovery.start(Discovery.HIGHEST_DURATION);
            discovery.broadcast(transport.getLocalAddress().getPort());
            search(discovery, 1);

            assertEquals(0, broadcast.getSendFailures());
            assertEquals(1, discovery.getServers().size());
            assertEquals("Local", discovery.getServers().get(0).getServerName());
            assertEquals(transport.getLocalAddress().getPort(), discovery.getServers().get(0).getAddress().getPort());
        }
    }
}
