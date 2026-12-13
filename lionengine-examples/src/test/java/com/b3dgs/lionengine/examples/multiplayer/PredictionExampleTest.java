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

import org.junit.jupiter.api.Test;

/**
 * Test {@link PredictionExample}: the sprinter moves on the client in the update its stick moves and on the server a
 * few ticks later; the gust only the server knows is corrected once, no jump sounds twice, and both sides end at the
 * same position (REQ-MP-011, ADR-0128).
 */
final class PredictionExampleTest
{
    /**
     * Over the LAN conditions.
     */
    @Test
    void testLan()
    {
        final PredictionResult result = PredictionExample.run(ReplicationExample.LAN);

        assertEquals(new PredictionResult(0, 7, 1, 5, 6, 6, 8.411603137302805, 8.411603137302805), result);
    }

    /**
     * A run gives the same result each time.
     */
    @Test
    void testSame()
    {
        assertEquals(PredictionExample.run(ReplicationExample.LAN), PredictionExample.run(ReplicationExample.LAN));
    }

    /**
     * The main entry runs.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> PredictionExample.main(new String[0]));
    }
}
