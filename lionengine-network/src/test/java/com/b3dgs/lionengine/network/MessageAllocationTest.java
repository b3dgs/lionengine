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

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Test that the steady state of the unreliable game messages allocates nothing when their codec reuses its instance:
 * a server and two connected clients updated every step, each client sending a position every step, the server
 * relaying it to the other client from its listener and sending its own position to everyone, over a loopback network
 * and under simulated conditions (REQ-NET-011, REQ-NET-016, ADR-0109).
 *
 * <p>
 * Measured with the shared steady-state measure of the core test JAR ({@link AllocationMeasure}) over rounds of
 * {@value #STEPS} steps.
 * </p>
 */
final class MessageAllocationTest
{
    /** Steps per measure. */
    private static final int STEPS = 10_000;
    /** Bytes tolerated, for the counter itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Steps given to the clients to join, 10 s. */
    private static final int JOIN_STEPS = 600;
    /** Conditions of the conditioned measure. */
    private static final NetworkConditions CONDITIONS = new NetworkConditions(0.05, 0.01, 0.1, 0.05, 0.05, 9L);

    /** Rig of the measure. */
    private SessionRig rig;
    /** First client. */
    private NetworkClient ann;
    /** Second client. */
    private NetworkClient bob;
    /** Position sent by the first client. */
    private final TestMessages.Position annPosition = new TestMessages.Position(0, 0);
    /** Position sent by the second client. */
    private final TestMessages.Position bobPosition = new TestMessages.Position(0, 0);
    /** Position sent by the server. */
    private final TestMessages.Position serverPosition = new TestMessages.Position(0, 0);
    /** Positions received by the server. */
    private int serverReceived;
    /** Positions received by the clients. */
    private int clientsReceived;
    /** Step counter. */
    private int step;

    /**
     * Joins two clients to the server of a rig, the server relaying the positions of each client to the other.
     *
     * @param conditions The conditions, or {@code null}.
     */
    private void start(NetworkConditions conditions)
    {
        rig = new SessionRig(SessionRig.serverConfig().withMessageTypes(TestMessages.all()), conditions);
        final NetworkServer server = rig.getServer();
        server.addMessageListener(TestMessages.POSITION, (sender, position) ->
        {
            serverReceived++;
            server.sendToAllExcept(sender, TestMessages.POSITION, position);
        });
        ann = rig.client(rig.clientConfig("Ann").withMessageTypes(TestMessages.all()));
        bob = rig.client(rig.clientConfig("Bob").withMessageTypes(TestMessages.all()));
        ann.addMessageListener(TestMessages.POSITION, (sender, position) -> clientsReceived++);
        bob.addMessageListener(TestMessages.POSITION, (sender, position) -> clientsReceived++);
        ann.connect();
        bob.connect();
        rig.run(JOIN_STEPS);
    }

    /**
     * Runs one round of steps, sending the positions of each.
     */
    private void round()
    {
        for (int i = 0; i < STEPS; i++)
        {
            annPosition.set(step, 1);
            bobPosition.set(step, 2);
            serverPosition.set(step, 0);
            ann.send(TestMessages.POSITION, annPosition);
            bob.send(TestMessages.POSITION, bobPosition);
            rig.getServer().sendToAll(TestMessages.POSITION, serverPosition);
            step++;
            rig.step();
        }
    }

    /**
     * Measures a rig, then closes it.
     *
     * @param conditions The conditions, or {@code null}.
     */
    private void measure(NetworkConditions conditions)
    {
        start(conditions);
        try
        {
            final long allocated = AllocationMeasure.steadyState(this::round, ALLOCATION_TOLERANCE);

            assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
            assertEquals(2, rig.getServer().getConnectionCount());
            assertTrue(serverReceived > STEPS);
            assertTrue(clientsReceived > STEPS * 2);
        }
        finally
        {
            rig.close();
        }
    }

    /**
     * Over a loopback network, sending, relaying and receiving unreliable game messages allocates nothing.
     */
    @Test
    void testLoopback()
    {
        measure(null);
    }

    /**
     * Under loss, jitter, duplication and reordering, unreliable game messages allocate nothing, stale ones included.
     */
    @Test
    void testConditioned()
    {
        measure(CONDITIONS);
    }
}
