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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.network.ServerInfo;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.platform.FakeMulticastLock;

/**
 * Test {@link DiscoveryExample}: the host is found by broadcast with its information, the guest joins it, a query of
 * its address reads the new number of players, and the host holds the multicast lock only while its server runs
 * (REQ-NET-013, ADR-0110).
 */
final class DiscoveryExampleTest
{
    /** Precision of the comparisons. */
    private static final double EPSILON = 1e-9;

    /**
     * With the lock of a platform that needs one (a fake): found, joined, queried, the lock held then released.
     */
    @Test
    void testLock()
    {
        final FakeMulticastLock lock = new FakeMulticastLock();
        final DiscoveryResult result = DiscoveryExample.run(lock);

        assertEquals(1, result.found());
        final ServerInfo host = result.host();
        assertEquals("Example host", host.getServerName());
        assertEquals(DiscoveryExample.GAME, host.getGameId());
        assertEquals(UdpTransport.DEFAULT_PORT, host.getAddress().getPort());
        assertEquals(1, host.getPlayerCount());
        assertEquals(4, host.getMaxPlayers());
        assertTrue(host.isJoinable());
        assertEquals(1.0 / DiscoveryExample.STEPS_PER_SECOND, host.getRoundTrip(), EPSILON);
        assertEquals(2, result.guestId());
        assertEquals(2, result.ping().getPlayerCount());
        assertEquals(host.getAddress(), result.ping().getAddress());
        assertTrue(result.lockHeld());
        assertTrue(result.lockReleased());
        assertFalse(lock.isHeld());
        assertEquals(1, lock.getAcquisitions());
    }

    /**
     * Without lock (the desktop), the same outcome; a run gives the same result each time.
     */
    @Test
    void testNoLock()
    {
        final DiscoveryResult result = DiscoveryExample.run(null);

        assertEquals(2, result.guestId());
        assertFalse(result.lockHeld());
        assertFalse(result.lockReleased());
        assertEquals(result, DiscoveryExample.run(null));
    }

    /**
     * The main entry runs.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> DiscoveryExample.main(new String[0]));
    }
}
