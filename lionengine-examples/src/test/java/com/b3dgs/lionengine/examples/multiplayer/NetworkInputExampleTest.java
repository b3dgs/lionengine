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

import com.b3dgs.lionengine.multiplayer.InputFrame;
import com.b3dgs.lionengine.network.NetworkConditions;

/**
 * Test {@link NetworkInputExample}: the server counts the jumps the local game counts, its car ends where the local
 * car ends within the quantization of the stick, the client's proxy holds the server's position, frames arrive whole
 * and none is dropped, and the home order is applied once and brings the car home on the client (REQ-MP-009,
 * ADR-0118).
 */
final class NetworkInputExampleTest
{
    /** Largest gap between the local and the server positions, in meters: the quantization over the run. */
    private static final double QUANTIZATION = 300 * Driver.SPEED / NetworkInputExample.STEPS_PER_SECOND
                                               / InputFrame.SCALE;

    /**
     * Checks the outcome of a run.
     *
     * @param result The outcome.
     * @param tolerance The largest gap between the local and the server positions, in meters.
     */
    private static void check(NetworkInputResult result, double tolerance)
    {
        assertTrue(result.localJumps() > 2, result::toString);
        assertEquals(result.localJumps(), result.serverJumps());
        assertEquals(result.localX(), result.serverX(), tolerance);
        assertTrue(Math.abs(result.localX()) > 1.0, result::toString);
        assertEquals(result.serverX(), result.clientX());
        assertTrue(result.framesCompared() > 300, result::toString);
        assertEquals(0, result.droppedFrames());
        assertEquals(NetworkInputExample.HOME, result.homeX());
        assertEquals(1, result.orders());
    }

    /**
     * Over the LAN conditions, lost datagrams included: a frame lost and sent again late only shifts the position a
     * little.
     */
    @Test
    void testLan()
    {
        final NetworkInputResult result = NetworkInputExample.run(NetworkInputExample.LAN);

        check(result, QUANTIZATION * 100);
        assertTrue(result.framesEqual() * 10 >= result.framesCompared() * 9, result::toString);
    }

    /**
     * Over a perfect link every frame is applied as sent, and a run gives the same result each time.
     */
    @Test
    void testPerfect()
    {
        final NetworkConditions perfect = new NetworkConditions(0.0, 0.0, 0.0, 0.0, 0.0, 0L);
        final NetworkInputResult result = NetworkInputExample.run(perfect);

        check(result, QUANTIZATION);
        assertEquals(result.framesCompared(), result.framesEqual());
        assertEquals(result, NetworkInputExample.run(perfect));
        assertEquals(NetworkInputExample.run(NetworkInputExample.LAN), NetworkInputExample.run(NetworkInputExample.LAN));
    }

    /**
     * The main entry runs.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> NetworkInputExample.main(new String[0]));
    }
}
