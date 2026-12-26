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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.network.DisconnectReason;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.RejectReason;

/**
 * Test {@link JoinExample}: the host's client and a guest join, a second guest with the same name is refused, the
 * guest measures the LAN, leaves, and the host's client learns the shutdown (REQ-NET-005, REQ-NET-006, REQ-NET-012,
 * ADR-0103).
 */
final class JoinExampleTest
{
    /** Precision of the comparisons. */
    private static final double EPSILON = 1e-12;

    /**
     * Over the LAN conditions: the ids, the refusal, a round trip of twice the latency plus the wait for an
     * acknowledgement, a loss near the conditions, the leave and the shutdown.
     */
    @Test
    void testLan()
    {
        final JoinResult result = JoinExample.run(JoinExample.LAN);

        assertEquals(1, result.hostId());
        assertEquals(2, result.guestId());
        assertEquals(RejectReason.NAME_TAKEN, result.refusal());
        assertTrue(result.roundTrip() > 0.06 && result.roundTrip() < 0.2, () -> "Round trip " + result.roundTrip());
        assertTrue(result.loss() < 0.2, () -> "Loss " + result.loss());
        assertTrue(result.silence() < 0.5, () -> "Silence " + result.silence());
        assertEquals(1, result.playersAfterLeave());
        assertEquals(DisconnectReason.SERVER_SHUTDOWN, result.hostEnd());
    }

    /**
     * Over a perfect link, the round trip is the wait for an acknowledgement only and nothing is lost; a run gives the
     * same result each time.
     */
    @Test
    void testPerfect()
    {
        final NetworkConditions perfect = new NetworkConditions(0.0, 0.0, 0.0, 0.0, 0.0, 0L);
        final JoinResult result = JoinExample.run(perfect);

        assertEquals(0.0, result.loss(), EPSILON);
        assertTrue(result.silence() <= 0.1 + 1.0 / JoinExample.STEPS_PER_SECOND,
                   () -> "Silence " + result.silence());
        assertTrue(result.roundTrip() <= 0.1 + 1.0 / JoinExample.STEPS_PER_SECOND,
                   () -> "Round trip " + result.roundTrip());
        assertEquals(result, JoinExample.run(perfect));
        assertEquals(JoinExample.run(JoinExample.LAN), JoinExample.run(JoinExample.LAN));
    }

    /**
     * The main entry runs.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> JoinExample.main(new String[0]));
    }
}
