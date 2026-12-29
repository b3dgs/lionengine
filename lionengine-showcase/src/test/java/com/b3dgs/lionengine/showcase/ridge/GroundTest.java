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
package com.b3dgs.lionengine.showcase.ridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.RandomSource;

/**
 * Tests of the ground: written from a seed, its tiles shaped, the places of the carts, and the queries of the rules.
 */
final class GroundTest
{
    /** Seeds tried for what must hold for every ground. */
    private static final int SEEDS = 60;

    /** The data. */
    private Fixtures fixtures;

    /**
     * Loads the data.
     */
    @BeforeEach
    void before()
    {
        fixtures = new Fixtures();
    }

    /**
     * Closes the data.
     */
    @AfterEach
    void after()
    {
        fixtures.close();
    }

    /**
     * Test that a seed gives the same cells again, and another seed another ground.
     *
     * @param landscape The landscape.
     */
    @ParameterizedTest
    @EnumSource
    void testSeed(Landscape landscape)
    {
        final long first = Fixtures.hashCells(fixtures.start(5L, landscape));
        final long other = Fixtures.hashCells(fixtures.start(6L, landscape));

        assertNotEquals(first, other);
        assertEquals(first, Fixtures.hashCells(fixtures.start(5L, landscape)));
    }

    /**
     * Test the heights of the ground, in the range of the landscape for every seed, soil and rock both there.
     *
     * @param landscape The landscape.
     */
    @ParameterizedTest
    @EnumSource
    void testHeights(Landscape landscape)
    {
        final double least = landscape == Landscape.ISLES ? 1.0 : 3.0;
        final Ground ground = fixtures.getData().getGround(landscape);
        double lowest = Tuning.HEIGHT;
        double highest = 0.0;
        for (int seed = 0; seed < SEEDS; seed++)
        {
            ground.write(landscape, new RandomSource(seed));
            for (int column = 0; column < Tuning.COLUMNS; column++)
            {
                lowest = Math.min(lowest, ground.getSurface(column));
                highest = Math.max(highest, ground.getSurface(column));
                assertTrue(ground.isRock(column * Tuning.TILE, 0.0), "Bottom of rock");
            }
        }

        assertTrue(lowest >= least, "Lowest " + lowest);
        assertTrue(highest <= 14.0, "Highest " + highest);
        assertTrue(highest - lowest > 3.0, "Relief " + (highest - lowest));
    }

    /**
     * Test that the isles are three, the water between them and beyond them.
     */
    @Test
    void testIsles()
    {
        final Ground ground = fixtures.getData().getGround(Landscape.ISLES);
        for (int seed = 0; seed < SEEDS; seed++)
        {
            ground.write(Landscape.ISLES, new RandomSource(seed));
            int isles = 0;
            boolean dry = false;
            for (int column = 0; column < Tuning.COLUMNS; column++)
            {
                final boolean above = ground.getSurface(column) > Tuning.WATER_REST;
                isles += above && !dry ? 1 : 0;
                dry = above;
            }

            assertEquals(3, isles, "Isles of the seed " + seed);
            assertFalse(ground.isSolid(0.1, Tuning.WATER_REST), "Water at the left side");
        }
    }

    /**
     * Test the places of the carts for every seed: from the left to the right, dry, nearly flat, 4 m apart at least.
     *
     * @param landscape The landscape.
     */
    @ParameterizedTest
    @EnumSource
    void testPlaces(Landscape landscape)
    {
        final Ground ground = fixtures.getData().getGround(landscape);
        final double[] places = new double[Tuning.CARTS];
        for (int seed = 0; seed < SEEDS; seed++)
        {
            final RandomSource random = new RandomSource(seed);
            ground.write(landscape, random);
            CartPlaces.find(ground, random, places);
            double previous = -Tuning.CART_GAP;
            for (final double x : places)
            {
                final double feet = CartPlaces.getFeet(ground, x);

                assertTrue(x - previous >= Tuning.CART_GAP, "Gap of the seed " + seed);
                assertTrue(feet >= Tuning.WATER_REST + Tuning.DRY_HEIGHT, "Dry for the seed " + seed);
                assertTrue(ground.isFree(x, feet, Tuning.CART_WIDTH, Tuning.CART_HEIGHT), "Free of the seed " + seed);
                assertFalse(ground.isFree(x, feet - 0.1, Tuning.CART_WIDTH, Tuning.CART_HEIGHT));
                previous = x;
            }
        }
    }

    /**
     * Test the shapes of the tiles written: the bit of the north is clear with nothing over the cell, set otherwise.
     */
    @Test
    void testShapes()
    {
        final Match match = fixtures.start(2L, Landscape.BLUFFS);
        for (int column = 0; column < Tuning.COLUMNS; column++)
        {
            for (int row = 0; row < Tuning.ROWS - 1; row++)
            {
                final int tile = match.getMap().get(column, row);
                if (tile >= 0)
                {
                    final int shape = tile % Ground.ROCK;

                    assertEquals(match.getMap().isEmpty(column, row + 1), (shape & Ground.NORTH) == 0);
                }
            }
        }
    }

    /**
     * Test the shapes around a hole and a heap.
     */
    @Test
    void testDigAndHeap()
    {
        final Match match = fixtures.startFlat();
        final Ground ground = Fixtures.ground(match);
        final int row = 19;

        assertEquals(14, match.getMap().get(94, row));
        assertEquals(1, ground.dig(23.625, 4.875, 0.1));
        assertTrue(match.getMap().isEmpty(94, row));
        assertEquals(12, match.getMap().get(93, row));
        assertEquals(6, match.getMap().get(95, row));
        assertEquals(14, match.getMap().get(94, row - 1));
        assertEquals(1,
                     ground.heap(23.625,
                                 4.875,
                                 0.1,
                                 match.getField().getCarts().getAll(),
                                 match.getField().getCrates()));
        assertEquals(14, match.getMap().get(94, row));
        assertEquals(14, match.getMap().get(95, row));
        assertEquals(0, ground.dig(23.625, 8.0, 0.5));
        assertEquals(0, ground.dig(23.625, 0.5, 0.4));
    }

    /**
     * Test the queries at the bounds of the map.
     */
    @Test
    void testBounds()
    {
        final Match match = fixtures.startFlat();
        final Ground ground = Fixtures.ground(match);

        assertTrue(ground.isSolid(20.0, -1.0));
        assertTrue(ground.isRock(-5.0, -1.0));
        assertFalse(ground.isSolid(-0.1, 1.0));
        assertFalse(ground.isSolid(40.1, 1.0));
        assertFalse(ground.isSolid(20.0, 30.0));
        assertTrue(ground.isRock(20.0, 0.9));
        assertFalse(ground.isRock(20.0, 1.1));
        assertEquals(Fixtures.FLAT, match.getFloor(20.0, 30.0));
        assertEquals(Fixtures.FLAT, match.getFloor(-3.0, 9.0));
        assertEquals(3.25, match.getFloor(20.0, 3.1));
        assertEquals(1.0, ground.march(1.0, 6.0, 30.0, 0.0, 0.1));
        assertEquals(0.5, ground.march(20.0, 6.0, 0.0, -1.8, 0.1), 0.07);
        assertTrue(ground.isFree(20.0, 5.0, 1.0, 1.0));
        assertFalse(ground.isFree(20.0, 4.99, 1.0, 1.0));
    }
}
