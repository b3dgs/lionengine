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
package com.b3dgs.lionengine.examples.dynamics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link RopeBridgeExample}: the bridge holds the crate, the river reports without stopping, a broken plank
 * drops the crate in the river (REQ-DYN-003, REQ-DYN-004, REQ-DOC-001, ADR-0221, ADR-0233, ADR-0239).
 */
final class RopeBridgeExampleTest
{
    /** Steps per second. */
    private static final int RATE = 60;

    /**
     * Creates the test.
     */
    RopeBridgeExampleTest()
    {
        super();
    }

    /**
     * After 5 s, the crate rests on the bridge, above its lowest plank and the river, every joint holds its planks
     * together within 0.01 m and nothing entered the river.
     */
    @Test
    void testBridgeHoldsCrate()
    {
        final RopeBridgeExample example = new RopeBridgeExample();

        for (int s = 0; s < 5 * RATE; s++)
        {
            example.step();
        }

        double lowest = RopeBridgeExample.DECK;
        double gap = 0.0;
        for (int i = 0; i < RopeBridgeExample.PLANKS; i++)
        {
            lowest = Math.min(lowest, example.getPlank(i).getY());
        }
        for (int i = 0; i <= RopeBridgeExample.PLANKS; i++)
        {
            gap = Math.max(gap, example.getJointGap(i));
        }
        final double bottom = lowest;
        final double widest = gap;
        assertTrue(example.getCrate().getY() > bottom, () -> "Crate: " + example.getCrate().getY());
        assertEquals(0.0, example.getCrate().getX(), 0.25);
        assertTrue(bottom > RopeBridgeExample.RIVER_TOP + 1.0, () -> "Lowest plank: " + bottom);
        assertTrue(widest < 0.01, () -> "Gap: " + widest);
        assertTrue(example.getLandings() > 0);
        assertEquals(0, example.getRiverEntries());
        assertFalse(example.isCrateInRiver());
    }

    /**
     * A plank broken under the crate removes its two joints, reported to the joint listener, and the crate falls in
     * the river, which reports it without stopping it.
     */
    @Test
    void testBrokenPlank()
    {
        final RopeBridgeExample example = new RopeBridgeExample();
        for (int s = 0; s < 2 * RATE; s++)
        {
            example.step();
        }

        example.breakPlank(RopeBridgeExample.PLANKS / 2);
        for (int s = 0; s < 3 * RATE; s++)
        {
            example.step();
        }

        assertEquals(2, example.getRemovedJoints());
        assertTrue(example.isCrateInRiver());
        assertTrue(example.getCrate().getY() < RopeBridgeExample.RIVER_TOP);
        assertEquals(0.0, example.getJointGap(RopeBridgeExample.PLANKS / 2));
    }
}
