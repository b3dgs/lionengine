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

import org.junit.jupiter.api.Test;

/**
 * Tests of the list of splashes: it keeps what it was told in order, drops what exceeds its size and starts again once
 * cleared (REQ-DOC-001, ADR-0183).
 */
final class SplashesTest
{
    /** Tolerance of the places, in meters. */
    private static final double DELTA = 1.0e-9;

    /** The splashes. */
    private final Splashes splashes = new Splashes();

    /**
     * Creates the test.
     */
    SplashesTest()
    {
        super();
    }

    /**
     * A splash keeps its kind and its place, in the order told.
     */
    @Test
    void testAdd()
    {
        assertEquals(0, splashes.getCount());
        splashes.add(Splashes.BONES, 1.5, 2.5);
        splashes.add(Splashes.WOOD, 3.0, 4.0);

        assertEquals(2, splashes.getCount());
        assertEquals(Splashes.BONES, splashes.getType(0));
        assertEquals(1.5, splashes.getX(0), DELTA);
        assertEquals(2.5, splashes.getY(0), DELTA);
        assertEquals(Splashes.WOOD, splashes.getType(1));
    }

    /**
     * Splashes above the size of the list are dropped, and clearing starts the list again.
     */
    @Test
    void testFullAndClear()
    {
        for (int i = 0; i < Splashes.COUNT + 3; i++)
        {
            splashes.add(Splashes.BLOOD, i, 0.0);
        }
        assertEquals(Splashes.COUNT, splashes.getCount());
        assertEquals(Splashes.COUNT - 1, splashes.getX(Splashes.COUNT - 1), DELTA);

        splashes.clear();
        assertEquals(0, splashes.getCount());
    }
}
