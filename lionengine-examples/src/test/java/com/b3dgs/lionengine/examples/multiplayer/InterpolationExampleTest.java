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
 * Test {@link InterpolationExample}: the interpolated proxy moves at each step, the proxy shown without delay by
 * snapshot intervals, and both hold the stopped ball exactly (REQ-MP-008, ADR-0123).
 */
final class InterpolationExampleTest
{
    /** Tolerance of a move, in meters. */
    private static final double EPSILON = 1E-9;
    /** Steps measured. */
    private static final int STEPS = 240;
    /** Move of one tick at 1 m/s, in meters. */
    private static final double TICK_MOVE = 1.0 / 60.0;
    /** Ticks between two snapshots. */
    private static final int INTERVAL = 3;

    /**
     * Over the LAN conditions, lost snapshots included.
     */
    @Test
    void testLan()
    {
        final InterpolationResult result = InterpolationExample.run(ReplicationExample.LAN);

        assertEquals(0.1, result.delay(), EPSILON);
        assertEquals(1.0, result.lag());
        assertEquals(212, result.smoothSteady());
        assertEquals(2 * TICK_MOVE, result.smoothLargest(), EPSILON);
        assertEquals(0, result.rawSteady());
        assertEquals(2 * INTERVAL * TICK_MOVE, result.rawLargest(), EPSILON);
        assertTrue(result.held());
    }

    /**
     * Over a perfect link, the interpolated proxy moves by one tick at every step, the other by one snapshot interval
     * every third step.
     */
    @Test
    void testPerfect()
    {
        final InterpolationResult result = InterpolationExample.run(new NetworkConditions(0.0, 0.0, 0.0, 0.0, 0.0, 0L));

        assertEquals(STEPS, result.smoothSteady());
        assertEquals(TICK_MOVE, result.smoothLargest(), EPSILON);
        assertEquals(0, result.rawSteady());
        assertEquals(INTERVAL * TICK_MOVE, result.rawLargest(), EPSILON);
        assertTrue(result.held());
    }

    /**
     * A run gives the same result each time.
     */
    @Test
    void testSame()
    {
        assertEquals(InterpolationExample.run(ReplicationExample.LAN),
                     InterpolationExample.run(ReplicationExample.LAN));
    }

    /**
     * The main entry runs.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> InterpolationExample.main(new String[0]));
    }
}
