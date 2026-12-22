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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.network.NetworkConditions;

/**
 * Runs {@link PingExample} (REQ-DOC-001, REQ-NET-002, REQ-NET-017).
 */
final class PingExampleTest
{
    /** Steps of the runs: fifty seconds. */
    private static final int STEPS = 3000;

    /**
     * On a perfect link every ping is answered in the step it was sent.
     */
    @Test
    void testPerfect()
    {
        final PingResult result = PingExample.run(STEPS, NetworkConditions.PERFECT);

        assertEquals(new PingResult(STEPS, STEPS, 0.0), result);
    }

    /**
     * On the laggy link about 81 % of the pings are answered (10 % lost each way), after at least the two latencies
     * and at most the two latencies, jitters and a step each way.
     */
    @Test
    void testLaggy()
    {
        final PingResult result = PingExample.run(STEPS, PingExample.LAGGY);

        assertEquals(STEPS, result.sent());
        assertEquals(0.81, (double) result.answered() / STEPS, 0.03);
        assertTrue(result.meanRoundTrip() >= 0.1, () -> "Mean round trip: " + result.meanRoundTrip());
        assertTrue(result.meanRoundTrip() <= 0.12 + 2.0 / PingExample.STEPS_PER_SECOND,
                   () -> "Mean round trip: " + result.meanRoundTrip());
    }

    /**
     * A run gives the same result for the same conditions and seed, and another one for another seed.
     */
    @Test
    void testDeterministic()
    {
        final NetworkConditions other = new NetworkConditions(0.05, 0.01, 0.1, 0.0, 0.0, 43L);

        assertEquals(PingExample.run(STEPS, PingExample.LAGGY), PingExample.run(STEPS, PingExample.LAGGY));
        assertNotEquals(PingExample.run(STEPS, PingExample.LAGGY), PingExample.run(STEPS, other));
    }

    /**
     * The example runs and logs without failing.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> PingExample.main(new String[0]));
    }
}
