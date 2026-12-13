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
 * Test {@link RelevanceExample}: the viewer holds the balls of its view only, created again when they come back; the
 * deltas that bring every ball are refused at a limit of one fragment and reported; at the default limit the viewer
 * ends with every ball at its exact position; the minimaps arrive whole (REQ-MP-006, REQ-MP-007, REQ-MP-012,
 * REQ-NET-011, ADR-0115).
 */
final class RelevanceExampleTest
{
    /** Bytes of one fragment at the default datagram size: one datagram less 27 bytes. */
    private static final int ONE_FRAGMENT = 1173;

    /**
     * Checks the outcome of a run.
     *
     * @param result The outcome.
     */
    private static void check(RelevanceResult result)
    {
        assertEquals(RelevanceExample.BALLS, result.serverBalls());
        assertTrue(result.viewBalls() > 0);
        assertTrue(result.viewBalls() < RelevanceExample.BALLS / 2);
        assertTrue(Math.abs(result.viewBalls() - result.ballsInView()) <= 2, result::toString);
        assertTrue(result.proxiesCreated() > result.viewBalls() + RelevanceExample.BALLS - result.ballsInView());
        assertTrue(result.reported() > 0);
        assertEquals(ONE_FRAGMENT, result.reportedLimit());
        assertEquals(RelevanceExample.BALLS, result.finalBalls());
        assertTrue(result.converged());
        assertTrue(result.minimaps() > 0);
        assertEquals(RelevanceExample.BALLS, result.minimapBalls());
        assertEquals(0, result.dropped());
    }

    /**
     * Over the LAN conditions, lost datagrams included.
     */
    @Test
    void testLan()
    {
        check(RelevanceExample.run(RelevanceExample.LAN));
    }

    /**
     * Over a perfect link, and a run gives the same result each time.
     */
    @Test
    void testPerfect()
    {
        final NetworkConditions perfect = new NetworkConditions(0.0, 0.0, 0.0, 0.0, 0.0, 0L);
        final RelevanceResult result = RelevanceExample.run(perfect);

        check(result);
        assertEquals(result, RelevanceExample.run(perfect));
        assertEquals(RelevanceExample.run(RelevanceExample.LAN), RelevanceExample.run(RelevanceExample.LAN));
    }

    /**
     * The main entry runs.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> RelevanceExample.main(new String[0]));
    }
}
