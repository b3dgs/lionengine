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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests of the blasts: the ground they dig, the damage and the push by the distance.
 */
final class BlastTest
{
    /** Tolerance of the speeds, in meters per second. */
    private static final double EPSILON = 1.0e-9;
    /** The blast of an apple. */
    private static final Burst APPLE = new Burst(1.5, 40.0, 7.0);
    /** Height of the middle of a cart on the flat ground, in meters. */
    private static final double MIDDLE = Fixtures.FLAT + Tuning.CART_HEIGHT / 2.0;

    /** The data. */
    private Fixtures fixtures;
    /** The match, on a flat ground. */
    private Match match;

    /**
     * Starts the match.
     */
    @BeforeEach
    void before()
    {
        fixtures = new Fixtures();
        match = fixtures.startFlat();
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
     * Test that the soil is dug within the radius, nothing beyond, and the rock never.
     */
    @Test
    void testDig()
    {
        final int hurt = match.getField().getBlasts().burst(23.0, 1.5, APPLE, Crop.APPLE);
        for (int column = 80; column < 104; column++)
        {
            for (int row = 0; row < 20; row++)
            {
                final double dx = column * Tuning.TILE + Tuning.TILE / 2.0 - 23.0;
                final double dy = row * Tuning.TILE + Tuning.TILE / 2.0 - 1.5;
                final boolean dug = Math.sqrt(dx * dx + dy * dy) <= 1.5 && row >= Fixtures.FLAT_ROCK;

                assertEquals(dug, match.getMap().isEmpty(column, row), "Cell " + column + ", " + row);
            }
        }

        assertEquals(0, hurt);
        final int blast = Fixtures.find(match, EventKind.BLAST);
        assertEquals(1.5, match.getEvents().getValue(blast));
        assertEquals(Crop.APPLE, match.getEvents().getCrop(blast));
    }

    /**
     * Test the damage and the push of a cart by its distance from a blast on its left.
     *
     * @param distance The distance from the blast to the side of the cart, in meters.
     * @param damage The damage: 40 x (1 - distance / 2.25), 1 at least.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0.0, 40", "0.5, 31", "1.5, 13", "2.24, 1"
    })
    void testStrike(double distance, int damage)
    {
        final Cart cart = match.getCart(4);
        final double push = 7.0 * (1.0 - distance / 2.25);

        assertEquals(1, match.getField().getBlasts().burst(25.5 - distance, MIDDLE, APPLE, Crop.APPLE));
        assertEquals(Tuning.HEALTH - damage, cart.getHealth());
        assertEquals(push, cart.getVelocityX(), EPSILON);
        assertEquals(push * 0.5, cart.getVelocityY(), EPSILON);
        assertFalse(cart.isGrounded());
        final int hurt = Fixtures.find(match, EventKind.HURT);
        assertEquals(4, match.getEvents().getCart(hurt));
        assertEquals(damage, match.getEvents().getValue(hurt));
    }

    /**
     * Test that a blast further than one and a half times its radius does nothing to a cart.
     */
    @Test
    void testReach()
    {
        final Cart cart = match.getCart(4);

        assertEquals(0, match.getField().getBlasts().burst(25.5 - 2.26, MIDDLE, APPLE, Crop.APPLE));
        assertEquals(Tuning.HEALTH, cart.getHealth());
        assertEquals(0.0, cart.getVelocityX(), EPSILON);
        assertTrue(cart.isGrounded());
        assertEquals(-1, Fixtures.find(match, EventKind.HURT));
    }

    /**
     * Test that a blast at the center of a cart throws it straight up, and one on its right to the left.
     */
    @Test
    void testDirection()
    {
        final Cart up = match.getCart(4);
        final Cart left = match.getCart(5);
        match.getField().getBlasts().burst(up.getX(), up.getY(), APPLE, null);
        match.getField().getBlasts().burst(left.getX() + 0.5, left.getY(), APPLE, null);

        assertEquals(0.0, up.getVelocityX(), EPSILON);
        assertEquals(10.5, up.getVelocityY(), EPSILON);
        assertEquals(-7.0, left.getVelocityX(), EPSILON);
        assertEquals(3.5, left.getVelocityY(), EPSILON);
    }
}
