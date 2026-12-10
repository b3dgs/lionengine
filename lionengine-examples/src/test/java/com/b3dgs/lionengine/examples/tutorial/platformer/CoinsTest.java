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
package com.b3dgs.lionengine.examples.tutorial.platformer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.tilemap.TiledObject;

/**
 * Test {@link Coins}: a box takes the coins it overlaps, each one once, and the counter adds them.
 */
final class CoinsTest
{
    /** Width of the box of the tests, the fox. */
    private static final double WIDTH = 0.7;
    /** Height of the box of the tests, the fox. */
    private static final double HEIGHT = 0.9;

    /**
     * Creates a coin object of one tile.
     *
     * @param x The left edge, in tiles.
     * @param y The bottom edge, in tiles.
     * @return The object.
     */
    private static TiledObject coin(double x, double y)
    {
        return new TiledObject(Coins.TYPE, Coins.TYPE, x, y, 1.0, 1.0, Map.of());
    }

    /** The coins of the tests: two side by side on the ground, one higher. */
    private final Coins coins = new Coins(List.of(coin(6.0, 2.0), coin(7.0, 2.0), coin(12.0, 4.0)));

    /**
     * Creates the test.
     */
    CoinsTest()
    {
        super();
    }

    /**
     * A box takes the coins it overlaps; a coin taken is not taken again; the counter adds them.
     */
    @Test
    void testCollect()
    {
        assertEquals(3, coins.size());
        assertEquals(0, coins.collect(5.0, 2.0, WIDTH, HEIGHT));

        assertEquals(1, coins.collect(5.5, 2.0, WIDTH, HEIGHT));
        assertTrue(coins.isTaken(0));
        assertEquals(1, coins.getCount());

        assertEquals(1, coins.collect(6.65, 2.0, WIDTH, HEIGHT));
        assertEquals(0, coins.collect(6.65, 2.0, WIDTH, HEIGHT));
        assertEquals(2, coins.getCount());
        assertFalse(coins.isTaken(2));
    }

    /**
     * A box overlapping two coins takes both in one call; a box under a coin does not take it.
     */
    @Test
    void testCollectTwo()
    {
        assertEquals(0, coins.collect(12.0, 2.0, WIDTH, HEIGHT));
        assertEquals(2, coins.collect(6.0, 2.0, 2.0, HEIGHT));
        assertEquals(2, coins.getCount());
        assertEquals(new Area(12.0, 4.0, 1.0, 1.0), coins.get(2));
    }
}
