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

import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.Discovery;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.ServerInfo;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.platform.MulticastLock;

/**
 * Finds a host on the local network, joins it, then asks it again for its information (REQ-NET-013, ADR-0110).
 *
 * <p>
 * The host runs a {@link NetworkServer} on a "LAN" {@link LoopbackNetwork} at {@link UdpTransport#DEFAULT_PORT}, with
 * its own {@link NetworkClient} joining through a "local" loopback network
 * ({@link NetworkServer#addHostTransport(Transport)}), and holds the multicast lock of its platform while the server
 * runs. A guest's {@link Discovery} searches for {@value Discovery#DEFAULT_DURATION} s by broadcast at the game port,
 * keeps the first server that it can join ({@link ServerInfo#isCompatible(ClientConfig)}, joinable, not full), joins
 * its address, then queries that address to read the new number of players. Each step of {@value #STEPS_PER_SECOND}
 * per second updates every session once, and the time is a {@link NetworkTime} the run advances itself.
 * </p>
 *
 * <p>
 * Over a real network the server uses {@code UdpTransport.open(UdpTransport.DEFAULT_PORT)}, the discovery
 * {@code UdpTransport.openBroadcast()}, the guest {@code UdpTransport.open(UdpTransport.EPHEMERAL_PORT)}, and every
 * session reads {@code System::nanoTime}. The lock comes from {@code platform.getCapability(MulticastLock.class)}:
 * {@code null} on the desktop, which needs none; on Android the hosting device receives the broadcasts only while it
 * holds it.
 * </p>
 *
 * @since 11.0.0
 */
public final class DiscoveryExample
{
    /** Steps per second of the run. */
    public static final int STEPS_PER_SECOND = 60;
    /** Game id of the example. */
    public static final String GAME = JoinConfigs.GAME;

    /** Nanoseconds per second. */
    private static final double NANOS_PER_SECOND = 1e9;
    /** Duration of one step, in nanoseconds. */
    private static final long STEP_NANOS = Math.round(NANOS_PER_SECOND / STEPS_PER_SECOND);
    /** Steps waited for the guest to join: 1 s. */
    private static final int WAIT_STEPS = 60;
    /** Name of the guest. */
    private static final String GUEST = "Guest";

    /**
     * Runs the example.
     *
     * @param lock The multicast lock of the host's platform, or {@code null} if its platform needs none.
     * @return The outcome.
     */
    public static DiscoveryResult run(MulticastLock lock)
    {
        final long[] now = new long[1];
        final NetworkTime time = () -> now[0];
        final LoopbackNetwork lan = new LoopbackNetwork();
        final LoopbackNetwork local = new LoopbackNetwork();
        final Transport hostLocal = local.open(UdpTransport.DEFAULT_PORT);
        final DiscoveryResult hosted;
        final boolean held;
        if (lock != null)
        {
            lock.acquire();
        }
        try (NetworkServer server = new NetworkServer(JoinConfigs.server(), lan.open(UdpTransport.DEFAULT_PORT), time);
             NetworkClient host = new NetworkClient(JoinConfigs.client(hostLocal.getLocalAddress(), "Host"),
                                                    local.open(UdpTransport.EPHEMERAL_PORT),
                                                    time);
             Discovery discovery = new Discovery(lan.open(UdpTransport.EPHEMERAL_PORT), time))
        {
            server.addHostTransport(hostLocal);
            host.connect();
            discovery.start();
            discovery.broadcast(UdpTransport.DEFAULT_PORT);
            search(now, discovery, server, host);
            final ServerInfo found = choose(discovery.getServers(), GUEST);
            hosted = join(now, lan, found, discovery, server, host);
            held = lock != null && lock.isHeld();
        }
        finally
        {
            if (lock != null)
            {
                lock.release();
            }
        }
        return new DiscoveryResult(hosted.found(),
                                   hosted.host(),
                                   hosted.guestId(),
                                   hosted.ping(),
                                   held,
                                   lock != null && !lock.isHeld());
    }

    /**
     * Joins the server found, then queries its address.
     *
     * @param now The time holder, in nanoseconds.
     * @param lan The LAN.
     * @param found The server found.
     * @param discovery The discovery.
     * @param server The server.
     * @param host The host's own client.
     * @return What the guest got: the servers found, the server, its id and the server queried after joining; the
     *         lock flags are left to the caller.
     */
    private static DiscoveryResult join(long[] now,
                                        LoopbackNetwork lan,
                                        ServerInfo found,
                                        Discovery discovery,
                                        NetworkServer server,
                                        NetworkClient host)
    {
        final int count = discovery.getServers().size();
        final NetworkTime time = () -> now[0];
        try (NetworkClient guest = new NetworkClient(JoinConfigs.client(found.getAddress(), GUEST),
                                                     lan.open(UdpTransport.EPHEMERAL_PORT),
                                                     time))
        {
            guest.connect();
            steps(now, WAIT_STEPS, server, host, guest);
            discovery.start();
            discovery.query(found.getAddress());
            search(now, discovery, server, host, guest);
            return new DiscoveryResult(count, found, guest.getPlayerId(), discovery.getServers().get(0), false, false);
        }
    }

    /**
     * Chooses the first server a player can join: compatible with the configuration that would join it, joinable and
     * not full.
     *
     * @param servers The servers found.
     * @param name The name of the player.
     * @return The server, {@code null} if none.
     */
    private static ServerInfo choose(List<ServerInfo> servers, String name)
    {
        ServerInfo chosen = null;
        for (int i = 0; chosen == null && i < servers.size(); i++)
        {
            final ServerInfo info = servers.get(i);
            final ClientConfig config = JoinConfigs.client(info.getAddress(), name);
            if (info.isCompatible(config) && info.isJoinable() && info.getPlayerCount() < info.getMaxPlayers())
            {
                chosen = info;
            }
        }
        return chosen;
    }

    /**
     * Runs steps until the search of a discovery ends.
     *
     * @param now The time holder, in nanoseconds.
     * @param discovery The discovery, searching.
     * @param server The server.
     * @param clients The clients.
     */
    private static void search(long[] now, Discovery discovery, NetworkServer server, NetworkClient... clients)
    {
        while (discovery.isSearching())
        {
            steps(now, 1, server, clients);
            discovery.update();
        }
    }

    /**
     * Runs steps: advances the time, then updates the server and the clients.
     *
     * @param now The time holder, in nanoseconds.
     * @param count The number of steps.
     * @param server The server.
     * @param clients The clients.
     */
    private static void steps(long[] now, int count, NetworkServer server, NetworkClient... clients)
    {
        for (int step = 0; step < count; step++)
        {
            now[0] += STEP_NANOS;
            server.update();
            for (final NetworkClient client : clients)
            {
                client.update();
            }
        }
    }

    /**
     * Private constructor.
     */
    private DiscoveryExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example on a platform that needs no multicast lock, as the desktop, and logs its outcome.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);

        final DiscoveryResult result = run(null);
        log.log(LogLevel.INFO, "Servers found:", result.found());
        log.log(LogLevel.INFO, "Found: " + result.host());
        log.log(LogLevel.INFO, "Guest player id:", result.guestId());
        log.log(LogLevel.INFO, "Queried after the join: " + result.ping());
    }
}
