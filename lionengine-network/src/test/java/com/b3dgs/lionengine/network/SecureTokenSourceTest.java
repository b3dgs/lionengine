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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

/**
 * Test {@link SecureTokenSource} and the public constructors of the sessions that use it: distinct random values, two
 * sources independent, a join with real tokens (REQ-NET-014, ADR-0039 section 12, ADR-0103).
 */
final class SecureTokenSourceTest
{
    /** Values drawn. */
    private static final int VALUES = 10_000;

    /**
     * The values are distinct; two sources give different values.
     */
    @Test
    void testDistinct()
    {
        final SecureTokenSource source = new SecureTokenSource();
        final Set<Long> values = new HashSet<>();
        for (int i = 0; i < VALUES; i++)
        {
            values.add(Long.valueOf(source.nextLong()));
        }

        assertEquals(VALUES, values.size());
        assertNotEquals(new SecureTokenSource().nextLong(), new SecureTokenSource().nextLong());
    }

    /**
     * A client created with the public constructor joins a server created with the public constructor: both draw from
     * {@link java.security.SecureRandom}.
     */
    @Test
    void testPublicConstructors()
    {
        final ControllableNetworkTime time = new ControllableNetworkTime();
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport transport = network.open(UdpTransport.DEFAULT_PORT);
        final NetAddress address = transport.getLocalAddress();
        try (NetworkServer server = new NetworkServer(SessionRig.serverConfig(), transport, time);
             NetworkClient client = new NetworkClient(new ClientConfig(address,
                                                                       "Ann",
                                                                       SessionRig.GAME,
                                                                       SessionRig.VERSION),
                                                      network.open(UdpTransport.EPHEMERAL_PORT),
                                                      time))
        {
            final EventLog log = new EventLog();
            client.addConnectionListener(log);
            client.connect();
            for (int i = 0; i < SessionRig.JOIN_STEPS; i++)
            {
                time.advance(SessionRig.STEP);
                server.update();
                client.update();
            }

            assertEquals(List.of("CONNECTING", "CONNECTED"), log.getEvents());
            assertTrue(client.getPlayerId() > 0);
        }
    }
}
