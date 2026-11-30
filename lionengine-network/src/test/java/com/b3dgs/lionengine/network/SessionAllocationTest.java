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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.sun.management.ThreadMXBean;

/**
 * Test that the steady state of the sessions allocates nothing: a server and two connected clients updated every
 * step, exchanging keepalives, acknowledgements and the round trips of the players broadcast once per second, over a
 * loopback network and under simulated conditions (REQ-NET-007, REQ-NET-012, REQ-NET-016, ADR-0103, ADR-0108).
 *
 * <p>
 * Measured with the per-thread allocation counter of the desktop JDK over {@value #STEPS} steps after a warm-up, like
 * the other allocation tests of the module.
 * </p>
 */
final class SessionAllocationTest
{
    /** Steps per measure. */
    private static final int STEPS = 10_000;
    /** Rounds of warm-up at most. */
    private static final int WARM_UP_ROUNDS = 20;
    /** Measures kept at most. */
    private static final int MEASURES = 3;
    /** Bytes tolerated, for the counter itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Steps given to the clients to join, 10 s. */
    private static final int JOIN_STEPS = 600;
    /** Conditions of the conditioned measure. */
    private static final NetworkConditions CONDITIONS = new NetworkConditions(0.05, 0.01, 0.1, 0.05, 0.05, 7L);

    /**
     * Measures the allocation of the steady state of a rig.
     *
     * @param rig The rig, with two connected clients.
     * @return The bytes allocated by the smallest measure.
     */
    private static long measureSteadyState(SessionRig rig)
    {
        final ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        int round = 0;
        long warmUp;
        do
        {
            warmUp = measure(bean, rig);
            round++;
        }
        while (warmUp > 0L && round < WARM_UP_ROUNDS);
        long allocated = measure(bean, rig);
        for (int i = 1; i < MEASURES && allocated >= ALLOCATION_TOLERANCE; i++)
        {
            allocated = Math.min(allocated, measure(bean, rig));
        }
        return allocated;
    }

    /**
     * Measures one round of steps.
     *
     * @param bean The allocation counter.
     * @param rig The rig.
     * @return The bytes allocated.
     */
    private static long measure(ThreadMXBean bean, SessionRig rig)
    {
        final long before = bean.getCurrentThreadAllocatedBytes();
        rig.run(STEPS);
        return bean.getCurrentThreadAllocatedBytes() - before;
    }

    /**
     * Joins two clients.
     *
     * @param rig The rig.
     * @return The clients.
     */
    private static List<NetworkClient> join(SessionRig rig)
    {
        final List<NetworkClient> clients = new ArrayList<>();
        for (final String name : new String[]
        {
            "Ann", "Bob"
        })
        {
            final NetworkClient client = rig.client(rig.clientConfig(name));
            client.connect();
            clients.add(client);
        }
        rig.run(JOIN_STEPS);
        return clients;
    }

    /**
     * Checks that the clients hold both players with the round trips broadcast by the server, which the measure
     * included.
     *
     * @param clients The clients.
     */
    private static void assertRoundTrips(List<NetworkClient> clients)
    {
        for (final NetworkClient client : clients)
        {
            assertEquals(2, client.getPlayers().size());
            for (int i = 0; i < client.getPlayers().size(); i++)
            {
                final double roundTrip = client.getPlayers().get(i).getRoundTrip();
                assertTrue(roundTrip > 0.0, () -> "Round trip " + roundTrip);
            }
        }
    }

    /**
     * Over a loopback network, the steady state allocates nothing.
     */
    @Test
    void testLoopback()
    {
        try (SessionRig rig = new SessionRig())
        {
            final List<NetworkClient> clients = join(rig);
            final long allocated = measureSteadyState(rig);

            assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
            assertEquals(2, rig.getServer().getConnectionCount());
            assertRoundTrips(clients);
        }
    }

    /**
     * Under loss, jitter, duplication and reordering, the steady state allocates nothing, the dropped duplicates
     * included.
     */
    @Test
    void testConditioned()
    {
        try (SessionRig rig = new SessionRig(SessionRig.serverConfig(), CONDITIONS))
        {
            final List<NetworkClient> clients = join(rig);
            final long allocated = measureSteadyState(rig);

            assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
            assertEquals(2, rig.getServer().getConnectionCount());
            assertRoundTrips(clients);
            assertTrue(rig.getServer().getStats(1).getDrops(DropCause.DUPLICATE) > 0);
        }
    }
}
