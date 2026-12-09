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
package com.b3dgs.lionengine.showcase.hollow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests of the orders of the player: the move, the run, the swing and the place aimed at (REQ-DOC-001, ADR-0183).
 */
final class OrdersTest
{
    /** Tolerance of the values. */
    private static final double DELTA = 1.0e-9;

    /** The orders. */
    private final Orders orders = new Orders();

    /**
     * Creates the test.
     */
    OrdersTest()
    {
        super();
    }

    /**
     * Orders ask nothing at first, keep what they are given, and clearing asks nothing again but keeps the aim.
     */
    @Test
    void testOrders()
    {
        assertEquals(0.0, orders.getMoveX(), DELTA);
        assertEquals(0.0, orders.getMoveY(), DELTA);
        assertFalse(orders.isRun());
        assertFalse(orders.isSwing());
        assertFalse(orders.isGuard());

        orders.move(0.5, -1.0, true);
        orders.aim(true, 3.0, 4.0);
        orders.guard(true);
        assertTrue(orders.isGuard());
        assertEquals(0.5, orders.getMoveX(), DELTA);
        assertEquals(-1.0, orders.getMoveY(), DELTA);
        assertTrue(orders.isRun());
        assertTrue(orders.isSwing());
        assertEquals(3.0, orders.getAimX(), DELTA);
        assertEquals(4.0, orders.getAimY(), DELTA);

        orders.clear();
        assertEquals(0.0, orders.getMoveX(), DELTA);
        assertEquals(0.0, orders.getMoveY(), DELTA);
        assertFalse(orders.isRun());
        assertFalse(orders.isSwing());
        assertFalse(orders.isGuard());
        assertEquals(3.0, orders.getAimX(), DELTA);
    }
}
