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
package com.b3dgs.lionengine.multiplayer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.ControllableNetworkTime;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.FakeMulticastLock;
import com.b3dgs.lionengine.platform.MulticastLock;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Test the host: the server and the host player's ordinary client in one process, a remote player over the "LAN",
 * the levels and their epochs, and the multicast lock held while it serves (REQ-MP-014, REQ-MP-015, ADR-0038 section
 * 14, ADR-0117, ADR-0130).
 */
final class HostTest
{
    /** Steps to join and settle. */
    private static final int SETTLE = 120;

    /** The time of every session. */
    private final ControllableNetworkTime time = new ControllableNetworkTime();
    /** The "LAN" of the other players. */
    private final LoopbackNetwork lan = new LoopbackNetwork();
    /** The address of the host's server on the "LAN". */
    private NetAddress lanAddress;

    /**
     * Creates a headless platform.
     *
     * @param lock The multicast lock it provides, {@code null} for none.
     * @return The platform.
     */
    private static HeadlessPlatform platform(MulticastLock lock)
    {
        final HeadlessPlatform platform = new HeadlessPlatform(320,
                                                               240,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.FIT,
                                                                                  Collections.emptyList()),
                                                               new Log().getSink());
        if (lock != null)
        {
            platform.setCapability(MulticastLock.class, lock);
        }
        return platform;
    }

    /**
     * Creates a host on the "LAN".
     *
     * @param lock The multicast lock of its platform, {@code null} for none.
     * @return The host.
     */
    private Host host(MulticastLock lock)
    {
        final Transport transport = lan.open(UdpTransport.DEFAULT_PORT);
        lanAddress = transport.getLocalAddress();
        return new Host(StandardLevel.serverConfig(),
                        "Host",
                        transport,
                        time,
                        platform(lock));
    }

    /**
     * Attaches a level to a host.
     *
     * @param host The host.
     * @return The server level and the host's client level.
     */
    private static StandardLevel[] attach(Host host)
    {
        final StandardLevel server = new StandardLevel();
        final StandardLevel own = new StandardLevel();
        host.attach(server.world, server.schema, own.world, own.schema);
        server.bind(host.getServerWorld());
        own.bind(host.getClientWorld());
        return new StandardLevel[]
        {
            server, own
        };
    }

    /**
     * Runs steps of the host and a remote player.
     *
     * @param host The host.
     * @param guest The remote player's level, {@code null} for none.
     * @param steps The steps.
     */
    private void steps(Host host, StandardLevel guest, int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            time.advance(StandardLevel.STEP_NANOS);
            host.update(StandardLevel.STEP);
            if (guest != null)
            {
                guest.client.update(StandardLevel.STEP);
            }
        }
    }

    /**
     * The host holds the multicast lock of its platform from its creation to its close; a platform without the
     * capability needs nothing.
     */
    @Test
    void testMulticastLock()
    {
        final FakeMulticastLock lock = new FakeMulticastLock();
        final Host host = host(lock);
        assertTrue(lock.isHeld());
        steps(host, null, 10);
        assertTrue(lock.isHeld());
        host.close();
        assertFalse(lock.isHeld());
        host.close();
        assertFalse(lock.isHeld());

        try (Host without = new Host(StandardLevel.serverConfig(),
                                     "Host",
                                     lan.open(UdpTransport.DEFAULT_PORT),
                                     time,
                                     platform(null)))
        {
            assertEquals(ConnectionState.CONNECTED, without.getClient().getState());
        }
    }

    /**
     * The host player is the first player, an ordinary client accepted at once through the host transport, with the
     * host flag.
     */
    @Test
    void testHostPlayer()
    {
        try (Host host = host(null))
        {
            assertEquals(ConnectionState.CONNECTED, host.getClient().getState());
            assertEquals(1, host.getServer().getPlayers().size());
            assertTrue(host.getServer().getPlayers().find(host.getPlayerId()).isHost());
            assertFalse(host.isAttached());
            assertThrows(IllegalStateException.class, host::getServerWorld);
            assertThrows(IllegalStateException.class, host::getClientWorld);
            steps(host, null, 10);
            assertEquals(ConnectionState.CONNECTED, host.getClient().getState());
        }
    }

    /**
     * Two players, the host and a remote one: each sees both runners, its own predicted (no proxy), the other's a
     * proxy; at rest every client world holds the server positions exactly. Levels are numbered by epoch.
     */
    @Test
    void testTwoPlayers()
    {
        try (Host host = host(null))
        {
            final StandardLevel[] level = attach(host);
            final StandardLevel server = level[0];
            final StandardLevel own = level[1];
            assertEquals(ServerWorld.FIRST_EPOCH, host.getServerWorld().getEpoch());
            assertEquals(ServerWorld.FIRST_EPOCH, host.getClientWorld().getEpoch());

            final StandardLevel guest = new StandardLevel();
            final ClientConfig config = StandardLevel.clientConfig(lanAddress, "Guest");
            try (NetworkClient remote = new NetworkClient(config, lan.open(UdpTransport.EPHEMERAL_PORT), time))
            {
                guest.bind(new ClientWorld(guest.world, remote, guest.schema, host.getServerWorld().getEpoch()));
                remote.connect();
                steps(host, guest, SETTLE);
                assertEquals(ConnectionState.CONNECTED, remote.getState());
                assertNotEquals(host.getPlayerId(), remote.getPlayerId());

                final long hostRunner = server.create(StandardLevel.RUNNER, host.getPlayerId(), 0.0, 2.0);
                final long guestRunner = server.create(StandardLevel.RUNNER, remote.getPlayerId(), 3.0, -1.0);
                steps(host, guest, SETTLE);
                assertTrue(own.client.getProxies().has(own.client.findObject(2)));
                assertFalse(own.client.getProxies().has(own.client.findObject(1)));
                assertTrue(guest.client.getProxies().has(guest.client.findObject(1)));
                assertFalse(guest.client.getProxies().has(guest.client.findObject(2)));

                server.moves.get(hostRunner).setVelocity(0.0, 0.0);
                server.moves.get(guestRunner).setVelocity(0.0, 0.0);
                steps(host, guest, SETTLE);
                for (final StandardLevel client : new StandardLevel[]
                {
                    own, guest
                })
                {
                    assertEquals(server.serverX(hostRunner), client.clientX(1));
                    assertEquals(server.serverX(guestRunner), client.clientX(2));
                }
                assertTrue(server.serverX(hostRunner) > 1.0);
                assertTrue(server.serverX(guestRunner) < 2.0);
            }
        }
    }

    /**
     * A level change: the next level has the next epoch, the previous worlds are closed; a detached host updates its
     * sessions alone; a closed host refuses updates and levels.
     */
    @Test
    void testLevels()
    {
        final Host host = host(null);
        final StandardLevel[] first = attach(host);
        first[0].create(StandardLevel.ROCK, 0, 4.0, 0.0);
        steps(host, null, SETTLE);
        assertEquals(4.0, first[1].clientX(1));
        final ServerWorld previous = host.getServerWorld();

        final StandardLevel[] second = attach(host);
        assertEquals(ServerWorld.FIRST_EPOCH + 1, host.getServerWorld().getEpoch());
        assertEquals(ServerWorld.FIRST_EPOCH + 1, host.getClientWorld().getEpoch());
        assertThrows(IllegalStateException.class, () -> previous.update(StandardLevel.STEP));
        second[0].create(StandardLevel.ROCK, 0, -2.0, 0.0);
        steps(host, null, SETTLE);
        assertEquals(-2.0, second[1].clientX(1));

        host.detach();
        host.detach();
        assertFalse(host.isAttached());
        steps(host, null, 10);
        assertEquals(ConnectionState.CONNECTED, host.getClient().getState());

        host.close();
        assertThrows(IllegalStateException.class, () -> host.update(StandardLevel.STEP));
        final World world = new World();
        final ReplicationSchema schema = StandardLevel.schema();
        assertThrows(IllegalStateException.class, () -> host.attach(world, schema, world, schema));
    }

    /**
     * The host player is in the player list of both sessions once the host is created, with a name that is trimmed; its
     * client has the game of the server.
     */
    @Test
    void testHostName()
    {
        final ServerConfig config = StandardLevel.serverConfig();
        try (Host host = new Host(config, " Ann ", lan.open(UdpTransport.DEFAULT_PORT), time, platform(null)))
        {
            assertEquals("Ann", host.getServer().getPlayers().find(host.getPlayerId()).getName());
            assertEquals("Ann", host.getClient().getPlayers().find(host.getPlayerId()).getName());
            assertEquals(config.getContentHash(), host.getClient().getConfig().getContentHash());
        }
    }

    /**
     * The arguments: a missing one is refused; a name the server refuses, or that UTF-8 cannot carry, fails the host
     * and closes its sessions.
     */
    @Test
    void testArguments()
    {
        final HeadlessPlatform platform = platform(null);
        final Transport transport = lan.open(UdpTransport.DEFAULT_PORT);
        final ServerConfig config = StandardLevel.serverConfig();
        assertThrows(IllegalArgumentException.class, () -> new Host(null, "Host", transport, time, platform));
        assertThrows(IllegalArgumentException.class, () -> new Host(config, null, transport, time, platform));
        assertThrows(IllegalArgumentException.class, () -> new Host(config, "Host", null, time, platform));
        assertThrows(IllegalArgumentException.class, () -> new Host(config, "Host", transport, null, platform));
        assertThrows(IllegalArgumentException.class, () -> new Host(config, "Host", transport, time, null));

        final FakeMulticastLock lock = new FakeMulticastLock();
        final HeadlessPlatform locked = platform(lock);
        assertThrows(IllegalStateException.class, () -> new Host(config, " ", transport, time, locked));
        assertFalse(lock.isHeld());
        assertEquals(0, lock.getAcquisitions());

        // The sessions of the refused host closed the transport: its port is free again
        final Transport again = lan.open(UdpTransport.DEFAULT_PORT);
        final String surrogate = "Host" + (char) 0xD800;
        assertThrows(IllegalArgumentException.class, () -> new Host(config, surrogate, again, time, locked));
        lan.open(UdpTransport.DEFAULT_PORT).close();
    }
}
