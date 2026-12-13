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
 * Test {@link TickAlignmentExample}: with a target of 10 ticks the frames arrive about 10 ticks early; once the target
 * is lowered to 0 the client skips updates until they arrive 1 to 3 ticks early, with no two-tick update and no jump
 * (REQ-MP-010, ADR-0125).
 */
final class TickAlignmentExampleTest
{
    /**
     * Over the LAN conditions.
     */
    @Test
    void testLan()
    {
        final TickAlignmentResult result = TickAlignmentExample.run(ReplicationExample.LAN);

        assertEquals(new TickAlignmentResult(10, 7, 2, 0, 0), result);
    }

    /**
     * A run gives the same result each time.
     */
    @Test
    void testSame()
    {
        assertEquals(TickAlignmentExample.run(ReplicationExample.LAN),
                     TickAlignmentExample.run(ReplicationExample.LAN));
    }

    /**
     * The main entry runs.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> TickAlignmentExample.main(new String[0]));
    }
}
