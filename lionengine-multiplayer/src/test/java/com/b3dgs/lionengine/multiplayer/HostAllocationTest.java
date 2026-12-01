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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.network.ConditionedTransport;
import com.b3dgs.lionengine.network.ControllableNetworkTime;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.traits.Movable;

/**
 * Test that the steady state of a host allocates nothing: the server world and the host's client world, a remote
 * player under simulated latency and loss, and a client world of another epoch dropping every snapshot, the objects
 * replicated with the standard codecs, a predicted runner per player (REQ-MP-013, REQ-MP-014, REQ-MP-015, ADR-0130).
 *
 * <p>
 * Measured with the shared steady-state measure of the core test JAR ({@link AllocationMeasure}).
 * </p>
 */
final class HostAllocationTest
{
    /** Steps per measured round. */
    private static final int STEPS = 1200;
    /** Bytes tolerated, for the counter itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Rocks moving back and forth. */
    private static final int ROCKS = 16;
    /** Steps between two turns of the rocks. */
    private static final int TURN = 90;
    /** Latency, jitter and loss of the remote players. */
    private static final NetworkConditions LAN = new NetworkConditions(0.05, 0.01, 0.05, 0.0, 0.0, 23L);

    /** The time of every session. */
    private final ControllableNetworkTime time = new ControllableNetworkTime();
    /** The server level. */
    private StandardLevel server;
    /** The remote player's level. */
    private StandardLevel guest;
    /** The level of a player still in another epoch. */
    private StandardLevel stale;
    /** The host. */
    private Host host;
    /** The step count. */
    private int step;
    /** The rocks, empty until created. */
    private long[] rocks = new long[0];

    /**
     * Runs one step of every side, the rocks turning back every {@value #TURN} steps.
     */
    private void step()
    {
        step++;
        if (step % TURN == 0)
        {
            for (final long rock : rocks)
            {
                final Movable move = server.moves.get(rock);
                move.setVelocity(-move.getVelocityX(), move.getVelocityY());
            }
        }
        time.advance(StandardLevel.STEP_NANOS);
        host.update(StandardLevel.STEP);
        guest.client.update(StandardLevel.STEP);
        stale.client.update(StandardLevel.STEP);
    }

    /**
     * Runs a measured round.
     */
    private void round()
    {
        for (int i = 0; i < STEPS; i++)
        {
            step();
        }
    }

    /**
     * The host, a remote player and a player of another epoch: no allocation in steady state.
     */
    @Test
    void testHost()
    {
        final LoopbackNetwork lan = new LoopbackNetwork();
        final Transport transport = new ConditionedTransport(lan.open(UdpTransport.DEFAULT_PORT), LAN, time);
        final HeadlessPlatform platform = new HeadlessPlatform(320,
                                                               240,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.FIT,
                                                                                  Collections.emptyList()),
                                                               new Log().getSink());
        host = new Host(StandardLevel.serverConfig(),
                        StandardLevel.clientConfig(Host.LOOPBACK_ADDRESS, "Host"),
                        transport,
                        time,
                        platform);
        server = new StandardLevel();
        final StandardLevel own = new StandardLevel();
        host.attach(server.world, server.schema, own.world, own.schema);
        server.bind(host.getServerWorld());
        own.bind(host.getClientWorld());

        guest = new StandardLevel();
        stale = new StandardLevel();
        try (NetworkClient remote = client(lan, transport, "Guest", 1L);
             NetworkClient late = client(lan, transport, "Late", 2L))
        {
            guest.bind(new ClientWorld(guest.world, remote, guest.schema, host.getServerWorld().getEpoch()));
            stale.bind(new ClientWorld(stale.world, late, stale.schema, host.getServerWorld().getEpoch() + 1));
            remote.connect();
            late.connect();
            for (int i = 0; i < 120; i++)
            {
                step();
            }
            final long[] created = new long[ROCKS];
            for (int i = 0; i < ROCKS; i++)
            {
                created[i] = server.create(StandardLevel.ROCK, 0, i, 0.5 + i * 0.125);
            }
            rocks = created;
            server.create(StandardLevel.RUNNER, host.getPlayerId(), -1.0, 1.0);
            server.create(StandardLevel.RUNNER, remote.getPlayerId(), -2.0, -1.0);
            for (int i = 0; i < 600; i++)
            {
                step();
            }

            final int foreign = stale.client.getForeignSnapshots();
            final int applied = guest.client.getSnapshotTick();
            final long allocated = AllocationMeasure.steadyState(this::round, ALLOCATION_TOLERANCE);

            assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
            assertTrue(guest.client.getSnapshotTick() > applied + STEPS / 2);
            assertTrue(stale.client.getForeignSnapshots() > foreign + STEPS / 6);
            assertEquals(ClientWorld.NO_SNAPSHOT, stale.client.getSnapshotTick());
            assertEquals(0, host.getServerWorld().getOversizedSnapshots());
        }
        finally
        {
            host.close();
        }
    }

    /**
     * Creates a remote client under the conditions of the "LAN".
     *
     * @param lan The "LAN".
     * @param server The server transport.
     * @param name The player name.
     * @param seed The offset of the seed of its conditions.
     * @return The client.
     */
    private NetworkClient client(LoopbackNetwork lan, Transport server, String name, long seed)
    {
        final NetworkConditions own = new NetworkConditions(LAN.latency(),
                                                            LAN.jitter(),
                                                            LAN.loss(),
                                                            LAN.duplication(),
                                                            LAN.reordering(),
                                                            LAN.seed() + seed);
        return new NetworkClient(StandardLevel.clientConfig(server.getLocalAddress(), name),
                                 new ConditionedTransport(lan.open(UdpTransport.EPHEMERAL_PORT), own, time),
                                 time);
    }
}
