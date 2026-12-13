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
package com.b3dgs.lionengine.examples.multiplayer;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.network.NetworkConditions;

/**
 * Test {@link ReplicationExample}: the guest mirrors the balls of the server, follows a removal and a creation, and
 * once the balls stop holds exactly their positions (REQ-MP-004, REQ-MP-005, REQ-MP-008, REQ-STD-011, ADR-0113).
 */
final class ReplicationExampleTest
{
    /** Balls at the end: three created, one removed, one created. */
    private static final int BALLS = 3;
    /** Proxies the guest created: the three first balls and the new one. */
    private static final int CREATED = 4;
    /** Snapshot interval of the server. */
    private static final int INTERVAL = 3;

    /**
     * Over the LAN conditions, lost snapshots included, the guest ends with the balls of the server at their exact
     * positions.
     */
    @Test
    void testLan()
    {
        final ReplicationResult result = ReplicationExample.run(ReplicationExample.LAN);

        assertEquals(BALLS, result.serverBalls());
        assertEquals(BALLS, result.guestBalls());
        assertEquals(CREATED, result.proxiesCreated());
        assertEquals(0, result.snapshotTick() % INTERVAL);
        assertTrue(result.snapshotTick() > 0);
        assertTrue(result.converged());
        assertEquals(0, result.oversized());
    }

    /**
     * Over a perfect link the result is the same, and a run gives the same result each time.
     */
    @Test
    void testPerfect()
    {
        final NetworkConditions perfect = new NetworkConditions(0.0, 0.0, 0.0, 0.0, 0.0, 0L);
        final ReplicationResult result = ReplicationExample.run(perfect);

        assertTrue(result.converged());
        assertEquals(CREATED, result.proxiesCreated());
        assertEquals(result, ReplicationExample.run(perfect));
        assertEquals(ReplicationExample.run(ReplicationExample.LAN), ReplicationExample.run(ReplicationExample.LAN));
    }

    /**
     * The main entry runs.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> ReplicationExample.main(new String[0]));
    }
}
