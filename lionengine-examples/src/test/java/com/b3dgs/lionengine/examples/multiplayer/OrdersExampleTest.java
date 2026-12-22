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
 * Test {@link OrdersExample}, the RTS scenario: 1,000 units replicated to two players over the LAN, orders sent as
 * commands, an order naming units of another player refused, and every unit shown at the server's position once all
 * settled (REQ-MP-004, REQ-MP-009, REQ-MP-013, ADR-0130).
 */
final class OrdersExampleTest
{
    /**
     * Over the LAN conditions.
     */
    @Test
    void testLan()
    {
        final OrdersResult result = OrdersExample.run(ReplicationExample.LAN);

        assertEquals(new OrdersResult(2 * Barracks.UNITS_PER_PLAYER, 11, 10, 1, 1213, true), result);
    }

    /**
     * The main entry runs.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> OrdersExample.main(new String[0]));
    }
}
