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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Test a server and three clients over loopback transports receiving under simulated conditions (latency 0.1 s, jitter
 * 0.02 s, loss 0.1, duplication 0.05, reordering 0.05, fixed seeds) on a controllable time: every client joins despite
 * lost requests and answers, the connections stay alive on keepalives, the statistics match the conditions, and a
 * leave, a timeout and a shutdown are detected (REQ-NET-005, REQ-NET-006, REQ-NET-012, ADR-0039, ADR-0103).
 */
final class SessionConditionsTest
{
    /** Conditions of the integration tests of the feature page. */
    private static final NetworkConditions CONDITIONS = new NetworkConditions(0.1, 0.02, 0.1, 0.05, 0.05, 1_000L);
    /** Steps of one second at 60 Hz. */
    private static final int SECOND = 60;
    /** Bytes of a keepalive: a header alone. */
    private static final double KEEPALIVE_BYTES = PacketHeader.SIZE;
    /** Keepalives per second. */
    private static final double KEEPALIVES_PER_SECOND = 10.0;

    /**
     * Three clients join, stay connected for 30 s with statistics matching the conditions, then a leave, a silent
     * client and a shutdown end their connections.
     */
    @Test
    void testThreeClients()
    {
        try (SessionRig rig = new SessionRig(SessionRig.serverConfig(), CONDITIONS))
        {
            final List<EventLog> logs = new ArrayList<>();
            final List<NetworkClient> clients = new ArrayList<>();
            for (final String name : List.of("Ann", "Bob", "Cid"))
            {
                final EventLog log = new EventLog();
                final NetworkClient client = rig.client(rig.clientConfig(name));
                client.addConnectionListener(log);
                client.connect();
                logs.add(log);
                clients.add(client);
            }
            rig.run(SECOND * 30);

            for (int i = 0; i < clients.size(); i++)
            {
                final NetworkClient client = clients.get(i);
                assertEquals(List.of("CONNECTING", "CONNECTED"), logs.get(i).getEvents());
                assertConditions(client.getStats());
                assertConditions(rig.getServer().getStats(client.getPlayerId()));
            }
            assertEquals(3, rig.getServer().getConnectionCount());

            rig.close(clients.get(0));
            rig.run(SECOND);

            assertEquals(2, rig.getServer().getConnectionCount());

            rig.freeze(clients.get(1));
            rig.run(SECOND * 11);

            assertEquals(1, rig.getServer().getConnectionCount());

            rig.getServer().close();
            rig.setServerRunning(false);
            rig.run(SECOND);

            assertEquals("DISCONNECTED SERVER_SHUTDOWN", logs.get(2).last());
        }
    }

    /**
     * Asserts measurements consistent with the conditions: a round trip of twice the latency plus the wait of the peer
     * before its acknowledgement, the loss of the conditions, and the bytes of the keepalives.
     *
     * @param stats The measurements.
     */
    private static void assertConditions(ConnectionStats stats)
    {
        final double roundTrip = stats.getRoundTrip();
        final double loss = stats.getPacketLoss();
        final double sent = stats.getSentBytesPerSecond();
        final double received = stats.getReceivedBytesPerSecond();
        assertTrue(roundTrip > 0.18 && roundTrip < 0.35, () -> "Round trip " + roundTrip);
        assertTrue(loss > 0.0 && loss < 0.3, () -> "Loss " + loss);
        assertEquals(KEEPALIVE_BYTES * KEEPALIVES_PER_SECOND, sent, KEEPALIVE_BYTES * 2.0, () -> "Sent " + sent);
        assertTrue(received > KEEPALIVE_BYTES * 4.0 && received < KEEPALIVE_BYTES * 25.0,
                   () -> "Received " + received);
    }
}
