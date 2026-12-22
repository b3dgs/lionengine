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
package com.b3dgs.lionengine.examples.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Tests {@link SortsExample}: the targets from the nearest to the farthest, by index at the same distance
 * (REQ-PERF-001, ADR-0463).
 */
final class SortsExampleTest
{
    /**
     * Creates the test.
     */
    SortsExampleTest()
    {
        super();
    }

    /**
     * The nearest target is first, two targets at the same distance keep their order, and a later step with fewer
     * targets orders those only.
     */
    @Test
    void testSort()
    {
        final SortsExample targets = new SortsExample(5);

        targets.sort(new double[]
        {
            12.5, 3.0, 40_000.0, 3.0, 0.0
        }, 5);
        assertEquals(4, targets.getTarget(0));
        assertEquals(1, targets.getTarget(1));
        assertEquals(3, targets.getTarget(2));
        assertEquals(0, targets.getTarget(3));
        assertEquals(2, targets.getTarget(4));

        targets.sort(new double[]
        {
            7.0, 6.0
        }, 2);
        assertEquals(1, targets.getTarget(0));
        assertEquals(0, targets.getTarget(1));
    }
}
